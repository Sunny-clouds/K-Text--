package cn.training.ticketing.ticket.service;

import cn.training.ticketing.common.cache.GrabCache;
import cn.training.ticketing.common.dto.GrabDTO;
import cn.training.ticketing.common.entity.Events;
import cn.training.ticketing.common.entity.GrabRequest;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.message.GrabMessage;
import cn.training.ticketing.common.vo.OrderVO.*;
import cn.training.ticketing.ticket.mapper.EventsMapper;
import cn.training.ticketing.ticket.mapper.OrderMapper;
import cn.training.ticketing.ticket.mapper.TiersMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import cn.training.ticketing.common.message.PaymentEvent;
import org.springframework.transaction.annotation.Isolation;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;
import static cn.training.ticketing.common.utils.EventRules.allowed;

/** 每个公开写方法由其他 Bean 调用，确保消费失败回滚后才能单独提交失败记录。 */
@Service
@RequiredArgsConstructor
public class OrderTransactions {
    private final OrderMapper db;
    private final EventsMapper events;
    private final TiersMapper tiers;
    private final GrabCache cache;

    @Value("${ticketing.order-timeout-minutes}")
    private int timeout;

    /** 与购票和关单的共享锁互斥，防止从半完成的数据库事务重建库存。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void warm(String eventId) {
        var event = events.lock(eventId);
        if (event == null || cache.version(eventId) == event.getStockVersion()) return;
        // Redis 缺失后再次预热必须递增版本。旧消息不能再使用新库存。
        events.bump(eventId);
        event.setStockVersion(event.getStockVersion()+1);
        cache.warm(event, tiers.list(eventId), db.quotas(eventId));
    }

    /** 预览和实际成交都使用服务端票价。活动发生变动时重新校验。 */
    public Quote quote(Events event, GrabDTO dto) {
        LocalDateTime now = LocalDateTime.now();
        allowed(event != null && "PUBLISHED".equals(event.getStatus()), "活动不可购买");
        allowed(!now.isBefore(event.getSaleStart()) && now.isBefore(event.getSaleEnd()), "不在售票时间内");
        var items = new ArrayList<Item>();
        long amount = 0;
        int total = 0;
        for (var line : dto.items()) {
            var tier = tiers.queryById(event.getId(), line.tierId());
            allowed(tier != null && tier.getAvailable() >= line.quantity(), "票档不存在或余票不足");
            total += line.quantity();
            // 限制为前端能精确表示的整数分，同时避免数据库价格异常时乘法溢出。
            allowed(tier.getUnitPriceCents() <= (9007199254740991L-amount)/line.quantity(), "订单金额超出范围");
            long cents = Math.multiplyExact(tier.getUnitPriceCents(), line.quantity());
            amount = Math.addExact(amount, cents);
            items.add(new Item(tier.getId(),tier.getName(),tier.getUnitPriceCents(),line.quantity(),cents));
        }
        allowed(total>0 && total<=event.getMaxPerOrder(), "超过单笔限购数量");
        allowed(dto.expectedAmountCents()==null || amount==dto.expectedAmountCents(), "票价已变化，请重新确认");
        return new Quote(event.getName(),total,amount,items);
    }

    private GrabRequest receipt(GrabMessage msg, String state, String reason) {
        return new GrabRequest(msg.id(),msg.userId(),msg.request().eventId(),msg.request().requestId(),
                msg.digest(),msg.version(),state,reason);
    }

    /** 在同一事务写入抢票结果、订单、额度、库存和待投递任务，任一步失败都会回滚。 */
    @Transactional(rollbackFor = Exception.class)
    public void create(GrabMessage msg) {
        var dto = msg.request();
        // 持有活动共享锁直到提交，避免校验之后活动又被下架、结束或重建库存。
        var event = events.shared(dto.eventId());
        allowed(event != null && msg.version()==event.getStockVersion(), "活动库存已变更，请重新抢票");
        var quote = quote(event,dto);
        // 由用户和请求号的联合唯一键拦截并发重投。成功记录此时尚未提交。
        db.claim(receipt(msg,"SUCCESS",null));
        var now = LocalDateTime.now();
        // 从实际创建订单时计时，剩余售票时间不足时提前截止。
        var expires = now.plusMinutes(timeout);
        if (expires.isAfter(event.getSaleEnd())) expires=event.getSaleEnd();
        allowed(expires.isAfter(now), "活动已停售");
        var order = new Summary(msg.id(),"PW"+msg.id().replace("-",""),event.getId(),event.getName(),
                quote.totalQuantity(),quote.totalAmountCents(),"PENDING_PAYMENT",expires,now,null);
        db.insert(order);
        db.initQuota(event.getId(),msg.userId());
        allowed(db.quota(event.getId(),msg.userId(),quote.totalQuantity(),event.getMaxPerUser())==1,"超过个人限购");
        // 固定票档 ID 顺序加锁。任意一档不足时回滚所有已扣票档、订单和额度。
        for (Item item : quote.items())
            allowed(db.stock(event.getId(),item.tierId(),item.quantity())==1,"余票不足");
        db.insertItems(msg.id(),quote.items());
        db.log(msg.id(),null,order.status(),"CREATE",msg.userId());
        // 确认预占和投递延时消息分开记录，后台可以独立重试其中一项。
        db.enqueue(msg.id(),"SUCCESS");
        db.enqueue(msg.id(),"TIMEOUT");
    }

    /** 只将确定的业务拒绝落为失败。网络和数据库故障交给 RocketMQ 重试。 */
    @Transactional(rollbackFor = Exception.class)
    public void reject(GrabMessage msg, String reason) {
        db.claim(receipt(msg,"FAILED",reason));
        db.enqueue(msg.id(),"FAILED");
    }

    /** 用户取消和系统关单复用状态条件更新，只有一次能真正释放库存。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void close(String id, String actor) {
        var receipt = db.byId(id);
        if (receipt==null || (actor!=null && !actor.equals(receipt.userId())))
            throw new BusinessException(NOT_FOUND,"订单不存在");
        var event = events.shared(receipt.eventId());
        db.lockOrder(id);
        var order = db.order(id);
        if (order != null && "CLOSING".equals(order.status())) return;
        if (order==null) throw new BusinessException(NOT_FOUND,"订单不存在");
        // actor 为空表示系统触发。活动结束优先于超时和用户取消，便于追踪关单原因。
        String reason = "ENDED".equals(event.getStatus()) ? "EVENT_ENDED"
                : actor==null || !order.expireAt().isAfter(LocalDateTime.now()) ? "PAYMENT_TIMEOUT" : "USER_CANCEL";
        String state = "USER_CANCEL".equals(reason) ? "CANCELLED" : "CLOSED";
        if (actor!=null && !"PENDING_PAYMENT".equals(order.status())
                && !"CLOSED".equals(order.status()) && !"CANCELLED".equals(order.status()))
            throw new BusinessException(CONFLICT,"该订单不能取消");
        if (db.closing(id,reason)==1) {
            db.log(id,"PENDING_PAYMENT","CLOSING",reason,actor);
            db.enqueue(id,"PAY_CLOSE_REQUEST");
            return;
        }
        // 只有从待支付状态成功更新的事务才能回补。延时消息提前到达时也会更新零行。
        if (db.close(id,state,reason)==0) return;
        release(order,receipt,event,state,"PENDING_PAYMENT",reason,actor);
    }

    /** 同一入口处理未发起支付的直接关闭和支付宝确认后的延迟关闭。 */
    private void release(Summary order, GrabRequest receipt, Events event, String state,
                         String previous, String reason, String actor) {
        String id = order.id();
        // 负数表示释放原订单占用的额度和库存，使用购买时的明细逐档归还。
        allowed(db.quota(event.getId(),receipt.userId(),-order.totalQuantity(),event.getMaxPerUser())==1,"额度异常");
        for (Item item : db.items(id))
            allowed(db.stock(event.getId(),item.tierId(),-item.quantity())==1,"库存异常");
        db.log(id,previous,state,reason,actor);
        db.enqueue(id,"CLOSED");
    }

    /** 支付服务只提交用户和订单标识。订单金额和截止时间始终从票务库读取。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public PaymentEvent startPayment(String id, String buyer) {
        var receipt = db.byId(id);
        if (receipt == null || !receipt.userId().equals(buyer))
            throw new BusinessException(NOT_FOUND,"订单不存在");
        var event = events.shared(receipt.eventId());
        allowed(!"ENDED".equals(event.getStatus()),"活动已经结束");
        allowed("PENDING_PAYMENT".equals(db.lockOrder(id)),"订单不能支付");
        db.registerPayment(id);
        var payment = db.payment(id);
        allowed(payment.paymentNo()!=null && payment.expireAt().isAfter(LocalDateTime.now()),"订单已到期");
        return payment;
    }

    /** 消息消费与库存结算同事务。订单锁保证重投时先看到上一笔事务的结果。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void acceptPayment(String type, PaymentEvent result) {
        String id = result.orderId();
        var receipt = db.byId(id);
        allowed(receipt != null,"找不到支付订单");
        var event = events.shared(receipt.eventId());
        String previous = db.lockOrder(id);
        String key = result.key(type);
        if (db.received(key)>0) return;
        var expected = db.payment(id);
        allowed(result.paymentNo().equals(expected.paymentNo()) && result.amountCents()==expected.amountCents()
                && result.userId().equals(expected.userId()),"支付流水与订单不符");
        if ("PAY_SUCCESS".equals(type)) {
            allowed(result.paidAt()!=null,"缺少付款时间");
            if (db.settle(id,result.paidAt())==0) {
                // 已释放库存的订单不能重新扣票，留给对账处理。
                db.recordPayment(key,id,"CONFLICT");
                return;
            }
            for (Item item : db.items(id))
                allowed(db.sell(event.getId(),item.tierId(),item.quantity())==1,"预占数量异常");
            db.log(id,previous,"PAID","PAY_SUCCESS",null);
            db.enqueue(id,"PAID");
        } else {
            allowed("PAY_CLOSED".equals(type) && "CLOSING".equals(previous),"关单状态不符");
            var order = db.order(id);
            String state = "USER_CANCEL".equals(order.closeReason()) ? "CANCELLED" : "CLOSED";
            allowed(db.finishClose(id,state)==1,"关单状态已变化");
            release(order,receipt,event,state,previous,order.closeReason(),null);
        }
        db.recordPayment(key,id,"APPLIED");
    }
}
