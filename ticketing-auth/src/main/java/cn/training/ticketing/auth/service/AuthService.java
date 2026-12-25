package cn.training.ticketing.auth.service;

import cn.training.ticketing.common.dto.LoginDTO;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.vo.LoginVO;
import cn.training.ticketing.common.vo.RegisterVO;

/**
 * 登录注册服务接口。
 */
public interface AuthService {

    /**
     * 注册普通购票用户。
     *
     * @param dto 已通过格式校验的注册参数
     * @return 新用户的可公开信息
     * @throws cn.training.ticketing.common.exception.BusinessException 用户名为空、密码过长或用户名已存在时抛出
     */
    RegisterVO register(RegisterDTO dto);

    /**
     * 校验用户名和密码，由 Sa-Token 签发随机令牌。
     *
     * @param dto 已通过格式校验的登录参数
     * @return 登录令牌、用户名、角色和过期时间戳
     * @throws cn.training.ticketing.common.exception.BusinessException 用户名或密码错误、账号被禁用时抛出
     */
    LoginVO login(LoginDTO dto);
}
