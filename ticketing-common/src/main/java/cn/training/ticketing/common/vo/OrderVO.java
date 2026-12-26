package cn.training.ticketing.common.vo;

import java.time.LocalDateTime;
import java.util.List;

/** 金额一律按分计，明细保留下单时名称与价格。 */
public final class OrderVO {
    private OrderVO() {}
    /** 下单时保存的票档快照，小计等于单价乘以购买张数。 */
    public record Item(String tierId, String tierName, long unitPriceCents, int quantity, long amountCents) {}
    /** 预览和建单共用的计价结果，汇总所有票档。 */
    public record Quote(String eventName, int totalQuantity, long totalAmountCents, List<Item> items) {}
    /** 抢票进度分为 QUEUED、SUCCESS 和 FAILED，成功时返回订单 ID，失败时带原因。 */
    public record ResultState(String status, String orderId, String message) {}
    /** 订单列表和状态查询共用的摘要，区分内部主键 id 和页面展示的 orderNo。 */
    public record Summary(String id, String orderNo, String eventId, String eventName, int totalQuantity,
                          long totalAmountCents, String status, LocalDateTime expireAt, LocalDateTime createdAt,
                          String closeReason) {}
    /** 一次状态变更，包含触发操作、目标状态和变更时间。 */
    public record Log(String action, String toStatus, LocalDateTime createdAt) {}
    /** 详情附带服务器时间，供前端修正设备时钟偏差。 */
    public record Detail(Summary order, List<Item> items, List<Log> logs, LocalDateTime serverTime, LocalDateTime paidAt) {}
    /** 订单总数和待支付数按单统计，已售张数及收入只计算已支付订单。 */
    public record Stats(long orders, long pending, long sold, long revenueCents) {}
    /** 购票页展示的票档可售数量，包含排队预占的影响。 */
    public record Stock(String tierId, int available) {}
    /** 预热时恢复每位用户在当前活动已占用的限购额度。 */
    public record Quota(String userId, int occupiedQuantity) {}
    /** 待处理的本地任务，id 标识任务，businessId 指向关联的抢票流水。 */
    public record Notice(long id, String businessId, String eventType) {}
}
