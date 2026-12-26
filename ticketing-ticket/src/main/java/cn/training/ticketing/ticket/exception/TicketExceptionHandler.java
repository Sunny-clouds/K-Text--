package cn.training.ticketing.ticket.exception;

import cn.training.ticketing.common.exception.BusinessExceptionHandler;
import cn.training.ticketing.common.Result.Result;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** 集中将业务异常、唯一键冲突和参数解析错误转换为统一的 HTTP 响应。 */
@RestControllerAdvice
public class TicketExceptionHandler extends BusinessExceptionHandler {
    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Result<Void>> duplicate() {
        return ResponseEntity.status(409).body(Result.error("同一活动下票档名称不能重复"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Result<Void>> referenced() {
        return ResponseEntity.status(409).body(Result.error("记录已被引用或不符合数据约束"));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<Result<Void>> invalid() {
        return ResponseEntity.badRequest().body(Result.error("参数格式错误，请检查数字和日期时间"));
    }
}
