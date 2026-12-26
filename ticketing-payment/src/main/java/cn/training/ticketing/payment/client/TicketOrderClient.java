package cn.training.ticketing.payment.client;

import cn.training.ticketing.common.constant.AuthConstants;
import cn.training.ticketing.common.message.PaymentEvent;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

/** Nacos 发现票务服务。内部密钥只发往指定服务，用户身份来自当前网关请求。 */
@FeignClient(name="ticketing-ticket")
public interface TicketOrderClient {
    @PostMapping("/internal/orders/{id}/payment/start")
    PaymentEvent start(@PathVariable("id") String id, @RequestParam("buyer") String buyer,
                       @RequestHeader(AuthConstants.INTERNAL) String token);
}
