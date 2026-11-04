package com.szb.agent.admin.common.exception;

import com.szb.agent.admin.common.pojo.CommonResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;

/**
 * 全局异常处理器
 * <p>
 * 捕获控制器及 Service 层抛出的业务异常（如 ServiceException）、参数校验异常等，
 * 统一包装为 CommonResult 返回对象，确保前端能收到符合标准的错误响应。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理 ServiceException 业务异常
     */
    @ExceptionHandler(ServiceException.class)
    public CommonResult<?> serviceExceptionHandler(ServiceException ex) {
        log.info("[serviceExceptionHandler] 业务异常: code={}, msg={}", ex.getCode(), ex.getMessage());
        return CommonResult.error(ex.getCode(), ex.getMessage());
    }

    /**
     * 处理 ServerException 系统异常
     */
    @ExceptionHandler(ServerException.class)
    public CommonResult<?> serverExceptionHandler(ServerException ex) {
        log.error("[serverExceptionHandler] 系统异常: code={}, msg={}", ex.getCode(), ex.getMessage(), ex);
        return CommonResult.error(ex.getCode(), ex.getMessage());
    }

    /**
     * 处理参数校验异常 (WebFlux 响应式 WebExchangeBindException)
     */
    @ExceptionHandler(WebExchangeBindException.class)
    public CommonResult<?> bindExceptionHandler(WebExchangeBindException ex) {
        String msg = ex.getFieldError() != null ? ex.getFieldError().getDefaultMessage() : "参数校验不通过";
        log.warn("[bindExceptionHandler] 参数校验异常: {}", msg);
        return CommonResult.error(400, msg);
    }

    /**
     * 处理兜底的未知 Exception
     */
    @ExceptionHandler(Exception.class)
    public CommonResult<?> defaultExceptionHandler(Exception ex) {
        log.error("[defaultExceptionHandler] 系统未知异常: ", ex);
        return CommonResult.error(500, "系统内部错误: " + ex.getMessage());
    }
}
