package cn.training.ticketing.ticket.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.dto.TiersDto;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.ticket.service.TiersService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 票档始终挂在活动下，路径中的 eventId 用于校验归属。 */
@RestController
@RequestMapping("/api/events/{eventId}/tiers")
@RequiredArgsConstructor
public class TiersController {
    private final TiersService service;

    @SaCheckPermission("ticket:tier:list")
    @GetMapping
    public Result<List<Tiers>> list(@PathVariable String eventId) {
        return Result.success(service.list(eventId));
    }

    @SaCheckPermission("ticket:tier:detail")
    @GetMapping("/{id}")
    public Result<Tiers> get(@PathVariable String eventId, @PathVariable String id) {
        return Result.success(service.get(eventId, id));
    }

    /** 初始可售库存由总量推导。 */
    @SaCheckPermission("ticket:tier:create")
    @PostMapping
    public Result<Tiers> create(@PathVariable String eventId, @RequestBody TiersDto dto) {
        return Result.success(service.create(eventId, dto));
    }

    /** 只允许修改本活动下尚未使用的票档。 */
    @SaCheckPermission("ticket:tier:update")
    @PutMapping("/{id}")
    public Result<Tiers> update(@PathVariable String eventId, @PathVariable String id, @RequestBody TiersDto dto) {
        return Result.success(service.update(eventId, id, dto));
    }

    @SaCheckPermission("ticket:tier:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable String eventId, @PathVariable String id) {
        service.delete(eventId, id);
        return Result.success();
    }
}
