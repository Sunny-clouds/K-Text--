package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.dto.EventsDto;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.vo.EventDetailVO;
import cn.training.ticketing.common.enums.EventAction;

import java.util.List;

/** 主办方管理活动，审核员处理待审活动。 */
public interface EventsService {
    /** 只查询当前主办方名下的活动。 */
    List<Events> mine(int page, int size);

    /** 只查询尚未作出审核决定的活动。 */
    List<Events> reviewQueue(int page, int size);

    EventDetailVO detail(String id);

    EventDetailVO reviewDetail(String id);

    /** 一个事务内保存活动草稿和全部初始票档。 */
    Events create(EventsDto dto);

    Events update(String id, EventsDto dto);

    /** 在同一事务中删除草稿及其未使用的票档。 */
    void delete(String id);

    /** 在行锁保护下校验操作权限和状态，再保存审核或发布结果。 */
    Events transition(String id, EventAction action);

    /** 票档操作复用活动归属检查。写入时须在事务中加锁。 */
    Events owned(String id, boolean lock);
}
