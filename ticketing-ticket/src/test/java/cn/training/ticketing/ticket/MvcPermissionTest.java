package cn.training.ticketing.ticket;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.spring.SaTokenContextRegister;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.common.security.MvcPermissionConfig;
import cn.training.ticketing.ticket.controller.EventsController;
import cn.training.ticketing.ticket.controller.PublicEventsController;
import cn.training.ticketing.ticket.exception.TicketExceptionHandler;
import cn.training.ticketing.ticket.service.EventsService;
import cn.training.ticketing.ticket.service.PublicEventsService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import static cn.training.ticketing.common.constant.AuthConstants.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 使用真实 SaInterceptor 和 MVC 请求上下文，不连接网关、数据库或 Redis。 */
class MvcPermissionTest {
    private static final String SECRET = "a".repeat(32);
    private final EventsService events = mock(EventsService.class);
    private final MockMvc mvc;

    @RestController
    static class Probe {
        @SaCheckLogin
        @GetMapping("/api/session")
        public String session() { return "ok"; }

        @GetMapping("/api/missing")
        public String missing() { return "unexpected"; }
    }

    MvcPermissionTest() {
        WebRequest request = mock(WebRequest.class);
        when(request.getHeader(anyString())).thenAnswer(call ->
                ((org.springframework.web.context.request.ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest().getHeader(call.getArgument(0, String.class)));
        var config = new MvcPermissionConfig(new CurrentUser(request, new InternalTrust(SECRET)));
        var context = new SaTokenContextRegister();
        SaManager.setStpInterface(config);
        class Registry extends InterceptorRegistry {
            HandlerInterceptor first() { return (HandlerInterceptor) getInterceptors().getFirst(); }
        }
        var registry = new Registry();
        config.addInterceptors(registry);
        mvc = MockMvcBuilders.standaloneSetup(new EventsController(events),
                        new PublicEventsController(mock(PublicEventsService.class)), new Probe())
                .addFilters(context.saTokenContextFilterForServlet().getFilter())
                .addInterceptors(registry.first()).setControllerAdvice(new TicketExceptionHandler()).build();
    }

    private MockHttpServletRequestBuilder trusted(MockHttpServletRequestBuilder req, String permissions) {
        return req.header(INTERNAL, SECRET).header(USER_ID_HEADER, "owner").header(PERMISSIONS, permissions);
    }

    @Test
    void deleteRequiresBothPermissions() throws Exception {
        mvc.perform(trusted(delete("/api/events/E1"), "ticket:event:delete"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(0));
        verifyNoInteractions(events);
        mvc.perform(trusted(delete("/api/events/E1"), "ticket:tier:delete,ticket:event:delete"))
                .andExpect(status().isOk());
        verify(events).delete("E1");
    }

    @Test
    void permissionsCannotBeForgedOrReused() throws Exception {
        mvc.perform(trusted(get("/api/events"), "ticket:event:list")).andExpect(status().isOk());
        mvc.perform(trusted(get("/api/events"), "ticket:event:detail")).andExpect(status().isForbidden());
        mvc.perform(get("/api/events").header(USER_ID_HEADER, "owner").header(PERMISSIONS, "ticket:event:list"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginOnlyPublicAndUndeclaredEndpoints() throws Exception {
        mvc.perform(get("/api/events/published")).andExpect(status().isOk());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
        mvc.perform(trusted(get("/api/session"), "")).andExpect(status().isOk());
        mvc.perform(trusted(get("/api/missing"), "ticket:event:list")).andExpect(status().isForbidden());
    }
}
