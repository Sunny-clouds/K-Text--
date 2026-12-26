package cn.training.ticketing.payment.service;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.message.PaymentEvent;
import cn.training.ticketing.common.vo.PaymentVO.*;
import cn.training.ticketing.payment.mapper.PaymentMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Set;
import static cn.training.ticketing.common.utils.EventRules.allowed;

/** 支付库事务边界。这里只访问本地数据库，支付宝查单和发送 MQ 都在事务外完成。 */
@Service
@RequiredArgsConstructor
public class PaymentTransactions {
    private final PaymentMapper db;
    private final ObjectMapper json;
    private final PaymentProperties config;

    /** 关单事件和发起支付可任意顺序抵达，先到的请求负责创建唯一流水。 */
    @Transactional(rollbackFor=Exception.class)
    public void register(PaymentEvent order, boolean closing) {
        db.init(order);
        var p = db.lock(order.paymentNo());
        allowed(p!=null && p.orderId().equals(order.orderId()) && p.amountCents()==order.amountCents()
                && p.userId().equals(order.userId()),"支付登记不一致");
        if (closing) db.beginClose(p.paymentNo());
        else allowed("WAIT_PAY".equals(p.status()) && p.expireAt().isAfter(LocalDateTime.now()),"该流水已不能支付");
    }

    /** 查单、回调统一经过行锁。已收款不可降级，迟到的收款进入异常队列。 */
    @Transactional(rollbackFor=Exception.class)
    public boolean confirm(Evidence e) throws Exception {
        // 缺少关键字段或出现未知状态时不确认通知，避免空状态触发异常或被当作成功。
        boolean missing = "QUERY".equals(e.source()) && "NOT_FOUND".equals(e.state());
        if (e.paymentNo()==null || e.paymentNo().isBlank() || e.state()==null ||
                (!missing && !Set.of("WAIT_BUYER_PAY","TRADE_SUCCESS","TRADE_FINISHED","TRADE_CLOSED").contains(e.state()))) {
            db.audit(e,"INVALID");
            return false;
        }
        var p = db.lock(e.paymentNo());
        if (p==null || p.amountCents()!=e.cents() || p.tradeNo()!=null && !p.tradeNo().equals(e.tradeNo())) {
            db.audit(e,"MISMATCH");
            return false;
        }
        if ("WAIT_BUYER_PAY".equals(e.state())) {
            if (e.tradeNo()==null || e.tradeNo().isBlank()) return false;
            if (p.tradeNo()==null && db.observe(e)==1) db.audit(e,"TRADE_OBSERVED");
            // 并发回调可能已经确认收款，过期的查询结果不能再触发渠道关单。
            return "WAIT_PAY".equals(p.status()) || "CLOSING".equals(p.status());
        }
        if (missing && "CLOSING".equals(p.status()) && db.missingConfirmed(e.paymentNo(),config.close().confirmIntervalSeconds())==0) {
            // 即使表单已过期也要再次核实，避免把渠道传播延迟当作关单成功。
            db.audit(e,"MISSING_AFTER_EXPIRY");
            return true;
        }
        boolean paid = Set.of("TRADE_SUCCESS","TRADE_FINISHED").contains(e.state());
        if (paid && (e.tradeNo()==null || e.tradeNo().isBlank() || e.paidAt()==null)) return false;
        if ("SUCCESS".equals(p.status()) || "EXCEPTION".equals(p.status())) {
            db.audit(e,"ALREADY_PROCESSED");
        } else if (paid && "CLOSED".equals(p.status())) {
            // 不再动已释放的库存，保留真实收款流水交由人工核对。
            db.paid(e);
            db.conflict(p.paymentNo());
            db.audit(e,"LATE_PAYMENT");
        } else if (paid) {
            db.paid(e);
            enqueue(p,"PAY_SUCCESS",e.paidAt());
            db.audit(e,"SETTLED");
        } else if ((missing || "TRADE_CLOSED".equals(e.state())) && "CLOSING".equals(p.status())) {
            db.closed(p.paymentNo());
            enqueue(p,"PAY_CLOSED",null);
            db.audit(e,"CLOSED");
        } else {
            // 收到渠道主动关单时等待票务服务进入 CLOSING，避免越过订单状态机。
            db.audit(e,"NO_CHANGE");
        }
        return true;
    }

    /** 事务内冻结消息快照，进程重启后仍可重投。 */
    private void enqueue(PaymentRecord p,String type,LocalDateTime paidAt) throws Exception {
        var event = new PaymentEvent(p.orderId(),p.orderNo(),p.userId(),p.paymentNo(),
                p.amountCents(),p.expireAt(),paidAt);
        db.enqueue(new Notice(event.key(type),type,json.writeValueAsString(event)));
    }
}
