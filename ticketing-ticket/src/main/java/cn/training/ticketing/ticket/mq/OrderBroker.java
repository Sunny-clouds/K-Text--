package cn.training.ticketing.ticket.mq;

import cn.training.ticketing.common.config.MqProperties;
import cn.training.ticketing.common.cache.GrabCache;
import cn.training.ticketing.common.message.PaymentEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import cn.training.ticketing.ticket.service.GrabService;
import cn.training.ticketing.ticket.service.OrderTransactions;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.Message;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** RocketMQ 传输层。消费事务和库存逻辑交给业务层，失败时由 Broker 重新投递。 */
@Component
@Slf4j
@RequiredArgsConstructor
public class OrderBroker {
    private final MqProperties mq;
    private final ObjectMapper json;

    /** 发送完整快照，即使登记支付后支付服务宕机，也能重建关单任务。 */
    public void requestClose(PaymentEvent order) throws Exception {
        var message = new Message(mq.topics().payment(),"PAY_CLOSE_REQUEST",json.writeValueAsBytes(order));
        if (producer.send(message).getSendStatus()!=SendStatus.SEND_OK)
            throw new IllegalStateException("支付关单消息未确认");
    }

    private final GrabCache cache;
    private final GrabService grab;
    private final OrderTransactions tx;
    private DefaultMQProducer producer;
    private DefaultMQPushConsumer consumer;

    /** 同一环境的消费者共享消费组，实例名用于区分不同进程。 */
    @PostConstruct
    public void start() throws Exception {
        String instance = UUID.randomUUID().toString();
        producer = new DefaultMQProducer(mq.topics().grab()+"_producer");
        producer.setNamesrvAddr(mq.nameserver());
        producer.setSendMsgTimeout(mq.producer().sendTimeoutMs());
        producer.setRetryTimesWhenSendFailed(mq.producer().retryTimes());
        producer.setInstanceName(instance);
        producer.setVipChannelEnabled(false);
        producer.start();
        consumer = new DefaultMQPushConsumer(mq.topics().grab()+"_orders");
        consumer.setNamesrvAddr(mq.nameserver());
        consumer.setInstanceName(instance);
        consumer.setVipChannelEnabled(false);
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
        consumer.setConsumeThreadMin(mq.consumer().threadMin());
        consumer.setConsumeThreadMax(mq.consumer().threadMax());
        consumer.setConsumeMessageBatchMaxSize(mq.consumer().batchSize());
        // 每次回调处理一条消息，避免同一批中部分成功后整批重投。
        consumer.subscribe(mq.topics().grab(),"CREATE || TIMEOUT");
        consumer.subscribe(mq.topics().payment(),"PAY_SUCCESS || PAY_CLOSED");
        consumer.registerMessageListener((MessageListenerConcurrently) (messages, context) -> {
            for (var message : messages) {
                try {
                    String value = new String(message.getBody(),StandardCharsets.UTF_8);
                    if ("PAY_SUCCESS".equals(message.getTags()) || "PAY_CLOSED".equals(message.getTags())) {
                        tx.acceptPayment(message.getTags(),json.readValue(value,
                                PaymentEvent.class));
                    } else if ("CREATE".equals(message.getTags())) {
                        // CREATE 携带 Redis 请求键。已处理完成的请求无需再次创建订单。
                        var pending = cache.pending(value);
                        if (pending != null) grab.consume(pending);
                    } else if ("TIMEOUT".equals(message.getTags())) {
                        // TIMEOUT 携带订单 ID，到账时间可能有偏差，是否到期由数据库判断。
                        tx.close(value,null);
                    }
                } catch (Exception e) {
                    log.error("订单消息处理失败，等待重试 msgId={}",message.getMsgId(),e);
                    return ConsumeConcurrentlyStatus.RECONSUME_LATER;
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        consumer.start();
    }

    /** 使用 Broker 的延时等级。实际到期时间以订单为准，非标准时长由扫描任务兜底。 */
    public void send(String tag, String value, int delayLevel) throws Exception {
        Message message = new Message(mq.topics().grab(),tag,value.getBytes(StandardCharsets.UTF_8));
        if (delayLevel>0) message.setDelayTimeLevel(delayLevel);
        if (producer.send(message).getSendStatus()!=SendStatus.SEND_OK)
            throw new IllegalStateException("RocketMQ 未确认消息");
    }

    /** 应用关闭时先停止接收新任务，再关闭发送端。 */
    @PreDestroy
    public void stop() {
        if (consumer!=null) consumer.shutdown();
        if (producer!=null) producer.shutdown();
    }
}
