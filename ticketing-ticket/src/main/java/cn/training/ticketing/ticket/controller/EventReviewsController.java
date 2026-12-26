package cn.training.ticketing.ticket.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.vo.EventDetailVO;
import cn.training.ticketing.ticket.service.EventsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static cn.training.ticketing.common.enums.EventAction.*;

/** 审核员只处理待审队列，审核通过后由主办方决定何时发布。 */
@RestController
@RequestMapping("/api/events/reviews")
@RequiredArgsConstructor
public class EventReviewsController {
    private final EventsService service;

    /** 查询仍未作出审核决定的活动。 */
    @SaCheckPermission("ticket:review:list")
    @GetMapping
    public Result<List<Events>> queue(@RequestParam(defaultValue="1") int page,
                                      @RequestParam(defaultValue="20") int size) {
        return Result.success(service.reviewQueue(page, size));
    }

    @SaCheckPermission("ticket:review:detail")
    @GetMapping("/{id}")
    public Result<EventDetailVO> review(@PathVariable String id) {
        return Result.success(service.reviewDetail(id));
    }

    /** 记录审核员，活动仍需主办方发布。 */
    @SaCheckPermission("ticket:review:approve")
    @PostMapping("/{id}/approve")
    public Result<Events> approve(@PathVariable String id) {
        return Result.success(service.transition(id, APPROVE));
    }

    /** 保留审核员记录并退回草稿，允许主办方修改后重新提交。 */
    @SaCheckPermission("ticket:review:reject")
    @PostMapping("/{id}/reject")
    public Result<Events> reject(@PathVariable String id) {
        return Result.success(service.transition(id, REJECT));
    }
}
