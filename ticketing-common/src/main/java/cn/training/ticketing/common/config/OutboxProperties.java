package cn.training.ticketing.common.config;

import jakarta.validation.constraints.*;

/** 订单与支付服务分别配置本地消息的投递周期、批量上限和退避上限。 */
public record OutboxProperties(@Min(50) long scanMs, @Min(1) @Max(1000) int batchSize,
                               @Min(1) int maxRetrySeconds) {}
