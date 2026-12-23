package cn.training.ticketing.ticket.service;


import cn.training.ticketing.common.entity.Events;

/**
 * 活动表：保存游乐场活动、售检票时间、审核发布和检票开关(Events)表服务接口
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
public interface EventsService {

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    Events queryById(String id);

    /**
     * 新增数据
     *
     * @param events 实例对象
     * @return 实例对象
     */
    Events insert(Events events);

    /**
     * 修改数据
     *
     * @param events 实例对象
     * @return 实例对象
     */
    Events update(Events events);

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    boolean deleteById(String id);

}
