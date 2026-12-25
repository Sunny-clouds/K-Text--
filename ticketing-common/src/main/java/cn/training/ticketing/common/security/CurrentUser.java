package cn.training.ticketing.common.security;

import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.enums.UserRole;
import cn.training.ticketing.common.exception.BusinessException;
import org.springframework.web.context.request.WebRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 每个请求独立读取网关覆盖的两个身份头，不使用表单中的用户 ID 或角色。 */
@Component
@RequestScope
@RequiredArgsConstructor
public class CurrentUser {
    private final WebRequest request;

    /** 先验证登录身份，再校验所需角色，返回用于归属判断的用户 ID。 */
    public String require(UserRole role) {
        String id = request.getHeader(AuthConstants.USER_ID_HEADER);
        if (id == null || id.isBlank()) throw new BusinessException(UNAUTHORIZED, "请先登录");
        if (!role.name().equals(request.getHeader(AuthConstants.USER_ROLE_HEADER)))
            throw new BusinessException(FORBIDDEN, "权限不足");
        return id;
    }
}
