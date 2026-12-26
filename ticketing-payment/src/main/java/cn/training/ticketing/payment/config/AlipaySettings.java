package cn.training.ticketing.payment.config;

import cn.training.ticketing.common.config.PaymentProperties;
import com.alipay.api.AlipayClient;
import com.alipay.api.AlipayConfig;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.internal.util.AlipaySignature;
import org.springframework.stereotype.Component;
import java.security.KeyFactory;
import java.security.spec.*;
import java.util.*;

/** 启动时检查 Nacos 凭据，只允许沙箱网关，防止配置错误把测试订单发到正式环境。 */
@Component
public class AlipaySettings {
    private final AlipayClient client;
    private final AlipayProperties alipay;
    public final String notifyUrl, returnUrl;

    public AlipaySettings(AlipayProperties alipay, PaymentProperties payment) {
        this.alipay = alipay;
        notifyUrl = Objects.toString(payment.notifyUrl(),"").trim();
        returnUrl = payment.returnUrl();
        try {
            if (!alipay.getAppId().matches("[0-9]{16}") || !alipay.getSellerId().matches("[0-9]{16}")
                    || !"https://openapi-sandbox.dl.alipaydev.com/gateway.do".equals(gateway())
                    || !"RSA2".equals(alipay.getSignType()) || !"UTF-8".equalsIgnoreCase(alipay.getCharset())
                    || !"json".equalsIgnoreCase(alipay.getFormat())
                    || !"FAST_INSTANT_TRADE_PAY".equals(productCode())) throw new IllegalArgumentException();
            var factory = KeyFactory.getInstance("RSA");
            factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(alipay.getPrivateKey())));
            factory.generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(alipay.getPublicKey())));
            var cfg = new AlipayConfig();
            cfg.setServerUrl(gateway());
            cfg.setAppId(alipay.getAppId());
            cfg.setPrivateKey(alipay.getPrivateKey());
            cfg.setAlipayPublicKey(alipay.getPublicKey());
            cfg.setSignType(alipay.getSignType());
            cfg.setCharset(alipay.getCharset());
            cfg.setFormat(alipay.getFormat());
            cfg.setConnectTimeout(payment.connectTimeoutMs());
            cfg.setReadTimeout(payment.readTimeoutMs());
            client = new DefaultAlipayClient(cfg);
        } catch (Exception ignored) {
            // 不透传 SDK 异常和原始配置，避免私钥进入控制台日志。
            throw new IllegalStateException("请检查 Nacos 的 ticketing-alipay.yml 沙箱参数和密钥格式");
        }
    }

    public String gateway() { return alipay.getGatewayUrl(); }
    public String productCode() { return alipay.getProductCode(); }
    public AlipayClient client() { return client; }

    /** 除验签外，还必须核对通知所属应用和收款账户。 */
    public boolean merchant(Map<String,String> data) {
        return alipay.getAppId().equals(data.get("app_id")) && alipay.getSellerId().equals(data.get("seller_id"));
    }

    public boolean verify(Map<String,String> params) throws Exception {
        return alipay.getSignType().equals(params.get("sign_type"))
                && AlipaySignature.rsaCheckV1(new HashMap<>(params),alipay.getPublicKey(),
                        alipay.getCharset(),alipay.getSignType());
    }
}
