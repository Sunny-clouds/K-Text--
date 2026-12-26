package cn.training.ticketing.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** 两个服务共用同一份 RocketMQ 连接参数，避免发布端与订阅端使用不同主题。 */
@Validated
@ConfigurationProperties("ticketing.rocketmq")
public record MqProperties(@NotBlank String nameserver, @NotNull @Valid Topics topics,
                           @NotNull @Valid Producer producer, @NotNull @Valid Consumer consumer) {
    public record Topics(@NotBlank String grab, @NotBlank String payment) {
        public Topics {
            if (grab != null && grab.equals(payment)) throw new IllegalArgumentException("抢票和支付主题必须不同");
        }
    }

    public record Producer(@Min(100) int sendTimeoutMs, @Min(0) @Max(10) int retryTimes) {}

    public record Consumer(@Min(1) int threadMin, @Max(256) int threadMax, @Min(1) @Max(100) int batchSize) {
        public Consumer {
            if (threadMax < threadMin) throw new IllegalArgumentException("消费线程上限低于下限");
        }
    }
}
