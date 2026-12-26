package cn.training.ticketing.common.entity;

import java.time.LocalDateTime;

/** 支付流水查询投影。内部金额始终使用整数分，支付渠道边界才转换成元。 */
public record PaymentRecord(String paymentNo, String orderId, String orderNo, String userId,
                            long amountCents, String status, String tradeNo, LocalDateTime expireAt,
                            LocalDateTime paidAt, LocalDateTime createdAt, LocalDateTime closedAt) {}
