package cn.training.ticketing.user.controller;

import cn.training.ticketing.common.dto.RbacDTO.*;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.vo.RbacVO.*;
import java.util.List;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.user.service.UsersService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 用户管理只接收专用 DTO。密码和授权使用独立接口。 */
@RestController
@RequestMapping("/api/user/admin")
@RequiredArgsConstructor
public class UsersController {
    private final UsersService service;

    /** 按用户名搜索账号，页码从 1 开始。 */
    @SaCheckPermission("system:user:list")
    @GetMapping("/users")
    public Result<List<Account>> accounts(@RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="20") int size, @RequestParam(defaultValue="") String keyword) {
        return Result.success(service.accounts(page, size, keyword));
    }

    @SaCheckPermission("system:user:detail")
    @GetMapping("/users/{id}")
    public Result<Account> account(@PathVariable String id) {
        return Result.success(service.account(id));
    }

    /** 复用注册参数，创建账号时不能直接指定角色或启用状态。 */
    @SaCheckPermission("system:user:create")
    @PostMapping("/users")
    public Result<String> create(@Valid @RequestBody RegisterDTO form) {
        return Result.success(service.create(form));
    }

    @SaCheckPermission("system:user:update")
    @PutMapping("/users/{id}")
    public Result<Void> rename(@PathVariable String id, @Valid @RequestBody Username form) {
        service.rename(id, form);
        return Result.success();
    }

    /** 启停单独鉴权，普通资料编辑权限不能用于停用账号。 */
    @SaCheckPermission("system:user:enable")
    @PutMapping("/users/{id}/enabled")
    public Result<Void> enable(@PathVariable String id, @Valid @RequestBody Enabled form) {
        service.enable(id, form);
        return Result.success();
    }

    @SaCheckPermission("system:user:reset-password")
    @PutMapping("/users/{id}/reset-password")
    public Result<Void> reset(@PathVariable String id, @Valid @RequestBody Password form) {
        service.reset(id, form);
        return Result.success();
    }

    /** ids 是保存后的完整角色集合，包含要保留的旧角色。 */
    @SaCheckPermission("system:user:assign-role")
    @PutMapping("/users/{id}/roles")
    public Result<Void> assign(@PathVariable String id, @Valid @RequestBody Assignment form) {
        service.assign(id, form);
        return Result.success();
    }

    /** 角色管理表格和角色选择框共用此接口。 */
    @SaCheckPermission("system:role:list")
    @GetMapping("/roles")
    public Result<List<Role>> roles() {
        return Result.success(service.roles());
    }

    @SaCheckPermission("system:role:create")
    @PostMapping("/roles")
    public Result<Void> createRole(@Valid @RequestBody RoleForm form) {
        service.createRole(form);
        return Result.success();
    }

    @SaCheckPermission("system:role:update")
    @PutMapping("/roles/{id}")
    public Result<Void> updateRole(@PathVariable long id, @Valid @RequestBody RoleForm form) {
        service.updateRole(id, form);
        return Result.success();
    }

    @SaCheckPermission("system:role:delete")
    @DeleteMapping("/roles/{id}")
    public Result<Void> deleteRole(@PathVariable long id) {
        service.deleteRole(id);
        return Result.success();
    }

    /** 只返回勾选的权限 ID，节点名称由权限目录提供。 */
    @SaCheckPermission("system:role:assign-permission")
    @GetMapping("/roles/{id}/permissions")
    public Result<List<Long>> grants(@PathVariable long id) {
        return Result.success(service.grants(id));
    }

    /** 保存权限树的叶子节点 ID，模块节点仅用于前端分组。 */
    @SaCheckPermission("system:role:assign-permission")
    @PutMapping("/roles/{id}/permissions")
    public Result<Void> grant(@PathVariable long id, @Valid @RequestBody Assignment form) {
        service.grant(id, form);
        return Result.success();
    }

    /** 返回全部可用权限点，区别于用户本人的权限列表。 */
    @SaCheckPermission("system:permission:list")
    @GetMapping("/permissions")
    public Result<List<Permission>> catalog() {
        return Result.success(service.catalog());
    }
}
