package cn.training.ticketing.common.exception;

import lombok.Getter;

/** 业务层只描述失败类别和原因。运行时异常会触发 Spring 事务回滚。 */
@Getter
public class BusinessException extends RuntimeException {
    public enum Kind { BAD_REQUEST, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, CONFLICT }

    private final Kind kind;

    public BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }
}
