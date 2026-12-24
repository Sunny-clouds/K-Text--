package cn.training.ticketing.gateway.auth;

import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.enums.UserRole;
import org.springframework.stereotype.Component;

import java.util.List;

/** 为当前网关请求提供角色，供 StpUtil.checkRole 和 checkRoleOr 使用。 */
@Component
public class StpInterfaceImpl implements StpInterface {

    /** 每个用户只有一种角色，来源是 Auth 登录时写入账号会话 的 role 字段。 */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        var session = StpUtil.getSessionByLoginId(loginId, false);
        Object value = session == null ? null : session.get(AuthConstants.ROLE_SESSION_KEY);
        UserRole role = value instanceof String code ? UserRole.fromCode(code) : null;
        return role == null ? List.of() : List.of(role.name());
    }

    /** 当前只做角色鉴权，暂未定义单独的权限码。 */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return List.of();
    }
}
