package cn.training.ticketing.user;

import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.common.security.MvcPermissionConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@EnableCaching
/** 按需注册公共鉴权组件，用户服务负责读取数据库版本并维护授权缓存。 */
@org.springframework.context.annotation.Import({cn.training.ticketing.common.cache.AccessCache.class, InternalTrust.class, MvcPermissionConfig.class, cn.training.ticketing.common.security.CurrentUser.class})
@SpringBootApplication
public class UserApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
