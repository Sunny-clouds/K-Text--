package cn.training.ticketing.user.service.impl;

import cn.training.ticketing.common.cache.AccessCache;
import cn.training.ticketing.common.dto.RbacDTO.*;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.common.enums.UserRole;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.security.AccessSnapshot;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.vo.RbacVO.*;
import cn.training.ticketing.user.mapper.UsersMapper;
import cn.training.ticketing.user.service.UsersService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.*;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 用户和角色管理共用授权检查。每个写方法独立声明事务，关系和版本号一起提交。 */
@Service
@RequiredArgsConstructor
public class UsersServiceImpl implements UsersService {
    private final UsersMapper mapper;
    private final CurrentUser current;
    private final AccessCache cache;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** 每次请求读取账号状态和版本，只有授权关系按版本缓存。 */
    @Override
    @Transactional(readOnly = true)
    public AccessSnapshot access(String id) {
        Users user = mapper.find(id);
        if (user == null || user.getEnabled() != 1) return null;
        // 相同授权版本的快照可以复用，未命中时才查询角色和权限。
        return cache.load(id, user.getAuthVersion(), () -> new AccessSnapshot(id, user.getSessionVersion(),
                mapper.roles(id), mapper.permissions(id)));
    }

    @Override
    @Transactional(readOnly = true)
    public Profile profile(String id) {
        Users user = find(id);
        if (user.getEnabled() != 1) throw new BusinessException(UNAUTHORIZED, "账号已禁用");
        // 本人资料只展示生效角色，管理列表通过 assigned 保留停用角色。
        return new Profile(id, user.getUsername(), mapper.roles(id), mapper.permissions(id));
    }

    private Users find(String id) {
        Users user = mapper.find(id);
        if (user == null) throw new BusinessException(NOT_FOUND, "用户不存在");
        return user;
    }

    private Account accountOf(Users user) {
        return new Account(user.getId(), user.getUsername(), user.getEnabled(), mapper.assigned(user.getId()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Account> accounts(int page, int size, String keyword) {
        if (page < 1 || page > 1000000 || size < 1 || size > 100 || keyword.length() > 64)
            throw new BusinessException(BAD_REQUEST, "查询参数不合法");
        return mapper.accounts((page-1)*size, size, keyword).stream().map(this::accountOf).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Account account(String id) {
        return accountOf(find(id));
    }

    /** BCrypt 的输入上限按字节计算，中文等多字节字符还需单独检查。 */
    private String hash(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new BusinessException(BAD_REQUEST, "密码不能超过72字节");
        return encoder.encode(password);
    }

    /** 授权写入串行复核操作者，避免等待锁期间已被撤权。 */
    private String operator(String permission) {
        String actor = current.id();
        // 使用固定的 ADMIN 行串行处理管理写请求，锁在当前事务结束时释放。
        mapper.lockAdmin();
        if (find(actor).getEnabled() != 1 || !mapper.permissions(actor).contains(permission))
            throw new BusinessException(FORBIDDEN, "权限已变更");
        return actor;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(RegisterDTO form) {
        operator("system:user:create");
        Users user = new Users();
        // ID 由服务端生成，明文密码只交给密码编码器。
        BeanUtils.copyProperties(form, user, "password");
        user.setId(UUID.randomUUID().toString());
        user.setPasswordHash(hash(form.getPassword()));
        mapper.insert(user);
        // 新建账号默认只授予安全的注册角色。
        Role buyer = mapper.allRoles().stream().filter(r -> r.code().equals("BUYER") && r.enabled()==1)
                .findFirst().orElseThrow(() -> new BusinessException(CONFLICT, "默认角色不可用"));
        mapper.assign(user.getId(), Set.of(buyer.id()));
        return user.getId();
    }

    private boolean admin(String actor) { return mapper.roles(actor).contains("ADMIN"); }

    /** 委派管理员不得管理系统角色或超出本人授权范围的角色，包括已停用角色。 */
    private void allowed(String actor, Collection<Long> ids) {
        // 先排除无效权限 ID，系统管理员也只能分配目录中的有效权限。
        var catalog = mapper.catalog().stream().filter(p -> ids.contains(p.id())).toList();
        if (catalog.size() != ids.size()) throw new BusinessException(BAD_REQUEST, "包含无效权限");
        if (admin(actor)) return;
        var own = mapper.permissions(actor);
        if (catalog.stream().anyMatch(p -> p.code().startsWith("system:") || !own.contains(p.code())))
            throw new BusinessException(FORBIDDEN, "超出授权范围");
    }

    /** 重置高权限账号的密码也能取得其权限，因此修改目标账号前要检查其全部角色。 */
    private void target(String actor, String id) {
        find(id);
        if (actor.equals(id)) throw new BusinessException(FORBIDDEN, "不能修改自己的状态或角色");
        if (!admin(actor)) {
            var assigned = mapper.assigned(id);
            for (Role role : mapper.allRoles())
                if (assigned.contains(role.code())) allowed(actor, mapper.grants(role.id()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rename(String id, Username form) {
        target(operator("system:user:update"), id);
        mapper.rename(id, form.username());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void enable(String id, Enabled form) {
        target(operator("system:user:enable"), id);
        mapper.enable(id, form.enabled());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reset(String id, Password form) {
        String actor = operator("system:user:reset-password");
        // 有重置权限的用户可修改自己的密码，操作其他账号时还需检查目标权限。
        if (!actor.equals(id)) target(actor, id);
        mapper.password(id, hash(form.password()));
    }

    private Role role(long id) {
        Role role = mapper.role(id);
        if (role == null) throw new BusinessException(NOT_FOUND, "角色不存在");
        return role;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(String id, Assignment form) {
        String actor = operator("system:user:assign-role");
        target(actor, id);
        // 已持有的停用角色可以保留或移除，但不能新分配。
        var previous = mapper.assigned(id);
        for (long rid : form.ids()) {
            Role role = role(rid);
            if (role.enabled() != 1 && !previous.contains(role.code()))
                throw new BusinessException(CONFLICT, "不能分配停用角色");
            allowed(actor, mapper.grants(rid));
        }
        // 先校验再全量替换。空集合只删除关联，跳过批量插入。
        mapper.clearRoles(id);
        if (!form.ids().isEmpty()) mapper.assign(id, form.ids());
        // 此次只改变一名用户的角色，其他用户继续复用各自的缓存。
        mapper.bumpUser(id);
    }

    @Override
    public List<Role> roles() {
        return mapper.allRoles();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createRole(RoleForm form) {
        operator("system:role:create");
        mapper.createRole(form);
    }

    /** 保护管理员、注册默认角色和操作者本人持有的角色，防止误撤权或自行提权。 */
    private Role editable(String actor, long id) {
        Role role = role(id);
        if (Set.of("ADMIN","BUYER").contains(role.code()) || mapper.assigned(actor).contains(role.code()))
            throw new BusinessException(FORBIDDEN, "不能修改受保护角色或本人持有的角色");
        allowed(actor, mapper.grants(id));
        return role;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRole(long id, RoleForm form) {
        Role role = editable(operator("system:role:update"), id);
        if (!role.code().equals(form.code())) throw new BusinessException(BAD_REQUEST, "角色编码不可修改");
        // 停用角色保留分配记录，所有持有者下次鉴权时按新状态重新计算权限。
        mapper.updateRole(id, form);
        mapper.bumpRole(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(long id) {
        Role role = editable(operator("system:role:delete"), id);
        if (UserRole.fromCode(role.code()) != null || mapper.countUsers(id) > 0)
            throw new BusinessException(CONFLICT, "内置或已分配的角色不能删除");
        mapper.deleteRole(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> grants(long id) {
        role(id);
        return mapper.grants(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grant(long id, Assignment form) {
        String actor = operator("system:role:assign-permission");
        editable(actor, id);
        allowed(actor, form.ids());
        // 先验证原权限和新权限，再替换关联。任何一步失败都回滚到原授权状态。
        mapper.clearGrants(id);
        // 权限树全部取消勾选时仍要更新版本号。
        if (!form.ids().isEmpty()) mapper.grant(id, form.ids());
        mapper.bumpRole(id);
    }

    @Override
    public List<Permission> catalog() {
        return mapper.catalog();
    }
}
