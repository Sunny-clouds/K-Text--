package cn.training.ticketing.gateway.auth;

import cn.dev33.satoken.reactor.context.SaReactorSyncHolder;
import cn.dev33.satoken.stp.StpInterface;
import cn.training.ticketing.common.security.AccessSnapshot;
import org.springframework.stereotype.Component;
import java.util.List;

/** 同一次请求只读取一次授权快照，多角色权限已去重。 */
@Component
public class StpInterfaceImpl implements StpInterface {
    public static final String ACCESS = AccessSnapshot.class.getName();

    /** 只允许读取本次请求对应用户的快照，避免用当前用户的权限判断其他账号。 */
    private AccessSnapshot current(Object id) {
        AccessSnapshot access = SaReactorSyncHolder.getExchange().getRequiredAttribute(ACCESS);
        if (!access.id().equals(id.toString())) throw new SecurityException();
        return access;
    }

    @Override
    public List<String> getPermissionList(Object id, String type) { return current(id).permissions(); }

    @Override
    public List<String> getRoleList(Object id, String type) { return current(id).roles(); }
}
