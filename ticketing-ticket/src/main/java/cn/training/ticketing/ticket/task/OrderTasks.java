package cn.training.ticketing.ticket.task;

import cn.training.ticketing.common.config.GrabProperties;
import cn.training.ticketing.common.cache.GrabCache;
import cn.training.ticketing.common.message.StockChanged;
import org.springframework.transaction.event.TransactionalEventListener;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.OrderMapper;
import cn.training.ticketing.ticket.mq.OrderBroker;
import cn.training.ticketing.ticket.service.OrderTransactions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.LocalDateTime;

/** 任务只编排调用，事务边界由 OrderTransactions 的公开方法控制。 */
@Component
@Slf4j
@RequiredArgsConstructor
public class OrderTasks {
    private final GrabProperties config;
    private final GrabCache cache;
    private final EventsMapper events;
    private final OrderMapper db;
    private final OrderTransactions tx;
    private final OrderBroker broker;

    /** 原事务已经提交，失败时保留数据库版本差异，等待定时扫描再次预热。 */
    @TransactionalEventListener
    public void afterChange(StockChanged event) {
        try { tx.warm(event.eventId()); }
        catch (Exception ex) { log.error("活动库存等待重新预热 {}",event.eventId(),ex); }
    }

    /** 定期比对数据库与 Redis 的库存版本，补偿实例重启或发布后预热失败。 */
    @Scheduled(fixedDelayString="${ticketing.grab.warm-ms}")
    public void warm() {
        for (var e:events.stockEvents()) {
            try {
                if (cache.version(e.getId())!=e.getStockVersion()) tx.warm(e.getId());
            } catch (Exception ex) { log.error("预热失败 {}",e.getId(),ex); }
        }
    }

    /** Broker 确认后再 ACK Stream。发送失败保留 pending，其他实例也可接管。 */
    @Scheduled(fixedDelayString="${ticketing.grab.dispatch-ms}")
    public void dispatch() throws Exception {
        for (String[] entry : cache.dispatch()) {
            broker.send("CREATE",entry[1],0);
            cache.ack(entry[0]);
        }
    }

    /** 处理已提交的本地消息。只有发送或回写成功才标记完成，异常则推迟重试。 */
    @Scheduled(fixedDelayString="${ticketing.grab.outbox.scan-ms}")
    public void deliver() {
        for (var notice:db.notices(config.outbox().batchSize())) {
            try {
                var record = db.byId(notice.businessId());
                if ("PAY_CLOSE_REQUEST".equals(notice.eventType())) {
                    broker.requestClose(db.payment(record.id()));
                } else if ("TIMEOUT".equals(notice.eventType())) {
                    var order = db.order(record.id());
                    long seconds = Duration.between(LocalDateTime.now(),order.expireAt()).toSeconds();
                    if ("PENDING_PAYMENT".equals(order.status()))
                        broker.send("TIMEOUT",record.id(),delayLevel(seconds));
                } else {
                    cache.complete(record.userId(),record.requestId(),record.eventId(),record.id(),
                            notice.eventType(),record.failReason());
                }
                // 这里记录投递完成，延时消息的消费结果仍由关单事务决定。
                db.sent(notice.id());
            } catch (Exception e) {
                db.retry(notice.id(),config.outbox().maxRetrySeconds());
                log.error("本地消息待重试 {}",notice.id(),e);
            }
        }
    }

    /** 把剩余秒数向上匹配到 Broker 默认延时等级，等级从 1 开始。 */
    private int delayLevel(long seconds) {
        int[] levels = {1,5,10,30,60,120,180,240,300,360,420,480,540,600,1200,1800,3600,7200};
        for (int i=0;i<levels.length;i++) if (levels[i]>=seconds) return i+1;
        return levels.length;
    }

    /** 未到期的延时消息不会提前关单。活动提前结束也由这里分批释放。 */
    @Scheduled(fixedDelayString="${ticketing.grab.scan-ms}")
    public void closeExpired() {
        for (var id : db.expired(config.closeBatchSize())) {
            try { tx.close(id,null); }
            catch (Exception ex) { log.error("关闭订单失败 {}",id,ex); }
        }
    }
}
