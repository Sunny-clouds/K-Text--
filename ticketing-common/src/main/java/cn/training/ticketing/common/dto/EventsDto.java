package cn.training.ticketing.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class EventsDto {


    /**
     * 所属主办方用户ID，关联用户库users.id
     */
    private String organizerId;
    /**
     * 审核员用户ID，关联用户库users.id，未审核时为空
     */
    private String reviewerId;
    /**
     * 活动名称，例如春日游园
     */
    private String name;
    /**
     * 活动状态：DRAFT草稿、REVIEW待审核、PUBLISHED已发布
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
    /**
     * 活动记录创建时间
     */
    private LocalDateTime createdAt;
    /**
     * 活动记录最近更新时间，修改时自动更新
     */
    private LocalDateTime updatedAt;


}
