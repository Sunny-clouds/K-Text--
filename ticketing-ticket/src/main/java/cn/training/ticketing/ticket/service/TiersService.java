package cn.training.ticketing.ticket.service;


import cn.training.ticketing.common.entity.Tiers;

/**
 * 票种与库存表：一场活动可有多个票种，各自维护价格与库存(Tiers)表服务接口
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
public interface TiersService {

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    Tiers queryById(String id);

    /**
     * 新增数据
     *
     * @param tiers 实例对象
     * @return 实例对象
     */
    Tiers insert(Tiers tiers);

    /**
     * 修改数据
     *
     * @param tiers 实例对象
     * @return 实例对象
     */
    Tiers update(Tiers tiers);

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    boolean deleteById(String id);

}
