package cn.training.ticketing.auth.controller;

import cn.training.ticketing.auth.service.AuthService;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.dto.LoginDTO;
import cn.training.ticketing.common.dto.RegisterDTO;
import cn.training.ticketing.common.vo.LoginVO;
import cn.training.ticketing.common.vo.RegisterVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录注册接口的控制层。
 * <p>
 * 控制层只负责接收 HTTP 请求、触发参数校验并包装统一响应；
 * 密码校验、用户写入、登录会话管理等业务均由 {@link AuthService} 完成。
 * </p>
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    /** 业务层接口，由 Spring 通过构造器注入具体实现 AuthServiceImpl。 */
    private final AuthService authService;

    /**
     * 注册接口：{@code POST /api/auth/register}。
     *
     * @param dto 注册请求体，包含用户名和密码；{@code @Valid} 会先执行 DTO 上的校验注解
     * @return 包含新用户 ID、用户名、角色编码的统一响应，不返回密码
     */
    @PostMapping("/register")
    public Result<RegisterVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(authService.register(dto));
    }

    /**
     * 登录接口：{@code POST /api/auth/login}。
     *
     * @param dto 登录请求体，包含用户名和密码；{@code @Valid} 会先执行 DTO 上的校验注解
     * @return 包含 Sa-Token 登录令牌、用户名、角色和过期时间戳的统一响应
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(authService.login(dto));
    }
}
