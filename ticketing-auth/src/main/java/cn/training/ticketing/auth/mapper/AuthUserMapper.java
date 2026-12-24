package cn.training.ticketing.auth.mapper;

import cn.training.ticketing.common.entity.Users;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录注册功能使用的用户表持久层接口。
 * <p>
 * 接口方法对应的 SQL 写在 {@code resources/mappers/AuthUserMapper.xml} 中，
 * 由 MyBatis 生成实现并注入到业务层。
 * </p>
 */
@Mapper
public interface AuthUserMapper {

    /**
     * 按用户名查询用户，用于注册查重和登录校验。
     *
     * @param username 用户名
     * @return 匹配的用户；不存在时返回 {@code null}
     */
    Users queryByUsername(String username);

    /**
     * 向 users 表插入一条新用户记录。
     *
     * @param user 已设置 ID、用户名、密码哈希、角色、状态和创建时间的用户
     * @return 受影响的行数，通常为 1
     */
    int insert(Users user);
}
