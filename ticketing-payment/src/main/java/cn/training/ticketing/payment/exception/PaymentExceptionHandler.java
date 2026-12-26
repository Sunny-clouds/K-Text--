package cn.training.ticketing.payment.exception;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.exception.BusinessExceptionHandler;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;

/** 屏蔽远端响应和 SDK 原始报错，防止签名参数出现在浏览器中。 */
@RestControllerAdvice
public class PaymentExceptionHandler extends BusinessExceptionHandler {
    @ExceptionHandler(feign.FeignException.class)
    ResponseEntity<Result<Void>> upstream(feign.FeignException error) {
        boolean unavailable = error.status()<0 || error.status()>=500;
        return ResponseEntity.status(unavailable?503:409).body(Result.error(
                unavailable?"订单服务暂时不可用":"当前订单无法支付，请刷新订单状态"));
    }
}
