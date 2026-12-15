package com.huake.erp.wh.auth;

/**
 * 无管理端权限异常
 * <p>
 * 前端对 4603 单独处理（提示无权限并退回工作台端），避免与普通业务失败混淆。
 *
 * @author mcf
 * @since 2026-11-24
 */
public class WhAdminRequiredException extends RuntimeException {

    /** 无管理端权限状态码 */
    public static final int CODE = 4603;

    public WhAdminRequiredException() {
        super("当前账号不在外呼平台管理端白名单内，如需开通请联系平台管理员");
    }
}
