package cn.training.ticketing.gateway.config;

import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import org.springframework.core.annotation.Order;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Sa-Token 的 Redis 插件同步访问 Redis，不能阻塞 Netty 的事件循环。
 * 把整个鉴权回调交给工作线程，让 Sa-Token 在同一线程建立和清理上下文。
 */
@Order(-100)
final class RedisSaReactorFilter extends SaReactorFilter {
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return Mono.defer(() -> super.filter(exchange, chain))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
