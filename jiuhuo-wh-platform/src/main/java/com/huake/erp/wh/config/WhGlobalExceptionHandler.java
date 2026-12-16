package com.huake.erp.wh.config;

import com.huake.erp.model.base.response.BaseResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理
 * 业务异常直接回传提示，未登录与参数校验统一转成可读文案，避免前端拿到堆栈
 *
 * @author mcf
 * @since 2026-11-20
 */
@RestControllerAdvice
@Slf4j
public class WhGlobalExceptionHandler {

    /** 参数校验失败状态码 */
    private static final int PARAM_ERROR_CODE = 400;

    /**
     * 参数校验异常
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public BaseResult<Void> handleValidException(Exception e) {
        String message = "参数校验失败";
        if (e instanceof MethodArgumentNotValidException ex && ex.getBindingResult().getFieldError() != null) {
            FieldError fieldError = ex.getBindingResult().getFieldError();
            message = fieldError == null ? message : fieldError.getDefaultMessage();
        } else if (e instanceof BindException ex && ex.getBindingResult().getFieldError() != null) {
            message = ex.getBindingResult().getFieldError().getDefaultMessage();
        }
        return BaseResult.ofFail(PARAM_ERROR_CODE, message);
    }

    /**
     * 无管理端权限：单独返回 4603，前端据此隐藏管理端入口并退回工作台端
     */
    @ExceptionHandler(com.huake.erp.wh.auth.WhAdminRequiredException.class)
    public BaseResult<Void> handleAdminRequired(com.huake.erp.wh.auth.WhAdminRequiredException e) {
        return BaseResult.ofFail(com.huake.erp.wh.auth.WhAdminRequiredException.CODE, e.getMessage());
    }

    /**
     * 数据权限越权：统一 404（不可见）/ 403（无权操作），不依赖前端隐藏
     */
    @ExceptionHandler(com.huake.erp.wh.support.WhDataScopeDeniedException.class)
    public BaseResult<Void> handleDataScopeDenied(com.huake.erp.wh.support.WhDataScopeDeniedException e) {
        log.warn("数据权限拦截: code={} msg={}", e.getCode(), e.getMessage());
        return BaseResult.ofFail(e.getCode(), e.getMessage());
    }

    /**
     * 带业务码的业务异常（如线路不存在 404、坐席状态冲突 4803）
     */
    @ExceptionHandler(com.huake.erp.wh.support.WhBizException.class)
    public BaseResult<Void> handleBizCode(com.huake.erp.wh.support.WhBizException e) {
        log.warn("业务校验失败: code={} msg={}", e.getCode(), e.getMessage());
        return BaseResult.ofFail(e.getCode(), e.getMessage());
    }

    /**
     * 业务异常：抛出 IllegalArgument/IllegalState 的提示直接透出
     */
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public BaseResult<Void> handleBizException(RuntimeException e) {
        log.warn("业务校验失败: {}", e.getMessage());
        return BaseResult.ofFail(e.getMessage());
    }

    /**
     * 兜底异常
     */
    @ExceptionHandler(Exception.class)
    public BaseResult<Void> handleException(Exception e) {
        log.error("外呼平台接口异常", e);
        return BaseResult.ofFail("系统繁忙，请稍后重试");
    }
}
