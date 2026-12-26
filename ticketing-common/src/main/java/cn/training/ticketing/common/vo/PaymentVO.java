package cn.training.ticketing.common.vo;

import java.time.LocalDateTime;

/** 区分浏览器可见的短期凭据、渠道核对结果和内部消息。 */
public final class PaymentVO {
    private PaymentVO() {}
    public record Checkout(String url) {}
    public record Evidence(String paymentNo, String tradeNo, String state, long cents,
                           LocalDateTime paidAt, String notifyId, String source) {}
    public record Notice(String eventId, String eventType, String payload) {}
}
