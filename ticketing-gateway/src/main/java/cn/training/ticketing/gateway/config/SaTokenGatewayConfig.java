package cn.training.ticketing.gateway.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotLoginException;
import cn.training.ticketing.gateway.auth.*;
import org.springframework.web.reactive.function.client.WebClient;
import cn.dev33.satoken.reactor.context.SaReactorSyncHolder;
import cn.dev33.satoken.reactor.filter.SaReactorFilter;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONConfig;
import cn.hutool.json.JSONUtil;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.gateway.filter.UserIdFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import static cn.dev33.satoken.router.SaHttpMethod.*;


/** 网关统一处理登录和角色权限。Nacos 的 routes 只负责选择下游服务。 */
@Configuration
public class SaTokenGatewayConfig {

    @Bean
    @org.springframework.cloud.client.loadbalancer.LoadBalanced
    public WebClient.Builder accessBuilder() { return WebClient.builder(); }

    /** 令牌有效期与续期阈值都来自 ticketing-sa-token.yml，启动时检查两者关系。 */
    private final long renewThreshold;

    public SaTokenGatewayConfig(
            @org.springframework.beans.factory.annotation.Value("${ticketing.auth.renew-threshold-seconds}") long threshold,
            @org.springframework.beans.factory.annotation.Value("${sa-token.timeout}") long timeout) {
        if (threshold <= 0 || threshold >= timeout) throw new IllegalArgumentException("续期阈值必须大于零且小于令牌有效期");
        this.renewThreshold = threshold;
    }

    @Bean
    public SaReactorFilter saReactorFilter(AccessClient client) {
        return new RedisSaReactorFilter()
                .addInclude("/**")
                // 内部接口没有对外路由，直接返回 404，不泄露登录状态。
                .setBeforeAuth(obj -> {
                    var exchange = SaReactorSyncHolder.getExchange();
                    String path = exchange.getRequest().getPath().value();
                    if (path.equals("/internal") || path.startsWith("/internal/")) {
                        exchange.getResponse().setStatusCode(HttpStatus.NOT_FOUND);
                        SaRouter.back("{}");
                    }
                })
                .setAuth(obj -> {
                    // 1. stop 结束本次鉴权，继续向下游放行。白名单同时限制方法和路径。
                    SaRouter.match(OPTIONS).stop();
                    // 支付宝通知由支付服务验签，收银台凭证只能兑换一次。
                    SaRouter.match(POST).match("/api/payment/alipay/notify").stop();
                    SaRouter.match(GET).match("/api/payment/alipay/checkout/*").stop();
                    SaRouter.match(POST).match("/api/auth/login", "/api/auth/register").stop();
                    SaRouter.match(GET).match("/actuator/health").stop();
                    // 公开列表、已发布详情和票档。
                    SaRouter.match(GET).match("/api/events/published", "/api/events/published/*", "/api/events/published/*/tiers", "/api/events/published/*/stocks").stop();

                    // 2. 将前端的 Bearer 或兼容请求头交给 Sa-Token 查询 Redis 登录状态。
                    var exchange = SaReactorSyncHolder.getExchange();
                    String token = readToken(exchange.getRequest().getHeaders());
                    if (StrUtil.isBlank(token)) {
                        throw new IllegalArgumentException("缺少登录令牌");
                    }
                    StpUtil.setTokenValueToStorage(token);
                    StpUtil.checkLogin();

                    String userId = StpUtil.getLoginIdAsString();
                    long remaining = StpUtil.getTokenTimeout();
                    if (StrUtil.isBlank(userId) || remaining < 0)
                        throw new IllegalArgumentException("登录身份无效");

                    // 3. 注销直接删除当前令牌，不再维护额外的黑名单。
                    SaRouter.match(POST).match("/api/auth/logout").check(r -> {
                        StpUtil.logout();
                        exchange.getResponse().setStatusCode(HttpStatus.OK);
                        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        SaRouter.back(JSONUtil.toJsonStr(Result.success(), JSONConfig.create().setIgnoreNullValue(false)));
                    });

                    // 4. 请求时核对登录版本，权限变更无需用户重新登录。
                    // 登录版本用于判断令牌是否失效。角色变动只刷新权限，不要求用户重新登录。
                    var access = client.load(userId);
                    if (access == null || !userId.equals(access.id()) ||
                            !String.valueOf(access.sessionVersion()).equals(
                                    StpUtil.getTokenSession().getString(AuthConstants.SESSION_VERSION)))
                        throw new IllegalArgumentException("登录已失效");
                    // 先绑定快照，后面的 Sa-Token 权限检查和身份头转发共用这份数据。
                    exchange.getAttributes().put(StpInterfaceImpl.ACCESS, access);
                    var request = exchange.getRequest();
                    // 逐项校验，任何一项缺失都会阻止请求到达业务服务。
                    for (String code : PermissionRoutes.resolve(request.getMethod().name(), request.getURI().getRawPath()))
                        StpUtil.checkPermission(code);

                    // 5. 达到配置的续期阈值才延长原令牌与账号会话的 TTL，前端无需替换令牌。
                    long timeout = SaManager.getConfig().getTimeout();
                    if (remaining <= renewThreshold && remaining < timeout) {
                        StpUtil.renewTimeout(timeout);
                    }
                    exchange.getAttributes().put(UserIdFilter.USER_ID_ATTRIBUTE, userId);

                })
                .setError(this::authError);
    }

    /** 优先使用 Authorization，其次是 Nacos 配置的 satoken，最后兼容旧版 token。 */
    private String readToken(HttpHeaders headers) {
        String auth = headers.getFirst(HttpHeaders.AUTHORIZATION);
        if (StrUtil.startWithIgnoreCase(auth, AuthConstants.BEARER_PREFIX)) {
            return auth.substring(AuthConstants.BEARER_PREFIX.length()).trim();
        }
        String token = headers.getFirst(SaManager.getConfig().getTokenName());
        return StrUtil.trim(StrUtil.blankToDefault(token, headers.getFirst(AuthConstants.TOKEN_HEADER)));
    }

    /** HTTP 状态用于区分未登录和无权限，响应体沿用项目的 code、msg、data。 */
    private String authError(Throwable error) {
        boolean forbidden = error instanceof NotPermissionException || error instanceof SecurityException;
        // 服务不可用时返回 503，让客户端保留令牌，避免把临时故障当成会话过期。
        boolean unavailable = !forbidden && !(error instanceof IllegalArgumentException || error instanceof NotLoginException);
        var response = SaReactorSyncHolder.getExchange().getResponse();
        response.setStatusCode(unavailable ? HttpStatus.SERVICE_UNAVAILABLE : forbidden ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return JSONUtil.toJsonStr(Result.error(unavailable ? "鉴权服务不可用" : forbidden ? "权限不足" : "token无效"),
                JSONConfig.create().setIgnoreNullValue(false));
    }
}
