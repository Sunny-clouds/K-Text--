package cn.training.ticketing.common.vo;

/** 访客可见的票价（分）与余票数，不暴露锁定和已售库存。 */
public record PublishedTierVO(String id, String name, Long unitPriceCents, Integer available) {}
