package cn.training.ticketing.common.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 票种与库存表：一场活动可有多个票种，各自维护价格与库存(Tiers)实体类
 *
 * @author makejava
 * @since 2026-12-23 16:03:59
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Tiers implements Serializable {
    private static final long serialVersionUID = 654360941300369430L;
    /**
     * 票种唯一ID，业务端生成
     */
    private String id;
    /**
     * 所属活动ID，关联events.id
     */
    private String eventId;
    /**
     * 活动内的票种名称，例如普通票、优先票
     */
    private String name;
    /**
     * 单张票价，单位为人民币分，9900表示99元
     */
    private Long unitPriceCents;
    /**
     * 该票种总容量，发布后保持不变
     */
    private Integer total;
    /**
     * 当前可出售库存，下单预占时减少，关单或退款确认时回补
     */
    private Integer available;
    /**
     * 待支付订单预占库存，下单增加，付款确认或关单时减少
     */
    private Integer held;
    /**
     * 已售且未退款的票数，付款确认时增加，退款确认时减少
     */
    private Integer sold;

}

