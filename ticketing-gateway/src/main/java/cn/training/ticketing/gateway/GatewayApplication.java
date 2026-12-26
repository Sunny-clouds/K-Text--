package cn.training.ticketing.gateway;

import cn.training.ticketing.common.security.InternalTrust;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// 网关启动入口。Spring 会扫描当前包及子包，自动注册 auth 包下的鉴权过滤器。
/** 网关只引入服务间凭据校验组件，避免加载 MVC 请求作用域的 CurrentUser。 */
@org.springframework.context.annotation.Import({InternalTrust.class})
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
