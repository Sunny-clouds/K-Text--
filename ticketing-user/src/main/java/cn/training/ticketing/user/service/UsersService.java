package cn.training.ticketing.user.service;

import cn.training.ticketing.common.entity.Users;

/**
 * 用户账号表：保存购票人、主办方、审核员和检票员的登录身份(Users)表服务接口
 *
 * @author makejava
 * @since 2026-12-23 16:03:14
 */
public interface UsersService {

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    Users queryById(String id);

    /**
     * 新增数据
     *
     * @param users 实例对象
     * @return 实例对象
     */
    Users insert(Users users);

    /**
     * 修改数据
     *
     * @param users 实例对象
     * @return 实例对象
     */
    Users update(Users users);

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    boolean deleteById(String id);

}
