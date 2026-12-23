package cn.training.ticketing.user.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.user.service.UsersService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 用户账号表：保存购票人、主办方、审核员和检票员的登录身份(Users)表控制层
 *
 * @author makejava
 * @since 2026-12-23 16:03:13
 */
@RestController
@RequestMapping("users")
public class UsersController {
    /**
     * 服务对象
     */
    @Resource
    private UsersService usersService;

    /**
     * 通过主键查询单条数据
     *
     * @param id 主键
     * @return 单条数据
     */
    @GetMapping("{id}")
    public Result<Users> queryById(@PathVariable("id") String id) {
        return Result.success(this.usersService.queryById(id));
    }

    /**
     * 新增数据
     *
     * @param users 实体
     * @return 新增结果
     */
    @PostMapping
    public Result<Users> add(Users users) {
        return Result.success(this.usersService.insert(users));
    }

    /**
     * 编辑数据
     *
     * @param users 实体
     * @return 编辑结果
     */
    @PutMapping
    public Result<Users> edit(Users users) {
        return Result.success(this.usersService.update(users));
    }

    /**
     * 删除数据
     *
     * @param id 主键
     * @return 删除是否成功
     */
    @DeleteMapping
    public Result deleteById(String id) {
        return Result.success(this.usersService.deleteById(id));
    }

}
