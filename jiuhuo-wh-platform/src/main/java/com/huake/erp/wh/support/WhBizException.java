package com.huake.erp.wh.support;

/**
 * 带业务码的通用业务异常：用于需要返回明确业务码（而非笼统 500）的校验失败场景，
 * 例如线路不存在（404）、坐席状态流转被拒绝（4803）。
 *
 * @author mcf
 * @since 2026-12-16
 */
public class WhBizException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int code;

    public WhBizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
