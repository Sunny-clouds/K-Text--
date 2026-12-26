package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.cache.GrabCache;
import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.entity.GrabRequest;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.message.GrabMessage;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.utils.GrabRules;
import cn.training.ticketing.common.vo.OrderVO.*;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import java.util.UUID;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 抢票入口只访问 Redis。消费者通过独立事务写入最终订单，轮询时可从数据库恢复结果。 */
@Service
@RequiredArgsConstructor
public class GrabService {
    private final GrabCache cache;
    private final CurrentUser current;
    private final OrderMapper db;
    private final EventsMapper events;
    private final OrderTransactions tx;

    /** 按当前数据库票价试算，预览期间余票可能变化，提交时仍需校验。 */
    public Quote preview(GrabDTO dto) {
        return tx.quote(events.queryById(dto.eventId()),GrabRules.normalize(dto));
    }

    /** 浏览器请求号标识一次购买，服务端另生成流水 ID，区分不同批次的库存预占。 */
    public ResultState submit(GrabDTO input) {
        var dto = GrabRules.normalize(input);
        return cache.reserve(new GrabMessage(UUID.randomUUID().toString(),current.id(),dto,
                GrabRules.digest(dto),cache.version(dto.eventId())));
    }

    /** 只查询登录用户的请求。缓存已过期时，从数据库恢复已处理的结果。 */
    public ResultState result(String event, String request) {
        String user = current.id();
        var state = cache.result(user,event,request);
        if (state!=null) return state;
        var record = db.request(user,request);
        if (record==null || !event.equals(record.eventId())) throw new BusinessException(NOT_FOUND,"未找到抢票请求");
        return new ResultState(record.status(),"SUCCESS".equals(record.status())?record.id():null,record.failReason());
    }

    /** 处理 CREATE 消息。已落库的请求跳过创建步骤，仍需核对 Redis 中的预占状态。 */
    public void consume(GrabMessage msg) {
        var existing = db.request(msg.userId(),msg.request().requestId());
        if (existing==null) {
            try {
                try {
                    tx.create(msg);
                } catch (BusinessException ex) {
                    // create 通过事务代理退出后已经回滚，此时才能用独立事务保存失败原因。
                    tx.reject(msg,ex.getMessage());
                }
            } catch (DuplicateKeyException duplicate) {
                // 等待另一个消费者的事务结束后，重新读取胜出的终态。
                if (db.request(msg.userId(),msg.request().requestId())==null) throw duplicate;
            }
            existing=db.request(msg.userId(),msg.request().requestId());
        }
        reconcile(existing,msg);
    }

    /** 以数据库结果为准，处理消费重试以及旧请求号再次提交的情况。 */
    private void reconcile(GrabRequest record, GrabMessage msg) {
        if (!record.id().equals(msg.id())) {
            // 旧幂等键已过期而订单还在，只释放本次额外的预占。
            cache.complete(msg.userId(),msg.request().requestId(),msg.request().eventId(),msg.id(),
                    "FAILED","请求编号已使用，请在我的订单查看");
        } else {
            cache.complete(record.userId(),record.requestId(),record.eventId(),record.id(),record.status(),record.failReason());
        }
    }
}
