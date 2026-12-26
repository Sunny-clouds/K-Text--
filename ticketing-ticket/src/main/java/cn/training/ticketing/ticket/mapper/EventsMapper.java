package cn.training.ticketing.ticket.mapper;

import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.vo.PublishedEventVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
/** 活动表访问接口。公开列表与后台管理查询使用不同 SQL。 */
public interface EventsMapper {
    List<PublishedEventVO> listPublished();
    List<Events> page(String owner, int offset, int size);
    Events queryById(String id);
    /** 在当前事务结束前持有活动行锁，票档修改也遵循这一锁顺序。 */
    Events lock(String id);
    Events shared(String id);
    int activeOrders(String id);
    List<Events> stockEvents();
    void bump(String id);
    int insert(Events event);
    int update(Events event);
    int deleteById(String id);
}
