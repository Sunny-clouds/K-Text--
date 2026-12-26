package cn.training.ticketing.common.dto;

import jakarta.validation.constraints.*;
import java.util.Set;

/** 管理请求显式列出可修改字段，授权和资料编辑分开。 */
public final class RbacDTO {
    private RbacDTO() {}
    public record Username(@NotBlank @Pattern(regexp="[A-Za-z0-9_]{3,64}") String username) {}
    public record Password(@NotBlank @Size(min=6,max=72) String password) {}
    public record Enabled(@NotNull Boolean enabled) {}
    /** 用户分配角色和角色分配权限共用此结构。Set 去重，空集合清空关联，null 拒绝提交。 */
    public record Assignment(@NotNull @Size(max=200) Set<@NotNull @Positive Long> ids) {}
    /** 角色编码用于程序识别，名称用于展示。更新时服务层还会检查编码是否被改动。 */
    public record RoleForm(@NotBlank @Pattern(regexp="[A-Z][A-Z0-9_]{1,39}") String code,
                           @NotBlank @Size(max=64) String name, @NotNull @Size(max=255) String description,
                           @NotNull @Min(0) @Max(1) Integer enabled) {}
}
