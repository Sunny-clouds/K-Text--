package cn.training.ticketing.payment.task;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.payment.mapper.PaymentMapper;
import cn.training.ticketing.payment.mq.PaymentBroker;
import cn.training.ticketing.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 重启后从数据库恢复未完成的查单与消息投递，两个任务使用独立调度线程。 */
@Component
@Slf4j
@RequiredArgsConstructor
public class PaymentTasks {
    private final PaymentProperties config;
    private final PaymentMapper db;
    private final PaymentBroker broker;
    private final PaymentService service;

    @Scheduled(fixedDelayString="${ticketing.payment.query.scan-ms}")
    public void query() {
        for (String id : db.due(config.query().batchSize())) service.reconcile(db.byOrder(id));
    }

    @Scheduled(fixedDelayString="${ticketing.payment.outbox.scan-ms}")
    public void publish() {
        for (var notice : db.pending(config.outbox().batchSize())) {
            try {
                broker.send(notice);
                db.sent(notice.eventId());
            } catch (Exception ex) {
                db.retry(notice.eventId(),config.outbox().maxRetrySeconds());
                log.warn("支付消息投递待重试 {}",notice.eventId());
            }
        }
    }
}
