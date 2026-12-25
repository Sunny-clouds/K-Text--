package cn.training.ticketing.common.vo;

import lombok.Data;
import java.time.LocalDateTime;

/** 买家活动列表只需要展示信息，不返回主办方和审核员信息。 */
@Data
public class PublishedEventVO {
    private String id;
    private String name;
    private String status;
    private LocalDateTime endedAt;
    /** 开售时间，不代表活动开始时间。 */
    private LocalDateTime saleStart;
    /** 最低票档价格，单位为分。没有票档时为空。 */
    private Long minPriceCents;
}
