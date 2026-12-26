package cn.training.ticketing.user.service;

import cn.training.ticketing.common.dto.RbacDTO.*;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.vo.RbacVO.*;
import java.util.List;
import cn.training.ticketing.common.security.AccessSnapshot;

/** 网关读取授权快照，前端读取个人资料，管理员通过独立接口维护授权。 */
public interface UsersService {
    /** 供网关校验令牌。账号不存在或已禁用时返回 null。 */
    AccessSnapshot access(String id);
    /** 返回本人有效角色及权限并集，供前端选择工作台。 */
    Profile profile(String id);
    /** 按用户名分页，保留停用角色以便核对历史分配。 */
    List<Account> accounts(int page, int size, String keyword);
    /** 只返回账号基本资料和已分配角色。 */
    Account account(String id);
    /** 创建默认购票人并返回用户 ID，其他角色需另行分配。 */
    String create(RegisterDTO form);
    /** 仅修改用户名，活动归属仍由用户 ID 关联。 */
    void rename(String id, Username form);
    /** 启停状态改变时，旧令牌失效。 */
    void enable(String id, Enabled form);
    /** 替换密码哈希并使旧令牌失效。 */
    void reset(String id, Password form);
    /** 用提交的角色 ID 替换用户全部角色，空集合表示解除所有关联。 */
    void assign(String id, Assignment form);
    /** 列出全部角色，包括停用角色。 */
    List<Role> roles();
    /** 新角色初始没有权限，需再调用 grant 分配。 */
    void createRole(RoleForm form);
    /** 修改角色资料或启用状态，角色编码保持不变。 */
    void updateRole(long id, RoleForm form);
    /** 仅允许删除未分配的自定义角色。 */
    void deleteRole(long id);
    /** 返回角色关联的权限 ID，供权限树回显。 */
    List<Long> grants(long id);
    /** 替换角色全部权限，同步更新所有持有者的授权版本。 */
    void grant(long id, Assignment form);
    /** 列出启用的权限点，前端按照 module 分组。 */
    List<Permission> catalog();
}
