package cn.training.ticketing.gateway.auth;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.reactor.spring.SaTokenContextForSpringReactor;
import cn.training.ticketing.gateway.config.SaTokenGatewayConfig;
import cn.training.ticketing.gateway.filter.UserIdFilter;
import org.springframework.web.server.WebFilter;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import cn.training.ticketing.common.constant.AuthConstants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.time.Duration;
import java.util.UUID;
import java.util.List;
import cn.training.ticketing.common.security.AccessSnapshot;
import cn.training.ticketing.common.security.InternalTrust;
import static org.mockito.Mockito.*;

import static org.junit.jupiter.api.Assertions.*;

class SaTokenGatewayConfigTest {

    @org.junit.jupiter.api.BeforeEach
    void configureSession() {
        // 单元测试不启动 Spring，手动注册生产环境使用的 会话逻辑和角色来源。
        new cn.dev33.satoken.reactor.spring.SaTokenContextRegister();
        SaManager.setSaTokenContext(new SaTokenContextForSpringReactor());
        SaManager.setStpInterface(new StpInterfaceImpl());
        SaManager.getConfig().setTokenName("satoken").setTimeout(7200);
    }

    /** 签发测试令牌并模拟用户服务返回的权限集。CUSTOM 故意缺少创建票档的权限。 */
    private String issue(String id, String role, long seconds) {
        String token = StpUtil.createLoginSession(id, new SaLoginParameter().setTimeout(seconds));
        StpUtil.getTokenSessionByToken(token).set(AuthConstants.SESSION_VERSION, "0");
        List<String> codes = switch (role) {
            case "ORGANIZER" -> List.of("ticket:event:create","ticket:tier:create","ticket:tier:update");
            case "REVIEWER" -> List.of("ticket:review:approve");
            case "ADMIN" -> List.of("system:user:list");
            case "SHOPPER" -> List.of("payment:order:create","payment:order:status","payment:order:query","ticket:order:create","ticket:order:result","ticket:order:list","ticket:order:cancel");
            case "HOST" -> List.of("ticket:order:manage-list","ticket:order:statistics","ticket:inventory:detail");
            case "CUSTOM" -> List.of("ticket:event:create");
            default -> List.of();
        };
        when(client.load(id)).thenReturn(new AccessSnapshot(id, 0, List.of(role), codes));
        return token;
    }

    private final AccessClient client = mock(AccessClient.class);
    private final WebFilter filter = new SaTokenGatewayConfig(1800, 7200).saReactorFilter(client);

    // 每行依次给出角色、请求方法、路径、预期状态码。每种场景都验证三种令牌请求头。
    @ParameterizedTest
    @CsvSource({
            "SHOPPER,POST,/api/payment/alipay/create,200",
            "SHOPPER,GET,/api/payment/status/ORD1,200",
            "SHOPPER,POST,/api/payment/query/ORD1,200",
            "SHOPPER,GET,/api/payment/exceptions,403",
            "SHOPPER,GET,/api/payment/alipay/notify,403",
            "SHOPPER,POST,/api/orders/grab,200",
            "SHOPPER,GET,/api/orders/grab/E01/REQ1,200",
            "SHOPPER,GET,/api/orders,200",
            "SHOPPER,POST,/api/orders/ORD1/cancel,200",
            "SHOPPER,GET,/api/orders/organizer,403",
            "HOST,GET,/api/orders/organizer/statistics,200",
            "HOST,GET,/api/events/E01/inventory,200",
            "HOST,POST,/api/orders/grab,403",
            "BUYER,POST,/api/payment/pay,403",
            "BUYER,POST,/api/events,403",
            "REVIEWER,POST,/api/events/reviews/E1/approve,200",
            "ORGANIZER,POST,/api/events/reviews/E1/reject,403",
            "BUYER,GET,/api/events/reviews,403",
            "REVIEWER,POST,/api/events/E1/publish,403",
            "BUYER,DELETE,/api/tiers,403",
            "REVIEWER,GET,/api/orders,403",
            "GATE,POST,/api/refund-requests,403",
            "ORGANIZER,GET,/api/tickets,403",
            "GATE,POST,/api/payment,403",
            "ORGANIZER,POST,/api/events,200",
            "ORGANIZER,PUT,/api/events/E1/tiers/1,200",
            "ORGANIZER,GET,/api/orders/1,403",
            "REVIEWER,GET,/api/events/1,403",
            "REVIEWER,POST,/api/payment/pay,403",
            "GATE,POST,/api/checkin,403",
            "GATE,GET,/api/tickets/1,403",
            "BUYER,POST,/api/checkin,403",
            "ADMIN,GET,/api/events,403",
            "ADMIN,GET,/api/user/admin/users,200",
            "CUSTOM,POST,/api/events,403"
    })
    void checksSessionRole(String role, String method, String path, int status) {
        String id = UUID.randomUUID().toString();
        String token = issue(id, role, 60);
        check(method, path, "Authorization", "Bearer " + token, status, id);
        check(method, path, "token", token, status, id);
        check(method, path, "satoken", token, status, id);
    }

    @Test
    void renewsSameTokenAndLogoutInvalidatesIt() {
        String token = issue("renew", "BUYER", 600);
        check("GET", "/api/user/me", "token", token, 200, "renew");
        assertTrue(StpUtil.getStpLogic().getTokenTimeout(token) > 7100);
        check("POST", "/api/auth/logout", "token", token, 200, null);
        check("GET", "/api/events", "token", token, 401, null);
    }

    @Test
    void expiredTokenIsRejected() throws InterruptedException {
        String token = issue("1", "BUYER", 1);
        Thread.sleep(1100);
        check("GET", "/api/events", "Authorization", "Bearer " + token, 401, null);
    }

    @Test
    void publicAndProtectedRequests() {
        check("POST", "/api/auth/login", "token", "fake", 200, null);
        check("POST", "/api/auth/register", "Authorization", "Bearer fake", 200, null);
        check("GET", "/actuator/health", "token", "fake", 200, null);
        // 白名单必须同时匹配路径和方法，预检请求可匿名通过。
        // 匿名用户只能读取公开列表，不能写入或访问原始详情。
        check("GET", "/api/events/published", "token", "", 200, null);
        check("GET", "/api/events/published/E01", "token", "", 200, null);
        check("GET", "/api/events/published/E01/stocks", "token", "", 200, null);
        check("GET", "/api/events/published/E01/tiers", "token", "", 200, null);
        check("POST", "/api/events/published", "token", "", 401, null);
        check("GET", "/api/events/E03", "token", "", 401, null);
        check("OPTIONS", "/api/events", "token", "", 200, null);
        check("POST", "/actuator/health", "token", "", 401, null);
        check("GET", "/api/auth/login", "token", "fake", 401, null);
        check("GET", "/api/events", "token", "", 401, null);
    }

    /** 不提前续期，也不接受未知令牌。 */
    @Test
    void leavesFreshTokenAlone() {
        String token = issue("fresh", "BUYER", 3600);
        check("GET", "/api/user/me", "token", token, 200, "fresh");
        assertTrue(StpUtil.getStpLogic().getTokenTimeout(token) <= 3600);
        check("GET", "/api/events", "token", "unknown", 401, null);
    }

    @Test
    // 保持令牌不变，先撤销权限验证 403，再改变登录版本验证 401。
    void sameTokenSeesRevocationAndPasswordReset() {
        String token = issue("changed", "ADMIN", 3600);
        check("GET", "/api/user/admin/users", "token", token, 200, "changed");
        when(client.load("changed")).thenReturn(new AccessSnapshot("changed", 0, List.of(), List.of()));
        check("GET", "/api/user/admin/users", "token", token, 403, null);
        when(client.load("changed")).thenReturn(new AccessSnapshot("changed", 1, List.of(), List.of()));
        check("GET", "/api/user/me", "token", token, 401, null);
    }

    private void check(String method, String path, String header, String value, int status, String id) {
        // 故意传入伪造的用户 ID，检查过滤器能否清除它或用会话中的真实 ID 覆盖它。
        var request = MockServerHttpRequest.method(HttpMethod.valueOf(method), path)
                .header("X-User-Id", "fake").header(AuthConstants.INTERNAL,"fake").header(AuthConstants.PERMISSIONS,"fake").header(header, value).build();
        var exchange = MockServerWebExchange.from(request);
        // 用回调模拟下游。只有过滤器放行时才会执行回调并返回 200。
        filter.filter(exchange, verified -> new UserIdFilter(new InternalTrust("a".repeat(32))).filter(verified, next -> {
            HttpHeaders headers = next.getRequest().getHeaders();
            assertEquals(id, headers.getFirst("X-User-Id"));
            assertNotEquals("fake", headers.getFirst(AuthConstants.PERMISSIONS));
            assertNotEquals("fake", headers.getFirst(AuthConstants.INTERNAL));
            assertNull(headers.getFirst("token"));
            assertNull(headers.getFirst("satoken"));
            assertNull(headers.getFirst("Authorization"));
            next.getResponse().setStatusCode(HttpStatus.OK);
            return next.getResponse().setComplete();
        })).block(Duration.ofSeconds(5));
        assertEquals(HttpStatus.valueOf(status), exchange.getResponse().getStatusCode());
        // 错误响应既要有正确的 HTTP 状态，也要符合前端统一响应格式。
        if (status != 200) {
            var body = cn.hutool.json.JSONUtil.parseObj(exchange.getResponse().getBodyAsString().block());
            assertEquals(0, body.getInt("code"));
            assertEquals(status == 401 ? "token无效" : "权限不足", body.getStr("msg"));
            assertTrue(body.containsKey("data"));
        }
    }
}
