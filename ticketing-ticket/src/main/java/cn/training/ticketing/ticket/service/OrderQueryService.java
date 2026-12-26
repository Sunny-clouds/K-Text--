package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.entity.Tiers;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.security.CurrentUser;
import cn.training.ticketing.common.vo.OrderVO.*;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.OrderMapper;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;

/** 将买家身份或主办方身份绑定到查询条件，避免通过订单编号访问他人数据。 */
@Service
@RequiredArgsConstructor
public class OrderQueryService {
    private final CurrentUser current;
    private final OrderMapper db;
    private final EventsMapper events;
    private final TiersMapper tiers;

    /** 按调用入口限定买家或主办方，分页查询前先限制页码和每页大小。 */
    public List<Summary> list(boolean organizer, String event, String status, String number, int page, int size) {
        if (page<1 || page>1000000 || size<1 || size>100) throw new BusinessException(BAD_REQUEST,"分页参数超出范围");
        String user = current.id();
        return db.list(organizer?null:user,organizer?user:null,event,status,number,(page-1)*size,size);
    }

    /** 买家比对下单人，主办方比对活动所有者。越权时也返回不存在，避免暴露他人订单。 */
    public Summary owned(String id, boolean organizer) {
        var order = db.order(id);
        if (order==null) throw new BusinessException(NOT_FOUND,"订单不存在");
        String owner = organizer ? events.queryById(order.eventId()).getOrganizerId() : db.byId(id).userId();
        if (!current.id().equals(owner)) throw new BusinessException(NOT_FOUND,"订单不存在");
        return order;
    }

    /** 在只读事务中组装详情。买家日志需单独授权，服务端时间用于校准倒计时。 */
    @Transactional(readOnly = true)
    public Detail detail(String id, boolean organizer) {
        return new Detail(owned(id,organizer), db.items(id), organizer?db.logs(id):List.of(), LocalDateTime.now(), db.payment(id).paidAt());
    }

    /** 先核对购买人再返回日志，避免凭订单 ID 读取他人记录。 */
    public List<Log> logs(String id) {
        owned(id,false);
        return db.logs(id);
    }

    /** 即使不指定活动，也只统计当前主办方名下的订单。 */
    public Stats stats(String event) { return db.stats(current.id(),event); }

    /** 返回活动各票档的数据库库存，包括可售、预占和已售数量。 */
    public List<Tiers> inventory(String event) {
        var e = events.queryById(event);
        if (e==null || !current.id().equals(e.getOrganizerId())) throw new BusinessException(NOT_FOUND,"活动不存在");
        return tiers.list(event);
    }
}
