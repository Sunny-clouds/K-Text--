package cn.training.ticketing.user.exception;

import cn.training.ticketing.common.Result.Result;
import cn.training.ticketing.common.exception.BusinessExceptionHandler;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** 复用公共业务异常处理。数据库唯一键冲突返回 409，避免向客户端暴露 SQL。 */
@RestControllerAdvice
public class UserExceptionHandler extends BusinessExceptionHandler {
    @ExceptionHandler(DuplicateKeyException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Result<Void> duplicate() { return Result.error("用户名或角色编码已存在"); }
}
