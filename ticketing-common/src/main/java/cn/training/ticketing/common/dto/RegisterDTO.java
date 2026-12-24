package cn.training.ticketing.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册接口的请求参数。
 * <p>
 * 注册时只接收用户名和密码，用户 ID、角色、账号状态均由服务端生成或决定，
 * 防止客户端通过请求体自行指定管理员角色。
 * </p>
 */
@Data
public class RegisterDTO {

    /** 登录用户名，只允许字母、数字和下划线，长度为 3～64 个字符。 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 64, message = "用户名长度必须为3到64个字符")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "用户名只能包含字母、数字和下划线")
    private String username;

    /** 密码明文，长度为 6～72 个字符；业务层还会额外检查 UTF-8 编码不超过 72 字节。 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 72, message = "密码长度必须为6到72个字符")
    private String password;
}
