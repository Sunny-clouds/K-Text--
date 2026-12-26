package cn.training.ticketing.auth;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.SaManager;
import cn.training.ticketing.common.constant.AuthConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import cn.training.ticketing.auth.controller.AuthController;
import cn.training.ticketing.auth.exception.GlobalExceptionHandler;
import cn.training.ticketing.auth.mapper.AuthUserMapper;
import cn.training.ticketing.auth.service.impl.AuthServiceImpl;
import cn.training.ticketing.common.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.greaterThan;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LoginResponseTest {
    private final AuthUserMapper mapper = mock(AuthUserMapper.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new AuthController(new AuthServiceImpl(mapper, encoder)))
            .setControllerAdvice(new GlobalExceptionHandler()).build();
    private static final String BODY = """
            {"username":"demo","password":"example"}
            """;

    /** 逐个验证内置角色的登录响应，确保返回角色数组并且不包含密码哈希。 */
    @ParameterizedTest
    @EnumSource(UserRole.class)
    void returnsOnlyH5SessionFieldsInsideData(UserRole role) throws Exception {
        var user = new cn.training.ticketing.common.entity.Users();
        user.setId("1");
        user.setUsername("demo");
        when(mapper.roles("1")).thenReturn(java.util.List.of(role.name()));
        user.setPasswordHash("hash");
        user.setEnabled(1);
        when(mapper.queryByUsername("demo")).thenReturn(user);
        when(encoder.matches("example", "hash")).thenReturn(true);
        SaTokenContextMockUtil.setMockContext();
        long previous = SaManager.getConfig().getTimeout();
        SaManager.getConfig().setTimeout(7200);
        try {
            long now = System.currentTimeMillis();
            var response = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token").doesNotExist())
                    .andExpect(jsonPath("$.data.username").value("demo"))
                    .andExpect(jsonPath("$.data.roles[0]").value(role.name()))
                    .andExpect(jsonPath("$.data.expiresAt").value(greaterThan(now + 7199000L)))
                    .andExpect(jsonPath("$.code").value(1))
                    .andExpect(jsonPath("$.data.token").isNotEmpty())
                    .andExpect(jsonPath("$.data.length()").value(5))
                    .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                    .andReturn().getResponse();
            String token = new ObjectMapper().readTree(response.getContentAsByteArray()).at("/data/token").asText();
            // 令牌能反查登录 ID，登录版本保存在令牌会话中。
            org.junit.jupiter.api.Assertions.assertEquals("1", StpUtil.getLoginIdByToken(token));
            org.junit.jupiter.api.Assertions.assertEquals("0", StpUtil.getTokenSession().get(AuthConstants.SESSION_VERSION));
            StpUtil.logout();
        } finally {
            SaTokenContextMockUtil.clearContext();
            SaManager.getConfig().setTimeout(previous);
        }
    }

    @Test
    void failedLoginUsesResultMessage() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").doesNotExist())
                .andExpect(jsonPath("$.msg").value("用户名或密码错误"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }
}
