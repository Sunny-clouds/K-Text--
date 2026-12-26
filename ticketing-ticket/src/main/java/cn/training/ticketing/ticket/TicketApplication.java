package cn.training.ticketing.ticket;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import cn.training.ticketing.common.config.GrabProperties;
import cn.training.ticketing.common.config.MqProperties;
import cn.training.ticketing.common.cache.CatalogCache;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.common.security.MvcPermissionConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Import;

// 只注册票务服务需要的公共组件，避免扩大整个应用的扫描范围。
@Import({InternalTrust.class, MvcPermissionConfig.class, CurrentUser.class, CatalogCache.class})
@EnableCaching
@EnableConfigurationProperties({MqProperties.class, GrabProperties.class})
@SpringBootApplication
public class TicketApplication {
    public static void main(String[] args) {
        SpringApplication.run(TicketApplication.class, args);
    }
}
