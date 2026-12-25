package cn.training.ticketing.gateway.config;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.exception.NotRoleException;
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
import static cn.training.ticketing.common.enums.UserRole.*;

/** 网关统一处理登录和角色权限。Nacos 的 routes 只负责选择下游服务。 */
@Configuration
public class SaTokenGatewayConfig {

    /** 剩余 30 分钟以内才续期，避免每个请求都改写 Redis。 */
    private static final long RENEW_THRESHOLD = 30 * 60;

    @Bean
    public SaReactorFilter saReactorFilter() {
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
                    SaRouter.match(POST).match("/api/auth/login", "/api/auth/register").stop();
                    SaRouter.match(GET).match("/actuator/health").stop();
                    // 公开列表、已发布详情和票档。
                    SaRouter.match(GET).match("/api/events/published", "/api/events/published/*", "/api/events/published/*/tiers").stop();

                    // 2. 将前端的 Bearer 或兼容请求头交给 Sa-Token 查询 Redis 登录状态。
                    var exchange = SaReactorSyncHolder.getExchange();
                    String token = readToken(exchange.getRequest().getHeaders());
                    if (StrUtil.isBlank(token)) {
                        throw new IllegalArgumentException("缺少登录令牌");
                    }
                    StpUtil.setTokenValueToStorage(token);
                    StpUtil.checkLogin();

                    // 3. 只认可四种角色。未单独限制的接口也必须有合法登录身份。
                    String userId = StpUtil.getLoginIdAsString();
                    long remaining = StpUtil.getTokenTimeout();
                    if (StrUtil.isBlank(userId) || remaining < 0
                            || StpUtil.getRoleList().isEmpty()) {
                        throw new IllegalArgumentException("登录身份无效");
                    }

                    // 4. 审核路径嵌套在活动路径下，必须排除主办方写权限规则，避免同时要求两种角色。
                    SaRouter.match("/api/checkin/**")
                            .check(r -> StpUtil.checkRole(GATE.name()));
                    SaRouter.match("/api/events/reviews", "/api/events/reviews/**")
                            .check(r -> StpUtil.checkRole(REVIEWER.name()));
                    SaRouter.match("/api/events/**", "/api/tiers/**")
                            .notMatch("/api/events/reviews", "/api/events/reviews/**")
                            .match(POST, PUT, PATCH, DELETE)
                            .check(r -> StpUtil.checkRole(ORGANIZER.name()));
                    SaRouter.match("/api/orders/**", "/api/refund-requests/**")
                            .check(r -> StpUtil.checkRoleOr(BUYER.name(), ORGANIZER.name()));
                    SaRouter.match("/api/tickets/**")
                            .check(r -> StpUtil.checkRoleOr(BUYER.name(), GATE.name()));
                    SaRouter.match("/api/payment/**")
                            .check(r -> StpUtil.checkRole(BUYER.name()));

                    // 5. 注销直接删除当前令牌，不再维护额外的黑名单。
                    SaRouter.match(POST).match("/api/auth/logout").check(r -> {
                        StpUtil.logout();
                        exchange.getResponse().setStatusCode(HttpStatus.OK);
                        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                        SaRouter.back(JSONUtil.toJsonStr(Result.success(), JSONConfig.create().setIgnoreNullValue(false)));
                    });

                    // 6. 接近过期才延长原令牌与账号会话的 TTL，前端无需替换令牌。
                    long timeout = SaManager.getConfig().getTimeout();
                    if (remaining <= RENEW_THRESHOLD && remaining < timeout) {
                        StpUtil.renewTimeout(timeout);
                    }
                    exchange.getAttributes().put(UserIdFilter.USER_ID_ATTRIBUTE, userId);
                    exchange.getAttributes().put(AuthConstants.USER_ROLE_HEADER, StpUtil.getRoleList().getFirst());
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
        boolean forbidden = error instanceof NotRoleException;
        var response = SaReactorSyncHolder.getExchange().getResponse();
        response.setStatusCode(forbidden ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return JSONUtil.toJsonStr(Result.error(forbidden ? "权限不足" : "token无效"),
                JSONConfig.create().setIgnoreNullValue(false));
    }
}
