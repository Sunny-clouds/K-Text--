package cn.training.ticketing.ticket.service.impl;

import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import cn.training.ticketing.ticket.service.TiersService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;

/**
 * 票种与库存表：一场活动可有多个票种，各自维护价格与库存(Tiers)表服务实现类
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
@Service("tiersService")
public class TiersServiceImpl implements TiersService {
    @Resource
    private TiersMapper tiersMapper;

    /**
     * 通过ID查询单条数据
     *
     * @param id 主键
     * @return 实例对象
     */
    @Override
    public Tiers queryById(String id) {
        return this.tiersMapper.queryById(id);
    }

    /**
     * 新增数据
     *
     * @param tiers 实例对象
     * @return 实例对象
     */
    @Override
    public Tiers insert(Tiers tiers) {
        this.tiersMapper.insert(tiers);
        return tiers;
    }

    /**
     * 修改数据
     *
     * @param tiers 实例对象
     * @return 实例对象
     */
    @Override
    public Tiers update(Tiers tiers) {
        this.tiersMapper.update(tiers);
        return this.queryById(tiers.getId());
    }

    /**
     * 通过主键删除数据
     *
     * @param id 主键
     * @return 是否成功
     */
    @Override
    public boolean deleteById(String id) {
        return this.tiersMapper.deleteById(id) > 0;
    }
}
