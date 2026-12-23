package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.ticket.service.TiersService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 票种与库存表：一场活动可有多个票种，各自维护价格与库存(Tiers)表控制层
 *
 * @author makejava
 * @since 2026-12-23 16:03:59
 */
@RestController
@RequestMapping("tiers")
public class TiersController {
    /**
     * 服务对象
     */
    @Resource
    private TiersService tiersService;

    /**
     * 通过主键查询单条数据
     *
     * @param id 主键
     * @return 单条数据
     */
    @GetMapping("{id}")
    public Result<Tiers> queryById(@PathVariable("id") String id) {
        return Result.success(this.tiersService.queryById(id));
    }

    /**
     * 新增数据
     *
     * @param tiers 实体
     * @return 新增结果
     */
    @PostMapping
    public Result<Tiers> add(Tiers tiers) {
        return Result.success(this.tiersService.insert(tiers));
    }

    /**
     * 编辑数据
     *
     * @param tiers 实体
     * @return 编辑结果
     */
    @PutMapping
    public Result<Tiers> edit(Tiers tiers) {
        return Result.success(this.tiersService.update(tiers));
    }

    /**
     * 删除数据
     *
     * @param id 主键
     * @return 删除是否成功
     */
    @DeleteMapping
    public Result deleteById(String id) {
        return Result.success(this.tiersService.deleteById(id));
    }

}
