package cn.training.ticketing.user.service.impl;

import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.user.mapper.UsersMapper;
import cn.training.ticketing.user.service.UsersService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 用户账号表：保存购票人、主办方、审核员和检票员的登录身份(Users)表服务实现类
 *
 * @author makejava
 * @since 2026-12-23 16:03:14
 */
@Service("usersService")
public class UsersServiceImpl implements UsersService {
    @Resource
    private UsersMapper usersMapper;

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    @Override
    public Users queryById(String id) {
        return this.usersMapper.queryById(id);
    }

    /**
     * 新增数据
     *
     * @param users 实例对象
     * @return 实例对象
     */
    @Override
    public Users insert(Users users) {
        this.usersMapper.insert(users);
        return users;
    }

    /**
     * 修改数据
     *
     * @param users 实例对象
     * @return 实例对象
     */
    @Override
    public Users update(Users users) {
        this.usersMapper.update(users);
        return this.queryById(users.getId());
    }

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    @Override
    public boolean deleteById(String id) {
        return this.usersMapper.deleteById(id) > 0;
    }
}
