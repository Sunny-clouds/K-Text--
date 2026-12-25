package cn.training.ticketing.common.constant;

/**
 * 认证服务与网关共用的 Sa-Token 会话字段和可信身份请求头。
 */
public final class AuthConstants {

    /** 登录时写入账号会话，网关从同一会话读取角色。 */
    public static final String ROLE_SESSION_KEY = "role";

    /** 网关认证通过后写入下游的可信用户 ID 请求头。 */
    public static final String USER_ID_HEADER = "X-User-Id";

    /** 网关从登录会话读取并覆盖的角色，供下游服务复核操作权限。 */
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
