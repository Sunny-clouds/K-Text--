package cn.training.ticketing.ticket.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.common.vo.OrderVO.*;
import cn.training.ticketing.ticket.service.OrderQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 主办方订单和销售统计仅覆盖本人活动。 */
@RestController
@RequiredArgsConstructor
public class OrganizerOrdersController {
    private final OrderQueryService query;

    /** 按活动筛选本主办方管理的订单，未选活动时查询名下全部活动。 */
    @GetMapping("/api/orders/organizer")
    @SaCheckPermission("ticket:order:manage-list")
    public Result<List<Summary>> list(@RequestParam(defaultValue="") String eventId,
            @RequestParam(defaultValue="") String status,@RequestParam(defaultValue="") String number,
            @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        return Result.success(query.list(true,eventId,status,number,page,size));
    }

    /** 汇总订单量、待支付数、已售票数和收入。 */
    @GetMapping("/api/orders/organizer/statistics")
    @SaCheckPermission("ticket:order:statistics")
    public Result<Stats> stats(@RequestParam(defaultValue="") String eventId) {
        return Result.success(query.stats(eventId));
    }

    /** 以主办方身份核验活动归属后查询订单与状态日志。 */
    @GetMapping("/api/orders/organizer/{id}")
    @SaCheckPermission("ticket:order:manage-detail")
    public Result<Detail> detail(@PathVariable String id) { return Result.success(query.detail(id,true)); }

    /** 查询指定活动的票档库存，包含可售、预占、已售三部分。 */
    @GetMapping("/api/events/{id}/inventory")
    @SaCheckPermission("ticket:inventory:detail")
    public Result<List<Tiers>> inventory(@PathVariable String id) { return Result.success(query.inventory(id)); }
}
