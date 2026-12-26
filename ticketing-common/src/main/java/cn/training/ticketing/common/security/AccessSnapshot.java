package cn.training.ticketing.common.security;

import java.util.List;

/** 仅供服务间查询，登录版本不暴露给浏览器。 */
public record AccessSnapshot(String id, long sessionVersion, List<String> roles, List<String> permissions) {}
