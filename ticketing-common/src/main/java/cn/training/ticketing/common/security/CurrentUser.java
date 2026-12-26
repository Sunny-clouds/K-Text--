package cn.training.ticketing.common.security;

import cn.training.ticketing.common.constant.AuthConstants;
import java.util.List;
import cn.training.ticketing.common.exception.BusinessException;
import org.springframework.web.context.request.WebRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 每个请求独立读取网关覆盖的身份和权限，不使用表单中的用户 ID 或角色。 */
@Component
@RequestScope
@RequiredArgsConstructor
public class CurrentUser {
    private final WebRequest request;

    private final InternalTrust trust;

    /** 先校验服务间凭据，再读取用户 ID。活动归属检查也从这里获取当前操作者。 */
    public String id() {
        trust.verify(request.getHeader(AuthConstants.INTERNAL));
        String id = request.getHeader(AuthConstants.USER_ID_HEADER);
        if (id == null || id.isBlank()) throw new BusinessException(UNAUTHORIZED, "请先登录");
        return id;
    }

    /** Sa-Token 只读取网关为当前账号转发的权限，不接受客户端指定的身份。 */
    public List<String> permissions(Object loginId) {
        if (!id().equals(String.valueOf(loginId))) throw new BusinessException(FORBIDDEN, "身份不一致");
        String codes = request.getHeader(AuthConstants.PERMISSIONS);
        return codes == null || codes.isBlank() ? List.of() : List.of(codes.split(","));
    }
}
