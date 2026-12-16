package com.huake.erp.wh.support;

/**
 * 数据权限越权异常：统一映射为 404（不可见）或 403（无权操作）。
 *
 * <p>用于返回 VO 而非 BaseResult 的查询入口（如账单详情），
 * 避免各入口自行拼错误结构导致越权提示不一致。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
public class WhDataScopeDeniedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 404=数据不存在或不可见；403=存在但无权操作 */
    private final int code;

    public WhDataScopeDeniedException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
