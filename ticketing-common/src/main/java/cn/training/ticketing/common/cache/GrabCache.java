package cn.training.ticketing.common.cache;

import cn.training.ticketing.common.config.GrabProperties;
import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.entity.*;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.message.GrabMessage;
import cn.training.ticketing.common.vo.OrderVO.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.ZoneId;
import java.util.*;
import static cn.training.ticketing.common.exception.BusinessException.Kind.CONFLICT;

/** 抢票专用 Redis 访问。所有 Lua 键共用槽位，身份和请求号共同定位预占记录。 */
public class GrabCache {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final String prefix;
    private final GrabProperties config;
    private final String worker = UUID.randomUUID().toString();

    public GrabCache(StringRedisTemplate redis, ObjectMapper json, String namespace, GrabProperties config) {
        this.config = config;
        this.redis = redis;
        this.json = json;
        prefix = "ticketing:{" + namespace + "}:";
    }

    private static <T> DefaultRedisScript<T> script(String name, Class<T> type) {
        var script = new DefaultRedisScript<T>();
        script.setLocation(new ClassPathResource("lua/" + name + ".lua"));
        script.setResultType(type);
        return script;
    }

    private final DefaultRedisScript<String> reserve = script("reserve", String.class);
    private final DefaultRedisScript<String> dispatch = script("dispatch", String.class);
    private final DefaultRedisScript<Long> ack = script("ack", Long.class);
    private final DefaultRedisScript<Long> finish = script("finish", Long.class);
    private final DefaultRedisScript<Long> warm = script("warm", Long.class);

    private String event(String id) { return prefix + "event:" + id; }
    private String key(String user, String request) { return prefix + "request:" + user + ":" + request; }

    private String encode(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    /** 缺失时返回 -1，区别于数据库中尚未预热的初始版本 0。 */
    public long version(String id) {
        Object value = redis.opsForHash().get(event(id), "version");
        return value == null ? -1 : Long.parseLong(value.toString());
    }

    /** 将活动、各档票价和库存、个人已占额度写入同一 Hash，供 Lua 一次读取。 */
    public void warm(Events e, List<Tiers> tiers, List<Quota> quotas) {
        var zone = ZoneId.systemDefault();
        Map<String,String> fields = new HashMap<>();
        fields.put("version", Long.toString(e.getStockVersion()));
        fields.put("status", e.getStatus());
        fields.put("start", Long.toString(e.getSaleStart().atZone(zone).toInstant().toEpochMilli()));
        fields.put("end", Long.toString(e.getSaleEnd().atZone(zone).toInstant().toEpochMilli()));
        fields.put("single", e.getMaxPerOrder().toString());
        fields.put("maximum", e.getMaxPerUser().toString());
        for (var t : tiers) {
            // s 表示可售张数，p 表示单价（分），q 表示用户在本场活动已占用的张数。
            fields.put("s:" + t.getId(), t.getAvailable().toString());
            fields.put("p:" + t.getId(), t.getUnitPriceCents().toString());
        }
        for (var q : quotas) fields.put("q:" + q.userId(), Integer.toString(q.occupiedQuantity()));
        redis.execute(warm, List.of(event(e.getId())), encode(fields));
    }

    /** 按票档原顺序返回余票。版本不匹配时暂时显示零，避免展示过期库存。 */
    public List<Integer> available(Events e, List<Tiers> tiers) {
        // 所有票档一次 HMGET，避免打开详情时按票档逐次访问 Redis。
        if (!"PUBLISHED".equals(e.getStatus())) return Collections.nCopies(tiers.size(),0);
        List<Object> fields = new ArrayList<>();
        fields.add("version");
        for (var t : tiers) fields.add("s:" + t.getId());
        var data = redis.opsForHash().multiGet(event(e.getId()),fields);
        if (!Long.toString(e.getStockVersion()).equals(data.getFirst())) return Collections.nCopies(tiers.size(),0);
        List<Integer> result = new ArrayList<>();
        for (int i=0; i<tiers.size(); i++) {
            Object count = data.get(i+1);
            // Redis 包含排队中的预占，数据库包含已提交的订单。两者尚未同步时保守取小值。
            result.add(count==null ? 0 : Math.min(tiers.get(i).getAvailable(),Integer.parseInt(count.toString())));
        }
        return result;
    }

    /** 把预占与入队交给同一个脚本。重复提交相同内容时直接读取已有结果。 */
    public ResultState reserve(GrabMessage msg) {
        GrabDTO dto = msg.request();
        String result = redis.execute(reserve, List.of(event(dto.eventId()), key(msg.userId(), dto.requestId()),
                prefix+"stream", prefix+"pending", prefix+"rate:"+msg.userId()), encode(msg),
                Integer.toString(config.rateLimit()), Long.toString(config.stream().retryMs()));
        if ("EXISTING".equals(result)) return result(msg.userId(), dto.eventId(), dto.requestId());
        if (!"QUEUED".equals(result)) throw new BusinessException(CONFLICT, result);
        return new ResultState("QUEUED", null, "正在排队");
    }

    /** 按用户和请求号取回抢票结果，活动不匹配时交给上层核实。 */
    public ResultState result(String user, String eventId, String requestId) {
        var data = redis.opsForHash().entries(key(user,requestId));
        if (!eventId.equals(data.get("event"))) return null;
        String state = data.get("status").toString();
        // 抢票结果只描述是否曾经建单成功。已关闭订单仍可凭原 ID 查看详情。
        if ("CLOSED".equals(state) || "PAID".equals(state)) state = "SUCCESS";
        return new ResultState(state, "SUCCESS".equals(state) ? data.get("id").toString() : null,
                (String) data.get("reason"));
    }

    /** 只有数据库终态或已经存在的重复订单可以触发回补。 */
    public void complete(String user, String request, String eventId, String id, String state, String reason) {
        var value = redis.execute(finish, List.of(key(user,request),event(eventId),prefix+"pending"),
                id, state, reason==null ? "" : reason, Long.toString(config.resultTtlSeconds()));
        if (value == null || value < 0) throw new IllegalStateException("库存回补需要核对");
    }

    /** 消息中只传服务端生成的引用，消费者以 Redis 保存的原始预占内容为准。 */
    public GrabMessage pending(String reference) throws JsonProcessingException {
        if (!reference.startsWith(prefix+"request:")) throw new IllegalArgumentException("预占引用错误");
        var data = redis.opsForHash().multiGet(reference, List.of("status","body"));
        if (!"QUEUED".equals(data.getFirst())) return null;
        return json.readValue(data.getLast().toString(), GrabMessage.class);
    }

    /** 每行包含 Stream 消息 ID 和 Redis 请求键。空 Lua 表可能被编码成空对象。 */
    public String[][] dispatch() throws JsonProcessingException {
        String result = redis.execute(dispatch, List.of(prefix+"stream",prefix+"pending"),worker,
                Long.toString(config.stream().claimIdleMs()), Integer.toString(config.stream().batchSize()),
                Long.toString(config.stream().retryMs()));
        return "{}".equals(result) ? new String[0][] : json.readValue(result,String[][].class);
    }

    /** 发送端收到 Broker 确认后，按 Stream 消息 ID 确认并清理已转发的记录。 */
    public void ack(String id) {
        redis.execute(ack,List.of(prefix+"stream"),id);
    }
}
