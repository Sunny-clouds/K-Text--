package cn.training.ticketing.user.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.entity.Users;
import cn.training.ticketing.user.service.UsersService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** 仅暴露当前用户资料，不将原有 users 管理接口映射到网关。 */
@RestController
@RequiredArgsConstructor
public class CurrentUserController {
    private final UsersService usersService;

    /** 只向前端返回展示需要的字段，避免序列化密码哈希。 */
    public record UserVO(String id, String username, String role) {}

    /** 通过网关重写的用户 ID 查询数据库，忽略客户端提供的查询参数。 */
    @GetMapping("/api/user/me")
    public ResponseEntity<Result<UserVO>> me(@RequestHeader(AuthConstants.USER_ID_HEADER) String id) {
        Users user = usersService.queryById(id);
        if (user == null || !Integer.valueOf(1).equals(user.getEnabled())) {
            return ResponseEntity.status(401).body(Result.error("账号不存在或已禁用"));
        }
        return ResponseEntity.ok(Result.success(new UserVO(id, user.getUsername(), user.getRoleCode())));
    }
}
