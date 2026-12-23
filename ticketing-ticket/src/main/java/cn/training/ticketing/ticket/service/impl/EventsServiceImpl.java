package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.service.EventsService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 活动表：保存游乐场活动、售检票时间、审核发布和检票开关(Events)表服务实现类
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
@Service("eventsService")
public class EventsServiceImpl implements EventsService {
    @Resource
    private EventsMapper eventsMapper;

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    @Override
    public Events queryById(String id) {
        return this.eventsMapper.queryById(id);
    }

    /**
     * 新增数据
     *
     * @param events 实例对象
     * @return 实例对象
     */
    @Override
    public Events insert(Events events) {
        this.eventsMapper.insert(events);
        return events;
    }

    /**
     * 修改数据
     *
     * @param events 实例对象
     * @return 实例对象
     */
    @Override
    public Events update(Events events) {
        this.eventsMapper.update(events);
        return this.queryById(events.getId());
    }

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    @Override
    public boolean deleteById(String id) {
        return this.eventsMapper.deleteById(id) > 0;
    }
}
