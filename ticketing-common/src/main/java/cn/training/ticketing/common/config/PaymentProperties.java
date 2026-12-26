package cn.training.ticketing.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** 支付调度策略，SDK 超时按毫秒，查单退避、凭证和安全关单按秒。 */
@Validated
@ConfigurationProperties("ticketing.payment")
public record PaymentProperties(String notifyUrl, @NotBlank String returnUrl,
        @Min(1) @Max(300) int checkoutTtlSeconds, @Min(100) int connectTimeoutMs, @Min(100) int readTimeoutMs,
        @NotNull @Valid Query query, @NotNull @Valid Close close, @NotNull @Valid OutboxProperties outbox) {

    public record Query(@Min(100) long scanMs, @Min(1) @Max(500) int batchSize, @Min(1) int initialSeconds,
                        @Min(1) int stepSeconds, @Min(1) int maxIntervalSeconds, @Min(1) int closingSeconds) {
        public Query {
            if (initialSeconds > maxIntervalSeconds) throw new IllegalArgumentException("查单间隔上限过小");
        }
    }

    /** 查询不到交易时保留宽限期，避免提前释放仍可能付款的订单。 */
    public record Close(@Min(1) int graceSeconds, @Min(1) int confirmIntervalSeconds) {}
}
