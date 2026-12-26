package cn.training.ticketing.common.security;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import cn.training.ticketing.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 由用户、票务和支付服务导入。网关负责令牌校验，MVC 在调用控制器前执行 Sa-Token 注解。 */
@Configuration(proxyBeanMethods = false)
public class MvcPermissionConfig implements WebMvcConfigurer, StpInterface {
    private final CurrentUser current;

    public MvcPermissionConfig(CurrentUser current) {
        this.current = current;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return current.permissions(loginId);
    }

    /** 业务接口按权限点授权，网关不转发角色列表。 */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        return List.of();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                     Object handler) throws Exception {
                if (!(handler instanceof HandlerMethod method)) return true;
                if (method.hasMethodAnnotation(SaIgnore.class)) return true;
                // 新增接口必须显式声明权限、仅登录或公开访问，漏写注解时拒绝访问。
                if (!method.hasMethodAnnotation(SaCheckPermission.class)
                        && !method.hasMethodAnnotation(SaCheckLogin.class))
                    throw new BusinessException(FORBIDDEN, "接口未声明访问权限");

                // id() 先验证服务间密钥。仅在注解检查期间绑定可信身份，不签发第二份令牌。
                StpUtil.switchTo(current.id());
                try {
                    return super.preHandle(request, response, handler);
                } catch (NotPermissionException e) {
                    throw new BusinessException(FORBIDDEN, "权限不足");
                } catch (NotLoginException e) {
                    throw new BusinessException(UNAUTHORIZED, "请先登录");
                } finally {
                    StpUtil.endSwitch();
                }
            }
        }).addPathPatterns("/api/**");
    }
}
