package com.huake.erp.wh.service;

import java.util.Map;

/**
 * 线路平台 CDR 回调处理
 * 平台回调无登录态，统一在这里完成通话记录定位、租户绑定、幂等更新、计费与转写占位。
 *
 * @author mcf
 * @since 2026-12-15
 */
public interface WhCallCdrService {

    /**
     * 处理一次 CDR 回调
     *
     * @param body 回调报文
     * @return 处理结果（通话 id、状态、是否重复回调等）
     */
    Map<String, Object> handleCallback(Map<String, Object> body);
}
