package cn.training.ticketing.common.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 注册成功后的响应数据。
 * <p>只返回可公开的用户信息，不包含密码哈希等敏感字段。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegisterVO {

    /** 服务端生成的用户 ID（UUID）。 */
    private String id;
    /** 去除首尾空格后实际保存的用户名。 */
    private String username;
    /** 用户角色编码，自助注册固定为 {@code BUYER}（普通购票用户）。 */
    private java.util.List<String> roles;
}
