package cn.training.ticketing.common.cache;

import cn.training.ticketing.common.security.AccessSnapshot;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.util.function.Supplier;

/** 数据库版本号与授权写入同时提交。旧版本即使被并发回填也不会再次命中。 */
@RequiredArgsConstructor
public class AccessCache {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    /** version 对应 users.auth_version。loader 延迟执行，缓存命中时无需再查授权关系。 */
    public AccessSnapshot load(String id, long version, Supplier<AccessSnapshot> loader) {
        String key = "ticketing:rbac:user:" + id + ":" + version;
        try {
            String data = redis.opsForValue().get(key);
            if (data != null) return json.readValue(data, AccessSnapshot.class);
            AccessSnapshot access = loader.get();
            // 过期时间用于回收旧快照。权限变更提交后，请求会直接使用新版本的键。
            redis.opsForValue().set(key, json.writeValueAsString(access), Duration.ofMinutes(10));
            return access;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("授权缓存格式错误", e);
        }
    }
}
