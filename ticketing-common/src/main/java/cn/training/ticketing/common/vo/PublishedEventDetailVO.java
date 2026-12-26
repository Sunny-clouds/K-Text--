package cn.training.ticketing.common.vo;

import java.time.LocalDateTime;
import java.util.List;

/** 公开活动详情只提供售检票时段和可公开的票档信息。 */
public record PublishedEventDetailVO(String id, String name, String status, LocalDateTime endedAt,
                                     LocalDateTime saleStart, LocalDateTime saleEnd,
                                     LocalDateTime checkinStart, LocalDateTime checkinEnd,
                                     Integer maxPerOrder, Integer maxPerUser, List<PublishedTierVO> tiers) {}
