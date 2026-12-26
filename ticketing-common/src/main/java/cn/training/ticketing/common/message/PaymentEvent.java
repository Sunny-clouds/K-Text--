package cn.training.ticketing.common.message;

import java.time.LocalDateTime;

/** 票务和支付共享的订单快照。关单请求和结果使用同一流水号，不传递任何支付密钥。 */
public record PaymentEvent(String orderId, String orderNo, String userId, String paymentNo,
                           long amountCents, LocalDateTime expireAt, LocalDateTime paidAt) {
    /** 同一流水每类消息只处理一次，重发时保持相同编号。 */
    public String key(String type) { return paymentNo + ":" + type; }
}
