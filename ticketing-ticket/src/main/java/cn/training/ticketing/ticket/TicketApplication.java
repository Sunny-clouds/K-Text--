package cn.training.ticketing.ticket;

import cn.training.ticketing.common.cache.CatalogCache;
import cn.training.ticketing.common.security.CurrentUser;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Import;

// 只注册票务服务需要的公共组件，避免扩大整个应用的扫描范围。
@Import({CurrentUser.class, CatalogCache.class})
@EnableCaching
@SpringBootApplication
public class TicketApplication {
    public static void main(String[] args) {
        SpringApplication.run(TicketApplication.class, args);
    }
}
