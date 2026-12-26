package cn.training.ticketing.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录成功后的响应数据。
 * <p>
 * 客户端拿到 token 后，可在后续请求中使用
 * {@code Authorization: Bearer <token>} 请求头通过网关认证。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVO {

    /** Sa-Token 签发的随机令牌，前端通过 Bearer 请求头携带。 */
    private String token;
    /** 数据库中保存的用户名。 */
    private String username;
    /** 服务端校验过的角色编码，供前端切换界面。 */
    private java.util.List<String> roles;
    /** 有效角色的权限并集。 */
    private java.util.List<String> permissions;
    /** 初始过期时间（毫秒），后续访问可续期，最终以服务端为准。 */
    private Long expiresAt;
}
