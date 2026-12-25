package cn.training.ticketing.common.cache;

import cn.training.ticketing.common.vo.PublishedEventDetailVO;
import cn.training.ticketing.common.vo.PublishedEventVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** 公开活动目录的 Redis 读写、JSON 序列化和版本失效策略。 */
@Component
@Slf4j
@RequiredArgsConstructor
public class CatalogCache {
    private static final String PREFIX = "ticketing-ticket:catalog:v2:";
    private static final String VERSION = PREFIX + "version";
    private final StringRedisTemplate redis;
    private final ObjectMapper json;

    public List<PublishedEventVO> list(Supplier<List<PublishedEventVO>> loader) {
        return get("list", new TypeReference<>() {}, loader);
    }

    public PublishedEventDetailVO detail(String id, Supplier<PublishedEventDetailVO> loader) {
        return get("detail:" + id, new TypeReference<>() {}, loader);
    }

    /** 只缓存正常返回的结果。缓存不可用时回源，数据库异常仍交给调用方处理。 */
    private <T> T get(String key, TypeReference<T> type, Supplier<T> loader) {
        String path;
        try {
            String version = redis.opsForValue().get(VERSION);
            if (version == null) {
                // 并发初始化时以 Redis 中实际写入的版本为准。
                redis.opsForValue().setIfAbsent(VERSION, UUID.randomUUID().toString());
                version = redis.opsForValue().get(VERSION);
            }
            path = PREFIX + version + ":" + key;
            String value = redis.opsForValue().get(path);
            if (value != null) return json.readValue(value, type);
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("目录缓存读取失败，使用数据库", ex);
            return loader.get();
        }
        T result = loader.get();
        try {
            redis.opsForValue().set(path, json.writeValueAsString(result), Duration.ofMinutes(2));
        } catch (DataAccessException | JsonProcessingException ex) {
            log.warn("目录缓存写入失败", ex);
        }
        return result;
    }

    // 切换版本使提交前开始的慢查询只能回填旧版本，旧键由 TTL 清理。
    public void invalidateAfterCommit() {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    redis.opsForValue().set(VERSION, UUID.randomUUID().toString());
                } catch (DataAccessException ex) {
                    log.error("目录缓存失效失败，将等待 TTL 过期", ex);
                }
            }
        });
    }
}
