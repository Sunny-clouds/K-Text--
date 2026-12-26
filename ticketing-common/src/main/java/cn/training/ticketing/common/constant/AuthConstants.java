package cn.training.ticketing.common.constant;

/**
 * 认证服务与网关共用的 Sa-Token 会话字段和可信身份请求头。
 */
public final class AuthConstants {

    /** 每个令牌独立记录登录时的账号版本。 */
    public static final String SESSION_VERSION = "sessionVersion";
    /** 服务间身份凭据的请求头名称，实际值从外部配置读取。 */
    public static final String INTERNAL = "X-Ticketing-Internal";
    /** 网关将本次请求的有效权限编码用逗号连接后传给业务服务。 */
    public static final String PERMISSIONS = "X-User-Permissions";

    /** 网关认证通过后写入下游的可信用户 ID 请求头。 */
    public static final String USER_ID_HEADER = "X-User-Id";

    /** 旧版角色头只清除，不再用于鉴权。 */
    public static final String USER_ROLE_HEADER = "X-User-Role";
    /** Sa-Token 默认令牌名称，网关也兼容读取该请求头。 */
    public static final String TOKEN_HEADER = "token";
    /** 客户端传递 Bearer 令牌的标准请求头。 */
    public static final String AUTHORIZATION_HEADER = "Authorization";
    /** Bearer 令牌前缀。 */
    public static final String BEARER_PREFIX = "Bearer ";

    private AuthConstants() {
    }
}
