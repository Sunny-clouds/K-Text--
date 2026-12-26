package cn.training.ticketing.payment.config;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 只绑定 Nacos 中的沙箱参数，不生成可能泄露私钥的 toString。 */
@Component
@Data
@ConfigurationProperties("ticketing.alipay")
public class AlipayProperties {
    private String appId;
    private String sellerId;
    private String gatewayUrl;
    private String privateKey;
    private String publicKey;
    private String productCode;
    private String signType;
    private String charset;
    private String format;
}
