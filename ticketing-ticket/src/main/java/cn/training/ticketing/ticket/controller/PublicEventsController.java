package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.vo.PublishedEventVO;
import cn.training.ticketing.ticket.service.EventsService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 买家公开查询与原有管理接口分开，避免同时暴露增删改操作。 */
@RestController
public class PublicEventsController {
    @Resource
    private EventsService eventsService;

    /** 访客无需登录，不能通过传入状态参数查询草稿。 */
    @GetMapping("/api/events/published")
    public Result<List<PublishedEventVO>> listPublished() {
        return Result.success(eventsService.listPublished());
    }
}
