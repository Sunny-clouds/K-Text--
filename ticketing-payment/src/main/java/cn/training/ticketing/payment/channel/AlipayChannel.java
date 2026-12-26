package cn.training.ticketing.payment.channel;

import cn.training.ticketing.common.config.PaymentProperties;
import cn.training.ticketing.common.entity.PaymentRecord;
import cn.training.ticketing.common.message.PaymentEvent;
import cn.training.ticketing.common.vo.PaymentVO.Evidence;
import cn.training.ticketing.payment.config.AlipaySettings;
import com.alipay.api.domain.*;
import com.alipay.api.request.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import static cn.training.ticketing.common.utils.EventRules.allowed;

/** 支付宝 SDK 适配层。将通知和主动查单统一转为同一种核对凭据。 */
@Component
@RequiredArgsConstructor
public class AlipayChannel {
    private final PaymentProperties config;
    private final AlipaySettings settings;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 生成已签名的收银台地址，支付有效期沿用原订单，刷新页面不会延长。 */
    public String checkout(PaymentEvent order) throws Exception {
        var model = new AlipayTradePagePayModel();
        model.setOutTradeNo(order.paymentNo());
        model.setSubject("票岛活动门票 " + order.orderNo());
        model.setTotalAmount(BigDecimal.valueOf(order.amountCents(),2).toPlainString());
        model.setProductCode(settings.productCode());
        model.setTimeExpire(TIME.format(order.expireAt()));
        var request = new AlipayTradePagePayRequest();
        request.setBizModel(model);
        request.setReturnUrl(settings.returnUrl);
        if (!settings.notifyUrl.isBlank()) request.setNotifyUrl(settings.notifyUrl);
        String url = settings.client().pageExecute(request,"GET").getBody();
        allowed(url!=null && url.startsWith(settings.gateway()+"?"),"支付地址无效");
        return url;
    }

    /** 金额不允许四舍五入，收到非整数分时拒绝确认。 */
    private long cents(String amount) {
        return new BigDecimal(amount).movePointRight(2).longValueExact();
    }

    public Evidence notification(Map<String,String> values) throws Exception {
        allowed(settings.verify(values) && settings.merchant(values),"支付宝通知校验失败");
        String paid = values.get("gmt_payment");
        return new Evidence(values.get("out_trade_no"),values.get("trade_no"),values.get("trade_status"),
                cents(values.get("total_amount")),paid==null?null:LocalDateTime.parse(paid,TIME),
                values.get("notify_id"),"NOTIFY");
    }

    /** 先查再关。SDK 校验渠道响应签名，通信异常时上层保持原状态，等待重查。 */
    public Evidence query(PaymentRecord record) throws Exception {
        var model = new AlipayTradeQueryModel();
        model.setOutTradeNo(record.paymentNo());
        var request = new AlipayTradeQueryRequest();
        request.setBizModel(model);
        var result = settings.client().execute(request);
        boolean closing = "CLOSING".equals(record.status());
        if (!result.isSuccess()) {
            // 签名表单可能尚未打开。过期后留出传播时间且再次查无交易才允许释放。
            if (closing && "ACQ.TRADE_NOT_EXIST".equals(result.getSubCode())
                    && record.expireAt().plusSeconds(config.close().graceSeconds()).isBefore(LocalDateTime.now())
                    && record.tradeNo()==null) {
                return new Evidence(record.paymentNo(),null,"NOT_FOUND",record.amountCents(),null,null,"QUERY");
            }
            return null;
        }
        allowed(record.paymentNo().equals(result.getOutTradeNo()),"渠道返回的流水号不一致");
        String state = result.getTradeStatus();
        long amount = cents(result.getTotalAmount());
        allowed(amount==record.amountCents(),"渠道金额不一致");
        var date = result.getSendPayDate();
        return new Evidence(record.paymentNo(),result.getTradeNo(),state,amount,
                date==null?null:LocalDateTime.ofInstant(date.toInstant(),ZoneId.of("Asia/Shanghai")),null,"QUERY");
    }

    /** 先在本地提交已观察到的交易号，再发起远程关单。超时保留原状态，等下一轮查单。 */
    public boolean close(String paymentNo) throws Exception {
        var model = new AlipayTradeCloseModel();
        model.setOutTradeNo(paymentNo);
        var request = new AlipayTradeCloseRequest();
        request.setBizModel(model);
        var reply = settings.client().execute(request);
        return reply.isSuccess() && paymentNo.equals(reply.getOutTradeNo());
    }
}
