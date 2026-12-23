package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.ticket.service.EventsService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

/**
 * 活动表：保存游乐场活动、售检票时间、审核发布和检票开关(Events)表控制层
 *
 * @author makejava
 * @since 2026-12-23 16:04:00
 */
@RestController
@RequestMapping("events")
public class EventsController {
    /**
     * 服务对象
     */
    @Resource
    private EventsService eventsService;

    /**
     * 通过主键查询单条数据
     *
     * @param id 主键
     * @return 单条数据
     */
    @GetMapping("{id}")
    public Result<Events> queryById(@PathVariable("id") String id) {
        return Result.success(this.eventsService.queryById(id));
    }

    /**
     * 新增数据
     *
     * @param events 实体
     * @return 新增结果
     */
    @PostMapping
    public Result<Events> add(Events events) {
        return Result.success(this.eventsService.insert(events));
    }

    /**
     * 编辑数据
     *
     * @param events 实体
     * @return 编辑结果
     */
    @PutMapping
    public Result<Events> edit(Events events) {
        return Result.success(this.eventsService.update(events));
    }

    /**
     * 删除数据
     *
     * @param id 主键
     * @return 删除是否成功
     */
    @DeleteMapping
    public Result deleteById(String id) {
        return Result.success(this.eventsService.deleteById(id));
    }

}
