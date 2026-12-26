package cn.training.ticketing.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** 预占、消息接管和超时关单参数。限制批量大小，避免 Lua 长时间占用 Redis。 */
@Validated
@ConfigurationProperties("ticketing.grab")
public record GrabProperties(@Min(1) int rateLimit, @Min(100) long warmMs, @Min(100) long scanMs,
                             @Min(1) @Max(1000) int closeBatchSize, @Min(50) long dispatchMs,
                             @Min(60) long resultTtlSeconds, @Valid @NotNull Stream stream,
                             @Valid @NotNull OutboxProperties outbox) {
    public record Stream(@Min(1) @Max(500) int batchSize, @Min(1000) long claimIdleMs,
                         @Min(1000) long retryMs) {}
}
