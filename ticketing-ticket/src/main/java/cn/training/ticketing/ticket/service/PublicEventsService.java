package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.vo.PublishedEventDetailVO;
import cn.training.ticketing.common.vo.PublishedEventVO;

import java.util.List;

/** 公开查询只允许读取已发布和已结束的活动。 */
public interface PublicEventsService {
    /** 按开票时间排序，返回各活动最低票价。 */
    List<PublishedEventVO> list();

    /** 详情和票档共用同一份公开数据。 */
    PublishedEventDetailVO detail(String id);
}
