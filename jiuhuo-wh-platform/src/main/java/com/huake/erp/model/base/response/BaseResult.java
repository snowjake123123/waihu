package com.huake.erp.model.base.response;

import io.swagger.annotations.ApiModel;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 统一返回结果（外呼平台独立服务精简版）
 * 保持与 ERP 主服务一致的字段结构，前端请求封装可复用
 *
 * @param <R> 业务数据类型
 * @author mcf
 * @since 2026-11-20
 */
@Data
@ApiModel("全局返回结果")
public class BaseResult<R> implements Serializable {

    @Serial
    private static final long serialVersionUID = 818868154675898950L;

    /** 成功状态码 */
    private static final int SUCCESS_CODE = 200;

    /** 成功提示 */
    private static final String SUCCESS_MSG = "操作成功";

    /** 失败默认状态码 */
    private static final int FAIL_CODE = 500;

    private boolean success;

    private int code;

    private String i18nKey;

    private String msg;

    private R data;

    private Object[] args;

    /**
     * 成功返回（无数据）
     */
    public static <R> BaseResult<R> ofSuccess() {
        return ofSuccess(null);
    }

    /**
     * 成功返回
     *
     * @param data 业务数据
     */
    public static <R> BaseResult<R> ofSuccess(R data) {
        return ofSuccess(SUCCESS_CODE, SUCCESS_MSG, data);
    }

    /**
     * 成功返回（自定义状态码与提示）
     */
    public static <R> BaseResult<R> ofSuccess(int code, String msg, R data) {
        return new BaseResult<R>().setSuccess(true).setCode(code).setMsg(msg).setData(data);
    }

    /**
     * 失败返回（默认状态码）
     */
    public static <R> BaseResult<R> ofFail(String msg) {
        return ofFail(FAIL_CODE, msg);
    }

    /**
     * 失败返回
     */
    public static <R> BaseResult<R> ofFail(int code, String msg) {
        return ofFail(code, msg, null);
    }

    /**
     * 失败返回（带数据）
     */
    public static <R> BaseResult<R> ofFail(int code, String msg, R data) {
        return new BaseResult<R>().setSuccess(false).setCode(code).setMsg(msg).setData(data);
    }

    public boolean isSuccess() {
        return success;
    }

    public BaseResult<R> setSuccess(boolean success) {
        this.success = success;
        return this;
    }

    public BaseResult<R> setCode(int code) {
        this.code = code;
        return this;
    }

    public BaseResult<R> setMsg(String msg) {
        this.msg = msg;
        return this;
    }

    public BaseResult<R> setI18nKey(String i18nKey) {
        this.i18nKey = i18nKey;
        return this;
    }

    public BaseResult<R> setData(R data) {
        this.data = data;
        return this;
    }

    public BaseResult<R> setArgs(Object... args) {
        this.args = args;
        return this;
    }
}
