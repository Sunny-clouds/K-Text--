package cn.training.ticketing.gateway.filter;

import cn.dev33.satoken.SaManager;
import cn.training.ticketing.common.security.AccessSnapshot;
import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.gateway.auth.StpInterfaceImpl;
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

    private final InternalTrust trust;

    public UserIdFilter(InternalTrust trust) { this.trust = trust; }

    /** 仅保存在本次请求的服务端属性中，客户端无法通过请求头设置。 */
    public static final String USER_ID_ATTRIBUTE = UserIdFilter.class.getName() + ".userId";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String userId = exchange.getAttribute(USER_ID_ATTRIBUTE);
        var request = exchange.getRequest().mutate().headers(headers -> {
            // 所有请求先清除客户端传入的身份、角色和令牌，仅转发网关验证过的身份。
            headers.remove(AuthConstants.USER_ID_HEADER);
            headers.remove(AuthConstants.USER_ROLE_HEADER);
            headers.remove(AuthConstants.INTERNAL);
            headers.remove(AuthConstants.PERMISSIONS);
            headers.remove(AuthConstants.AUTHORIZATION_HEADER);
            headers.remove(AuthConstants.TOKEN_HEADER);
            headers.remove(SaManager.getConfig().getTokenName());
            // 匿名请求只清理头部。登录请求从网关上下文重建身份，客户端传入的同名值已经移除。
            if (userId != null) {
                headers.set(AuthConstants.USER_ID_HEADER, userId);
                AccessSnapshot access = exchange.getRequiredAttribute(StpInterfaceImpl.ACCESS);
                headers.set(AuthConstants.INTERNAL, trust.token());
                headers.set(AuthConstants.PERMISSIONS, String.join(",", access.permissions()));
            }
        }).build();
        return chain.filter(exchange.mutate().request(request).build());
    }
}
