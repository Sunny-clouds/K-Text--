package cn.training.ticketing.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 登录接口的请求参数。
 * <p>
 * 字段上的 Jakarta Validation 注解在控制层使用 {@code @Valid} 时生效，
 * 校验失败会由认证服务的全局异常处理器转换为 400 响应。
 * </p>
 */
@Data
public class LoginDTO {

    /** 登录用户名，不能为空且长度不超过 64 个字符；业务层会先去除首尾空格。 */
    @NotBlank(message = "用户名不能为空")
    @Size(max = 64, message = "用户名长度不能超过64个字符")
    private String username;

    /** 登录密码明文，仅用于本次密码校验，不会保存到数据库或写入响应。 */
    @NotBlank(message = "密码不能为空")
    @Size(max = 72, message = "密码长度不能超过72个字符")
    private String password;
}
