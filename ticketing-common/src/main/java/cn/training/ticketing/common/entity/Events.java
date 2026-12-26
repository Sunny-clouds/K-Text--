package cn.training.ticketing.common.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 活动表：保存游乐场活动、售检票时间、审核发布和检票开关(Events)实体类
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Events implements Serializable {
    private static final long serialVersionUID = -47199101110884311L;
    /**
     * 活动唯一ID，业务端生成
     */
    private String id;
    /**
     * 所属主办方用户ID，关联用户库users.id
     */
    private String organizerId;
    /** 一笔订单内所有票档的合计张数上限。 */
    private Integer maxPerOrder;
    /** 同一账号在本活动的累计购票上限，取消或关单后对应额度可再次使用。 */
    private Integer maxPerUser;
    /** 发布、结束及重新预热时递增，过期的队列消息不能占用新一轮库存。 */
    private long stockVersion;
    /**
     * 审核员用户ID，关联用户库users.id，未审核时为空
     */
    private String reviewerId;
    /**
     * 活动名称，例如春日游园
     */
    private String name;
    /**
     * 活动状态：DRAFT草稿、REVIEW待审核、PUBLISHED已发布、ENDED已结束
     */
    private String status;
    /**
     * 开始售票时间，达到该时间才可购票
     */
    private LocalDateTime saleStart;
    /**
     * 结束售票时间，达到该时间停止新购票
     */
    private LocalDateTime saleEnd;
    /**
     * 开始检票时间
     */
    private LocalDateTime checkinStart;
    /**
     * 结束检票时间，达到该时间不再入场
     */
    private LocalDateTime checkinEnd;
    /**
     * 检票开关：1已开放检票，0关闭检票
     */
    private Integer gateOpen;
    /** 主办方手动结束的实际时间，保留原定时间用于历史查询。 */
    private LocalDateTime endedAt;
    /**
     * 活动记录创建时间
     */
    private LocalDateTime createdAt;
    /**
     * 活动记录最近更新时间，修改时自动更新
     */
    private LocalDateTime updatedAt;

}
