package cn.training.ticketing.ticket.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.training.ticketing.common.vo.OrderVO.Stock;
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

    @SaIgnore
    @GetMapping
    public Result<List<PublishedEventVO>> list() {
        return Result.success(catalog.list());
    }

    @SaIgnore
    @GetMapping("/{id}")
    public Result<PublishedEventDetailVO> detail(@PathVariable String id) {
        return Result.success(catalog.detail(id));
    }

    /** 单独查询实时余票，不公开预占或销售流水。 */
    @SaIgnore
    @GetMapping("/{id}/stocks")
    public Result<List<Stock>> stocks(@PathVariable String id) {
        return Result.success(catalog.detail(id).tiers().stream()
                .map(t -> new Stock(t.id(),t.available())).toList());
    }

    /** 从公开详情中取票档，复用可见性检查。 */
    @SaIgnore
    @GetMapping("/{id}/tiers")
    public Result<List<PublishedTierVO>> tiers(@PathVariable String id) {
        return Result.success(catalog.detail(id).tiers());
    }
}
