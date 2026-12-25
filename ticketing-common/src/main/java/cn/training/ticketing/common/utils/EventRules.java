package cn.training.ticketing.common.utils;

import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.common.exception.BusinessException;

import java.time.LocalDateTime;

import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 活动和票档共用的约束。输入错误与当前状态不允许操作分别处理。 */
public final class EventRules {
    private EventRules() {}

    public static void valid(boolean ok, String message) {
        if (!ok) throw new BusinessException(BAD_REQUEST, message);
    }

    public static void allowed(boolean ok, String message) {
        if (!ok) throw new BusinessException(CONFLICT, message);
    }

    public static void draft(Events event) {
        allowed("DRAFT".equals(event.getStatus()), "仅草稿可编辑或删除");
    }

    public static void unused(Tiers tier) {
        allowed(tier.getHeld() == 0 && tier.getSold() == 0, "票档存在锁定或已售库存");
    }

    public static void checkName(String value, int limit) {
        valid(value != null && !value.isBlank() && value.length() <= limit,
                "名称不能为空且长度不能超过" + limit);
    }

    /** 审核通过的活动仍处于 REVIEW，不能重复作出审核决定。 */
    public static void pending(Events event) {
        allowed("REVIEW".equals(event.getStatus()) && event.getReviewerId() == null, "活动不在待审核队列");
    }

    private static void checkTime(LocalDateTime value) {
        valid(value != null && value.getYear() >= 1000 && value.getYear() <= 9999, "请填写有效的售票和检票时间");
    }

    public static void checkSchedule(Events event) {
        checkTime(event.getSaleStart());
        checkTime(event.getSaleEnd());
        checkTime(event.getCheckinStart());
        checkTime(event.getCheckinEnd());
        valid(event.getSaleStart().isBefore(event.getSaleEnd()), "售票开始时间必须早于结束时间");
        valid(event.getCheckinStart().isBefore(event.getCheckinEnd()), "检票开始时间必须早于结束时间");
        valid(!event.getSaleEnd().isAfter(event.getCheckinEnd()), "停售时间不能晚于检票结束时间");
    }

    public static void checkPriceAndStock(TiersDto dto) {
        valid(dto.unitPriceCents() != null && dto.unitPriceCents() > 0, "票价必须为正整数，单位为分");
        valid(dto.total() != null && dto.total() > 0, "库存必须为正整数");
    }
}
