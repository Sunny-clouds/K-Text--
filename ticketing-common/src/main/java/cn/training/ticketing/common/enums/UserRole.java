package cn.training.ticketing.common.enums;

/** 系统内置角色。自定义角色直接使用数据库编码。 */
public enum UserRole {
    BUYER("买家"),
    ORGANIZER("主办方"),
    REVIEWER("审核员"),
    GATE("检票员"),
    ADMIN("系统管理员");

    private final String description;

    UserRole(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /** 仅接受完全匹配的编码，缺失或未知时返回 null。 */
    public static UserRole fromCode(String code) {
        for (UserRole role : values()) {
            if (role.name().equals(code)) {
                return role;
            }
        }
        return null;
    }
}
