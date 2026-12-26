package cn.training.ticketing.common.entity;

/** 终态由 MySQL 唯一键仲裁，失败记录也会阻止迟到的重复消费。 */
public record GrabRequest(String id, String userId, String eventId, String requestId, String requestHash,
                          long stockVersion, String status, String failReason) {}
