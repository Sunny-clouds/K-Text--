package cn.training.ticketing.payment;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.config.MqProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

// 只加载网关身份校验组件，支付 SDK 的配置留在支付服务内部。
@org.springframework.context.annotation.Import({
        cn.training.ticketing.common.security.InternalTrust.class,
        cn.training.ticketing.common.security.CurrentUser.class,
        cn.training.ticketing.common.security.MvcPermissionConfig.class})
@org.springframework.cloud.openfeign.EnableFeignClients
@org.springframework.scheduling.annotation.EnableScheduling
@EnableCaching
@EnableConfigurationProperties({MqProperties.class, PaymentProperties.class})
@SpringBootApplication
public class PaymentApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentApplication.class, args);
    }
}
