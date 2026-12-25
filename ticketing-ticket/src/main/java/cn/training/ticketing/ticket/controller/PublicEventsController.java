package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.vo.PublishedEventDetailVO;
import cn.training.ticketing.common.vo.PublishedEventVO;
import cn.training.ticketing.common.vo.PublishedTierVO;
import cn.training.ticketing.ticket.service.PublicEventsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 匿名可访问，详情和票档共享已发布状态校验。 */
@RestController
@RequestMapping("/api/events/published")
@RequiredArgsConstructor
public class PublicEventsController {
    private final PublicEventsService catalog;

    @GetMapping
    public Result<List<PublishedEventVO>> list() {
        return Result.success(catalog.list());
    }

    @GetMapping("/{id}")
    public Result<PublishedEventDetailVO> detail(@PathVariable String id) {
        return Result.success(catalog.detail(id));
    }

    /** 从公开详情中取票档，复用可见性检查和目录缓存。 */
    @GetMapping("/{id}/tiers")
    public Result<List<PublishedTierVO>> tiers(@PathVariable String id) {
        return Result.success(catalog.detail(id).tiers());
    }
}
