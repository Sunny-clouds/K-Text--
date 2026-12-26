package cn.training.ticketing.payment.service;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.exception.BusinessException;
import cn.training.ticketing.common.security.*;
import cn.training.ticketing.common.vo.PaymentVO.*;
import cn.training.ticketing.payment.channel.AlipayChannel;
import cn.training.ticketing.payment.client.TicketOrderClient;
import cn.training.ticketing.payment.config.AlipaySettings;
import cn.training.ticketing.payment.mapper.PaymentMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
import static cn.training.ticketing.common.exception.BusinessException.Kind.*;
import static cn.training.ticketing.common.utils.EventRules.allowed;

/** 编排跨服务调用；远程请求期间不持有本地数据库锁。 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentProperties config;
    private final TicketOrderClient ticket;
    private final PaymentTransactions tx;
    private final AlipayChannel alipay;
    private final AlipaySettings settings;
    private final PaymentMapper db;
    private final CurrentUser current;
    private final InternalTrust trust;
    private final StringRedisTemplate redis;

    /** 一次性随机凭证绑定已签名地址，浏览器地址栏不会携带 Sa-Token。 */
    public Checkout create(String id) {
        var order = ticket.start(id,current.id(),trust.token());
        tx.register(order,false);
        try {
            String url = alipay.checkout(order);
            String token = UUID.randomUUID().toString();
            long seconds = Math.min(config.checkoutTtlSeconds(),Duration.between(LocalDateTime.now(),order.expireAt()).getSeconds());
            allowed(seconds>0,"付款时间已结束");
            redis.opsForValue().set("checkout:"+token,order.orderId()+"|"+url,Duration.ofSeconds(seconds));
            return new Checkout("/api/payment/alipay/checkout/"+token);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(CONFLICT,"收银台暂不可用，请稍后重试");
        }
    }

    /** Redis GETDEL 保证浏览器重放跳转地址时不会再次取得签名链接。 */
    public String redeem(UUID token) {
        String value = redis.opsForValue().getAndDelete("checkout:"+token);
        allowed(value!=null,"支付链接已失效，请重新发起");
        int split = value.indexOf('|');
        var p = db.byOrder(value.substring(0,split));
        String url = value.substring(split+1);
        allowed("WAIT_PAY".equals(p.status()) && p.expireAt().isAfter(LocalDateTime.now())
                && url.startsWith(settings.gateway()+"?"),"支付已结束");
        return url;
    }

    /** 列表、查询和主动核对都按购买人隔离，不能通过订单号访问他人的交易。 */
    public PaymentRecord owned(String id) {
        var record = db.byOrder(id);
        if (record==null || !current.id().equals(record.userId())) throw new BusinessException(NOT_FOUND,"支付流水不存在");
        return record;
    }

    public List<PaymentRecord> records(int page) {
        allowed(page>=1 && page<=1000000,"页码超出范围");
        return db.records(current.id(),(page-1)*20);
    }

    public List<PaymentRecord> exceptions() { return db.exceptions(); }

    /** 浏览器和后台任务均使用条件更新取得查询资格，防止多个实例一起查同一笔。 */
    public void reconcile(PaymentRecord p) {
        if (p==null || db.claim(p.paymentNo(),config.query())!=1) return;
        try {
            var evidence = alipay.query(p);
            if (evidence==null || !tx.confirm(evidence)) return;
            // 交易存在时必须收到明确的关闭结果，远程超时不能视为释放库存的依据。
            if ("CLOSING".equals(p.status()) && "WAIT_BUYER_PAY".equals(evidence.state())
                    && alipay.close(p.paymentNo())) {
                tx.confirm(new Evidence(p.paymentNo(),evidence.tradeNo(),"TRADE_CLOSED",
                        evidence.cents(),null,null,"QUERY"));
            }
        } catch (Exception ex) {
            log.warn("支付宝核对未完成，等待重试，订单 {}，原因类型 {}",p.orderId(),ex.getClass().getSimpleName());
        }
    }

    /** 未经验证的字段不进入业务表，通知应答必须在数据库提交之后。 */
    public boolean processNotification(Map<String,String> data) {
        Evidence evidence;
        try {
            evidence = alipay.notification(data);
        } catch (Exception invalid) {
            db.audit(new Evidence(null,null,null,0,null,null,"NOTIFY"),"REJECTED");
            return false;
        }
        try {
            return tx.confirm(evidence);
        } catch (Exception ex) {
            log.warn("支付通知未提交，等待重投，原因类型 {}",ex.getClass().getSimpleName());
            return false;
        }
    }
}
