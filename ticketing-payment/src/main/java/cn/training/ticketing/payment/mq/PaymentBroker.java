package cn.training.ticketing.payment.mq;

import cn.training.ticketing.common.config.MqProperties;
import cn.training.ticketing.common.message.PaymentEvent;
import cn.training.ticketing.common.vo.PaymentVO.Notice;
import cn.training.ticketing.payment.service.PaymentTransactions;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.*;
import org.apache.rocketmq.client.producer.*;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.Message;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** 支付服务仅订阅关单指令。消费成功表示任务已落库，实际关单交给查单任务。 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentBroker {
    private final MqProperties mq;
    private final ObjectMapper json;
    private final PaymentTransactions tx;
    private DefaultMQProducer producer;
    private DefaultMQPushConsumer consumer;

    @PostConstruct
    public void start() throws Exception {
        String instance = UUID.randomUUID().toString();
        producer = new DefaultMQProducer(mq.topics().payment()+"_pay_producer");
        producer.setNamesrvAddr(mq.nameserver());
        producer.setSendMsgTimeout(mq.producer().sendTimeoutMs());
        producer.setRetryTimesWhenSendFailed(mq.producer().retryTimes());
        producer.setInstanceName(instance);
        producer.setVipChannelEnabled(false);
        producer.start();
        consumer = new DefaultMQPushConsumer(mq.topics().payment()+"_pay_close");
        consumer.setNamesrvAddr(mq.nameserver());
        consumer.setInstanceName(instance);
        consumer.setVipChannelEnabled(false);
        consumer.setConsumeThreadMin(mq.consumer().threadMin());
        consumer.setConsumeThreadMax(mq.consumer().threadMax());
        consumer.setConsumeMessageBatchMaxSize(mq.consumer().batchSize());
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
        consumer.subscribe(mq.topics().payment(),"PAY_CLOSE_REQUEST");
        consumer.registerMessageListener((MessageListenerConcurrently)(messages,context)->{
            try {
                for (var message : messages)
                    tx.register(json.readValue(message.getBody(),PaymentEvent.class),true);
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            } catch (Exception error) {
                log.error("支付关单指令暂未落库，等待重投",error);
                return ConsumeConcurrentlyStatus.RECONSUME_LATER;
            }
        });
        consumer.start();
    }

    /** Broker 未确认时保留本地任务，重投仍使用原消息 ID。 */
    public void send(Notice notice) throws Exception {
        var message = new Message(mq.topics().payment(),notice.eventType(),notice.eventId(),
                notice.payload().getBytes(StandardCharsets.UTF_8));
        if (producer.send(message).getSendStatus()!=SendStatus.SEND_OK)
            throw new IllegalStateException("支付消息未确认");
    }

    @PreDestroy
    public void stop() {
        if (consumer!=null) consumer.shutdown();
        if (producer!=null) producer.shutdown();
    }
}
