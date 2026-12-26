package cn.training.ticketing.common.message;

/** 发布、下架或结束活动时通知库存预热，监听器仅在活动事务成功提交后执行。 */
public record StockChanged(String eventId) {}
