package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.dto.EventsDto;
import cn.training.ticketing.common.vo.PublishedEventVO;
import java.util.List;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.service.EventsService;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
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

    /** 先直接查询 MySQL，方便观察每次请求执行的 SQL。 */
    @Override
    public List<PublishedEventVO> listPublished() {
        return eventsMapper.listPublished();
    }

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
     * @param eventsDto 实例对象
     * @return 实例对象
     */
    @Override
    public int insert(EventsDto eventsDto) {
        Events events = new Events();
        BeanUtils.copyProperties(eventsDto, events);
        return eventsMapper.insert(events);
    }

    /**
     * 修改数据
     *
     * @param eventsDto 实例对象
     * @return 实例对象
     */
    @Override
    public int update(EventsDto eventsDto) {
        Events events = new Events();
        BeanUtils.copyProperties(eventsDto, events);
        return eventsMapper.update(events);
    }

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    @Override
    public int deleteById(String id) {
        return eventsMapper.deleteById(id);
    }
}
