package cn.training.ticketing.common.security;

import cn.training.ticketing.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 网关和内网服务共用。缺少密钥时拒绝启动，防止直连服务伪造身份。 */
public class InternalTrust {
    private final String token;

    public InternalTrust(@Value("${ticketing.rbac.token}") String token) {
        if (token.isBlank() || token.length() < 32) throw new IllegalStateException("请配置服务间认证密钥");
        this.token = token;
    }

    /** 仅用于网关构造内部请求头，禁止写入日志或对外响应。 */
    public String token() { return token; }

    /** 业务服务使用 Nacos 的共享密钥核对网关凭据，缺失或不匹配时拒绝信任身份头。 */
    public void verify(String value) {
        if (value == null || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8),
                value.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(BusinessException.Kind.UNAUTHORIZED, "请求身份无效");
        }
    }
}
