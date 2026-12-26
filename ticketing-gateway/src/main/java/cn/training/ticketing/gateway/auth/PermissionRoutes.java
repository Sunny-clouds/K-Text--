package cn.training.ticketing.gateway.auth;

import java.util.HashMap;
import java.util.Map;

/** 方法与路径精确匹配。只将合法 ID 段归一化，新增接口必须显式登记。 */
public final class PermissionRoutes {
    private static final Map<String, String[]> RULES = new HashMap<>();
    private static final String EVENT = "/api/events";
    private static final String TIER = EVENT + "/{id}/tiers";
    private static final String REVIEW = EVENT + "/reviews";
    private static final String USER = "/api/user/admin/users";
    private static final String ROLE = "/api/user/admin/roles";

    static {
        // 空权限数组表示仅要求有效登录。未登记的路径在 resolve 中直接拒绝。
        add("GET", "/api/user/me");
        // 买家支付与管理员异常查询分别授权。
        add("POST", "/api/payment/alipay/create", "payment:order:create");
        add("GET", "/api/payment/status/{id}", "payment:order:status");
        add("POST", "/api/payment/query/{id}", "payment:order:query");
        add("GET", "/api/payment/records", "payment:record:list");
        add("GET", "/api/payment/records/{id}", "payment:record:detail");
        add("GET", "/api/payment/exceptions", "payment:record:manage");
        String order = "/api/orders";
        add("POST", order + "/preview", "ticket:order:preview");
        add("POST", order + "/grab", "ticket:order:create");
        add("GET", order + "/grab/{event}/{request}", "ticket:order:result");
        add("GET", order, "ticket:order:list");
        add("GET", order + "/{id}", "ticket:order:detail");
        add("GET", order + "/{id}/status", "ticket:order:status");
        add("GET", order + "/{id}/logs", "ticket:order:logs");
        add("POST", order + "/{id}/cancel", "ticket:order:cancel");
        add("GET", order + "/organizer", "ticket:order:manage-list");
        add("GET", order + "/organizer/{id}", "ticket:order:manage-detail");
        add("GET", order + "/organizer/statistics", "ticket:order:statistics");
        add("GET", EVENT + "/{id}/inventory", "ticket:inventory:detail");
        add("GET", EVENT, "ticket:event:list");
        add("GET", EVENT + "/{id}", "ticket:event:detail");
        // 活动与首批票档一起保存，组合操作要同时满足两项权限。
        add("POST", EVENT, "ticket:event:create", "ticket:tier:create");
        add("PUT", EVENT + "/{id}", "ticket:event:update");
        add("DELETE", EVENT + "/{id}", "ticket:event:delete", "ticket:tier:delete");
        for (String action : new String[]{"submit", "withdraw", "publish", "unpublish", "end"})
            add("POST", EVENT + "/{id}/" + action, "ticket:event:" + action);
        add("GET", TIER, "ticket:tier:list");
        add("GET", TIER + "/{id}", "ticket:tier:detail");
        add("POST", TIER, "ticket:tier:create");
        add("PUT", TIER + "/{id}", "ticket:tier:update");
        add("DELETE", TIER + "/{id}", "ticket:tier:delete");
        // 审核与主办方管理共用活动资源，但使用独立的权限编码。
        add("GET", REVIEW, "ticket:review:list");
        add("GET", REVIEW + "/{id}", "ticket:review:detail");
        for (String action : new String[]{"approve", "reject"})
            add("POST", REVIEW + "/{id}/" + action, "ticket:review:" + action);
        // 账号资料、密码和角色分别授权，允许把日常管理操作分配给不同人员。
        add("GET", USER, "system:user:list");
        add("GET", USER + "/{id}", "system:user:detail");
        add("POST", USER, "system:user:create");
        add("PUT", USER + "/{id}", "system:user:update");
        add("PUT", USER + "/{id}/enabled", "system:user:enable");
        add("PUT", USER + "/{id}/roles", "system:user:assign-role");
        add("PUT", USER + "/{id}/reset-password", "system:user:reset-password");
        add("GET", ROLE, "system:role:list");
        add("POST", ROLE, "system:role:create");
        add("PUT", ROLE + "/{id}", "system:role:update");
        add("DELETE", ROLE + "/{id}", "system:role:delete");
        for (String method : new String[]{"GET","PUT"})
            add(method, ROLE + "/{id}/permissions", "system:role:assign-permission");
        add("GET", "/api/user/admin/permissions", "system:permission:list");
    }

    private PermissionRoutes() {}

    private static void add(String method, String path, String... codes) {
        RULES.put(method + " " + path, codes);
    }

    /** 将具体资源 ID 替换为路由模板中的占位符，再按请求方法和路径查找全部必需权限。 */
    public static String[] resolve(String method, String path) {
        if (!path.matches("/[a-zA-Z0-9/_-]+")) throw new SecurityException();
        // reviews 是审核路径的固定段，不能将它当作活动 ID。嵌套票档还需替换第二个 ID。
        String normalized = path.replaceFirst("^(/api/events/reviews|/api/events(?!/reviews(?:/|$))|/api/user/admin/(?:users|roles))/[a-zA-Z0-9_-]+(?=/|$)", "$1/{id}")
                .replaceFirst("^(/api/events/[{]id[}]/tiers)/[a-zA-Z0-9_-]+$", "$1/{id}");
        // 保留固定路径，尤其避免把主办方统计当作订单详情。
        if (path.startsWith("/api/orders/") && !RULES.containsKey(method + " " + path)) {
            normalized = path.replaceFirst("^/api/orders/grab/[a-zA-Z0-9_-]+/[a-zA-Z0-9_-]+$", "/api/orders/grab/{event}/{request}")
                    .replaceFirst("^/api/orders/organizer/[a-zA-Z0-9_-]+$", "/api/orders/organizer/{id}")
                    .replaceFirst("^/api/orders/(?!organizer(?:/|$)|grab(?:/|$))[a-zA-Z0-9_-]+(?=/|$)", "/api/orders/{id}");
        }
        normalized = normalized.replaceFirst("^(/api/payment/(?:records|status|query))/[a-zA-Z0-9_-]+$", "$1/{id}");
        String[] codes = RULES.get(method + " " + normalized);
        if (codes == null) throw new SecurityException();
        return codes;
    }
}
