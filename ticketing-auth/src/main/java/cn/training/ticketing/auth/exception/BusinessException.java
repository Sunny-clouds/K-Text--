package cn.training.ticketing.auth.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 认证业务规则不满足时抛出的异常。
 * <p>
 * 异常中同时携带给客户端看的消息和对应的 HTTP 状态码，
 * 由 {@link GlobalExceptionHandler} 统一转换成响应。
 * </p>
 */
@Getter
public class BusinessException extends RuntimeException {

    /** 全局异常处理器最终返回给客户端的 HTTP 状态码。 */
    private final HttpStatus status;

    /**
     * @param status  应返回的 HTTP 状态码，例如 400、401、409
     * @param message 可展示给客户端的错误说明
     */
    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
}
