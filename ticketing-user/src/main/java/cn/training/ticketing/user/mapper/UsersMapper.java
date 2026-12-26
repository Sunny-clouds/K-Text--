package cn.training.ticketing.user.mapper;

import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.common.dto.RbacDTO.RoleForm;
import cn.training.ticketing.common.vo.RbacVO.*;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Set;

/** 读账号时只选鉴权和展示字段，密码哈希仅允许写入。 */
@Mapper
public interface UsersMapper {
    Users find(String id);
    List<Users> accounts(@Param("offset") int offset, @Param("size") int size, @Param("keyword") String keyword);
    /** 管理页面使用完整的分配记录，包含停用角色。 */
    List<String> assigned(String id);
    /** 鉴权只使用启用的角色。 */
    List<String> roles(String id);
    /** 多个角色授予同一权限时只返回一次。 */
    List<String> permissions(String id);
    List<Role> allRoles();
    Role role(long id);
    List<Permission> catalog();
    List<Long> grants(long id);
    /** 锁住固定的管理员角色行，调用方必须处于写事务中。 */
    long lockAdmin();
    void insert(Users user);
    void rename(@Param("id") String id, @Param("name") String name);
    void enable(@Param("id") String id, @Param("enabled") boolean enabled);
    void password(@Param("id") String id, @Param("hash") String hash);
    /** 与 assign 和 bumpUser 在同一事务中执行。 */
    void clearRoles(String id);
    void assign(@Param("id") String id, @Param("ids") Set<Long> ids);
    /** 修改单个用户的角色后递增该用户的授权版本。 */
    void bumpUser(String id);
    void createRole(RoleForm role);
    void updateRole(@Param("id") long id, @Param("form") RoleForm form);
    int countUsers(long id);
    void deleteRole(long id);
    /** 清空该角色的权限关联，保留权限目录及其他角色的授权。 */
    void clearGrants(long id);
    void grant(@Param("id") long id, @Param("ids") Set<Long> ids);
    /** 角色状态或权限变更时，批量递增所有持有者的授权版本。 */
    void bumpRole(long id);
}
