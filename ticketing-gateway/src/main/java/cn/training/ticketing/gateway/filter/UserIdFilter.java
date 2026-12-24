package cn.training.ticketing.gateway.filter;

import cn.dev33.satoken.SaManager;
import cn.training.ticketing.common.constant.AuthConstants;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/** 在 SaReactorFilter（顺序 -100）之后清理请求头，再将身份传给下游。 */
@Component
@Order(-90)
public class UserIdFilter implements WebFilter {

    /** 仅保存在本次请求的服务端属性中，客户端无法通过请求头设置。 */
    public static final String USER_ID_ATTRIBUTE = UserIdFilter.class.getName() + ".userId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String userId = exchange.getAttribute(USER_ID_ATTRIBUTE);
        var request = exchange.getRequest().mutate().headers(headers -> {
            // 包括公开接口在内，所有请求都先清除客户端传入的身份和令牌。
            headers.remove(AuthConstants.USER_ID_HEADER);
            headers.remove(AuthConstants.AUTHORIZATION_HEADER);
            headers.remove(AuthConstants.TOKEN_HEADER);
            headers.remove(SaManager.getConfig().getTokenName());
            if (userId != null) {
                headers.set(AuthConstants.USER_ID_HEADER, userId);
            }
        }).build();
        return chain.filter(exchange.mutate().request(request).build());
    }
}
