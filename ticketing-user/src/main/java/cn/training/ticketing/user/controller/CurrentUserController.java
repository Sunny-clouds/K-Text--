package cn.training.ticketing.user.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.security.AccessSnapshot;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.common.vo.RbacVO.Profile;
import cn.training.ticketing.user.service.UsersService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 分别提供浏览器个人资料和网关内部鉴权，两条路径的身份来源和响应字段不同。 */
@RestController
@RequiredArgsConstructor
public class CurrentUserController {
    private final UsersService service;
    private final CurrentUser current;
    private final InternalTrust trust;

    /** 从可信请求头取得本人 ID，客户端不能指定要查看的用户。 */
    @SaCheckLogin
    @GetMapping("/api/user/me")
    public Result<Profile> me() { return Result.success(service.profile(current.id())); }

    /** 网关使用独立的内网认证，禁用账号返回空响应。 */
    @GetMapping("/internal/rbac/{id}")
    public AccessSnapshot access(@RequestHeader(AuthConstants.INTERNAL) String token, @PathVariable String id) {
        // 内部调用先验证服务间凭据，再使用路径中的用户 ID。
        trust.verify(token);
        return service.access(id);
    }
}
