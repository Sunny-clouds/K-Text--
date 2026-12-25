package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.dto.EventsDto;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.vo.EventDetailVO;
import cn.training.ticketing.ticket.service.EventsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.training.ticketing.common.enums.EventAction.*;

/** 主办方活动管理。主键取自路径，主办方身份取自当前请求。 */
@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventsController {
    private final EventsService service;

    /** 活动列表只返回当前主办方的数据，页码从 1 开始。 */
    @GetMapping
    public Result<List<Events>> mine(@RequestParam(defaultValue="1") int page,
                                     @RequestParam(defaultValue="20") int size) {
        return Result.success(service.mine(page, size));
    }

    @GetMapping("/{id}")
    public Result<EventDetailVO> get(@PathVariable String id) {
        return Result.success(service.detail(id));
    }

    /** 活动草稿与全部票档一起提交，客户端不能指定审核结果。 */
    @PostMapping
    public Result<Events> create(@RequestBody EventsDto dto) {
        return Result.success(service.create(dto));
    }

    @PutMapping("/{id}")
    public Result<Events> update(@PathVariable String id, @RequestBody EventsDto dto) {
        return Result.success(service.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable String id) {
        service.delete(id);
        return Result.success();
    }

    @PostMapping("/{id}/submit")
    public Result<Events> submit(@PathVariable String id) {
        return Result.success(service.transition(id, SUBMIT));
    }

    /** 撤回后需要重新提交审核，之前的审核结果随之清除。 */
    @PostMapping("/{id}/withdraw")
    public Result<Events> withdraw(@PathVariable String id) {
        return Result.success(service.transition(id, WITHDRAW));
    }

    @PostMapping("/{id}/publish")
    public Result<Events> publish(@PathVariable String id) {
        return Result.success(service.transition(id, PUBLISH));
    }

    /** 下架时同步关闭检票并恢复草稿。 */
    @PostMapping("/{id}/unpublish")
    public Result<Events> unpublish(@PathVariable String id) {
        return Result.success(service.transition(id, UNPUBLISH));
    }

    /** 主办方结束已发布的活动。历史记录保留且不可恢复为草稿。 */
    @PostMapping("/{id}/end")
    public Result<Events> end(@PathVariable String id) {
        return Result.success(service.transition(id, END));
    }
}
