package cn.training.ticketing.common.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户账号表：保存购票人、主办方、审核员和检票员的登录身份(Users)实体类
 *
 * @author makejava
 * @since 2026-12-23 16:03:14
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Users implements Serializable {
    private static final long serialVersionUID = 652705412507620522L;
    /**
     * 用户唯一ID，业务端生成；其他服务通过该ID关联用户
     */
    private String id;
    /**
     * 登录账号，全库唯一
     */
    private String username;
    /**
     * 登录密码哈希值，例如BCrypt，不保存明文密码
     */
    private String passwordHash;
    /** 禁用账号或重置密码后，之前签发的所有令牌永久失效。 */
    private long sessionVersion;
    /** 角色或授权变化后切换 Redis 缓存版本。 */
    private long authVersion;
    /**
     * 账号是否启用：1启用，0停用
     */
    private Integer enabled;
    /**
     * 账号创建时间
     */
    private LocalDateTime createdAt;

}
