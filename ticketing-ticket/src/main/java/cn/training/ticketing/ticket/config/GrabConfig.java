package cn.training.ticketing.ticket.config;

import cn.training.ticketing.common.config.MqProperties;
import cn.training.ticketing.common.config.GrabProperties;
import cn.training.ticketing.common.cache.GrabCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** 注册抢票缓存和定时任务调度器，负责库存同步、消息转发与到期扫描。 */
@Configuration
@EnableScheduling
public class GrabConfig {
    /** Redis 与 RocketMQ 共用环境标识，联调环境不会消费开发环境的消息。 */
    @Bean
    GrabCache grabCache(StringRedisTemplate redis, ObjectMapper json,
                        MqProperties mq, GrabProperties grab) {
        return new GrabCache(redis,json,mq.topics().grab(),grab);
    }

    /** 库存预热、转发、回写和关单共用线程池，降低单个慢任务对其他任务的影响。 */
    @Bean
    ThreadPoolTaskScheduler grabScheduler(@Value("${spring.task.scheduling.pool.size}") int poolSize) {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(poolSize);
        scheduler.setThreadNamePrefix("grab-task-");
        return scheduler;
    }
}
