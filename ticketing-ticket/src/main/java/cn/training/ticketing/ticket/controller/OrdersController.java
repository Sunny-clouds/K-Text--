package cn.training.ticketing.ticket.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.vo.OrderVO.*;
import cn.training.ticketing.ticket.service.GrabService;
import cn.training.ticketing.ticket.service.OrderQueryService;
import cn.training.ticketing.ticket.service.OrderTransactions;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 预览不占库存，抢票只返回排队结果，成功后再查询订单。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/orders")
public class OrdersController {
    private final GrabService grab;
    private final OrderQueryService query;
    private final OrderTransactions tx;
    private final CurrentUser current;

    /** 预览本次选票的金额与明细，不占用库存。 */
    @PostMapping("/preview")
    @SaCheckPermission("ticket:order:preview")
    public Result<Quote> preview(@Valid @RequestBody GrabDTO dto) {
        return Result.success(grab.preview(dto));
    }

    /** 提交抢票请求，返回排队状态或同一请求的处理结果。 */
    @PostMapping("/grab")
    @SaCheckPermission("ticket:order:create")
    public Result<ResultState> submit(@Valid @RequestBody GrabDTO dto) {
        return Result.success(grab.submit(dto));
    }

    /** 按活动及原始请求号轮询，成功后用订单 ID 查询详情。 */
    @GetMapping("/grab/{event}/{request}")
    @SaCheckPermission("ticket:order:result")
    public Result<ResultState> result(@PathVariable String event,@PathVariable String request) {
        return Result.success(grab.result(event,request));
    }

    /** 按状态、订单号等条件分页查询当前用户的订单。 */
    @GetMapping
    @SaCheckPermission("ticket:order:list")
    public Result<List<Summary>> list(@RequestParam(defaultValue="") String status,
                                      @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size) {
        return Result.success(query.list(false,null,status,null,page,size));
    }

    /** 查看本人订单和成交时保存的票档明细。 */
    @GetMapping("/{id}")
    @SaCheckPermission("ticket:order:detail")
    public Result<Detail> detail(@PathVariable String id) { return Result.success(query.detail(id,false)); }

    /** 单独校验日志权限后读取本人订单的状态变化。 */
    @GetMapping("/{id}/logs")
    @SaCheckPermission("ticket:order:logs")
    public Result<List<Log>> logs(@PathVariable String id) { return Result.success(query.logs(id)); }

    /** 返回本人订单摘要，供前端核对倒计时结束后的实际状态。 */
    @GetMapping("/{id}/status")
    @SaCheckPermission("ticket:order:status")
    public Result<Summary> status(@PathVariable String id) { return Result.success(query.owned(id,false)); }

    /** 使用当前登录用户作为操作人，仅允许取消本人待支付订单。 */
    @PostMapping("/{id}/cancel")
    @SaCheckPermission("ticket:order:cancel")
    public Result<Void> cancel(@PathVariable String id) {
        tx.close(id,current.id());
        return Result.success();
    }
}
