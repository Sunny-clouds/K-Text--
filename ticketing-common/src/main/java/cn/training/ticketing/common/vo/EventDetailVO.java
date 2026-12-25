package cn.training.ticketing.common.vo;

import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.entity.Tiers;
import java.util.List;

/** 主办方和审核员查看的活动详情，包含归属、审核信息和完整库存。 */
public record EventDetailVO(Events event, List<Tiers> tiers) {}
