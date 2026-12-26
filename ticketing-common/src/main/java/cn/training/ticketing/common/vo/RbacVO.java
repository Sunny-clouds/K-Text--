package cn.training.ticketing.common.vo;

import java.util.List;

/** 用户中心对外数据，不包含密码哈希和内部版本号。 */
public final class RbacVO {
    private RbacVO() {}
    /** 个人中心只展示生效的角色及其权限并集。 */
    public record Profile(String id, String username, List<String> roles, List<String> permissions) {}
    /** 管理员查看的分配记录包含停用角色，不能直接用于鉴权。 */
    public record Account(String id, String username, int enabled, List<String> roles) {}
    /** id 用于建立关联，code 是稳定标识，name 可由管理员修改。 */
    public record Role(long id, String code, String name, String description, int enabled) {}
    /** module 用于权限树分组，code 用于网关和业务服务的精确校验。 */
    public record Permission(long id, String code, String name, String module) {}
}
