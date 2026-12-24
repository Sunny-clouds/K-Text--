package cn.training.ticketing.auth.exception;

import cn.training.ticketing.common.Result.Result;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 认证服务的全局异常处理器。
 * <p>
 * 将业务异常、参数校验失败、非法请求体和并发注册发生的唯一键冲突，
 * 转换成带合适 HTTP 状态码的统一 {@code Result} JSON，避免向前端返回默认错误页。
 * </p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {


    /**
     * 业务层主动抛出异常时，使用异常携带的状态码和消息返回。
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Result.error(ex.getMessage()));
    }

    /**
     * 处理 {@code @Valid} 触发的 DTO 校验失败。
     * 这里取第一条字段错误的消息，以 400 返回。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                // 一个请求可能同时违反多条约束，这里只返回第一条便于前端直接展示。
                .findFirst()
                .map(DefaultMessageSourceResolvable::getDefaultMessage)
                .orElse("请求参数不合法");
        return ResponseEntity.badRequest().body(Result.error(message));
    }

    /**
     * 请求体为空、JSON 格式错误或类型无法转换时，统一返回 400。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest().body(Result.error("请求体格式错误"));
    }

    /**
     * 捕获数据库唯一键冲突，主要处理两个请求同时注册同一用户名的并发情况：
     * 即使前面的查询都没有查到重复，数据库约束仍会阻止第二条插入。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Result<Void>> handleDuplicateKey(DuplicateKeyException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Result.error("用户名已存在"));
    }
}
