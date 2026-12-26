package cn.training.ticketing.payment.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.training.ticketing.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;

/** 支付宝以表单异步通知。禁止重复参数，签名与业务校验均成功才返回纯文本 success。 */
@RestController
@RequiredArgsConstructor
public class AlipayNotifyController {
    private final PaymentService service;

    @SaIgnore
    @PostMapping(value="/api/payment/alipay/notify", consumes="application/x-www-form-urlencoded", produces="text/plain")
    public String receive(HttpServletRequest request) {
        var data = new HashMap<String,String>();
        for (var field : request.getParameterMap().entrySet()) {
            if (field.getValue().length!=1) return "failure";
            data.put(field.getKey(),field.getValue()[0]);
        }
        return service.processNotification(data) ? "success" : "failure";
    }
}
