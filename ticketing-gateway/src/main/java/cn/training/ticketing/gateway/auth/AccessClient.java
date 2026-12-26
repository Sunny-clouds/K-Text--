package cn.training.ticketing.gateway.auth;

import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.security.AccessSnapshot;
import cn.training.ticketing.common.security.InternalTrust;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import java.time.Duration;

/** 仅在网关鉴权工作线程调用。用户服务不可用时不放行。 */
@Component
public class AccessClient {
    private final WebClient client;

    /** 通过服务发现解析 ticketing-user，内部请求使用独立凭据。 */
    public AccessClient(@LoadBalanced WebClient.Builder builder, InternalTrust trust) {
        client = builder.baseUrl("http://ticketing-user")
                .defaultHeader(AuthConstants.INTERNAL, trust.token()).build();
    }

    /** 空响应表示没有有效账号。阻塞等待仅在 RedisSaReactorFilter 调度的工作线程中执行。 */
    public AccessSnapshot load(String id) {
        return client.get().uri("/internal/rbac/{id}", id).retrieve()
                .bodyToMono(AccessSnapshot.class).block(Duration.ofSeconds(4));
    }
}
