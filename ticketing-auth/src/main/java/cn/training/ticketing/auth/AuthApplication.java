package cn.training.ticketing.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 登录注册微服务的启动类。
 * <p>
 * {@code @SpringBootApplication} 会扫描本类所在的 {@code cn.training.ticketing.auth} 包，
 * 注册控制层、业务层、异常处理器等组件。启动类本身不包含登录或注册业务逻辑。
 * </p>
 */
@SpringBootApplication
public class AuthApplication {

    /** 启动 Spring Boot 应用。 */
    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
