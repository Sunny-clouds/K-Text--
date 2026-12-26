package cn.training.ticketing.ticket.controller;

import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.security.InternalTrust;
import cn.training.ticketing.common.message.PaymentEvent;
import cn.training.ticketing.ticket.service.OrderTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 仅接受可信支付服务发起的内部登记，不向网关暴露。 */
@RestController
@RequiredArgsConstructor
public class InternalPaymentController {
    private final InternalTrust trust;
    private final OrderTransactions orders;

    @PostMapping("/internal/orders/{id}/payment/start")
    public PaymentEvent start(@PathVariable String id, @RequestParam String buyer,
                              @RequestHeader(AuthConstants.INTERNAL) String token) {
        trust.verify(token);
        return orders.startPayment(id,buyer);
    }
}
