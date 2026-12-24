package cn.training.ticketing.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 认证服务的基础组件配置。
 * <p>
 * 认证服务只使用 {@code spring-security-crypto} 生成和校验 BCrypt 密码；
 * 请求的登录拦截与角色鉴权统一由网关的 Sa-Token 过滤器完成。
 * </p>
 */
@Configuration
public class AuthConfig {

    /**
     * 注册密码编码器，注册时用 encode 生成 BCrypt 哈希，登录时用 matches 校验明文密码。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
