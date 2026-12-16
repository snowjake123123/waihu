package com.huake.erp.wh.controller;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.auth.WhCallbackSignatureVerifier;
import com.huake.erp.wh.service.WhCallCdrService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * 开放回调入口（免登录）
 *
 * <p>线路平台没有 ERP 登录态，回调统一走 {@code /wh/open/**} 白名单；
 * 同时保留历史地址 {@code /wh/call/cdr-callback}，避免已配置的线路需要改地址。</p>
 *
 * <p>安全与重试语义：请求体按原始字符串读取以便做 HMAC 签名校验；签名失败返回 401，
 * 密钥未配置返回 503（可重试），报文错误返回 400/422。线路侧通常对非 2xx 响应重试，
 * 因此临时性失败（DB/配置未就绪）不会再被 200 静默吞掉。</p>
 *
 * @author mcf
 * @since 2026-12-15
 */
@RestController
@Api(tags = "外呼-开放回调")
@Slf4j
public class WhOpenCallController {

    @Resource
    private WhCallCdrService whCallCdrService;

    @Resource
    private WhCallbackSignatureVerifier whCallbackSignatureVerifier;

    @PostMapping({"/wh/open/call/cdr-callback", "/wh/call/cdr-callback"})
    @ApiOperation("线路平台 CDR 回调（开放路径，签名校验 + 幂等）")
    public ResponseEntity<BaseResult<Map<String, Object>>> cdrCallback(HttpServletRequest request,
                                                                       @RequestBody(required = false) String rawBody) {
        if (rawBody == null || rawBody.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(BaseResult.ofFail(400, "回调报文不能为空"));
        }
        WhCallbackSignatureVerifier.Result verification = whCallbackSignatureVerifier.verify(request, rawBody);
        if (!verification.isAccepted()) {
            log.warn("CDR 回调签名校验未通过：uri={}, reason={}", request.getRequestURI(), verification.getMessage());
            return ResponseEntity.status(verification.getHttpStatus())
                    .body(BaseResult.ofFail(verification.getHttpStatus(), verification.getMessage()));
        }
        if (!verification.isVerified()) {
            log.warn("CDR 回调未配置签名密钥，已按兼容模式放行：uri={}", request.getRequestURI());
        }
        Map<String, Object> body;
        try {
            JSONObject json = JSON.parseObject(rawBody);
            if (json == null) {
                return ResponseEntity.badRequest().body(BaseResult.ofFail(400, "回调报文不是合法 JSON"));
            }
            body = json;
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(BaseResult.ofFail(400, "回调报文不是合法 JSON"));
        }
        try {
            Map<String, Object> result = whCallCdrService.handleCallback(body);
            // 业务成功后再确认 nonce；失败/冲突时不消费，线路可原样重试
            whCallbackSignatureVerifier.confirmNonce(verification);
            return ResponseEntity.ok(BaseResult.ofSuccess(result));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                    .body(BaseResult.ofFail(422, e.getMessage()));
        } catch (IllegalStateException e) {
            // 并发冲突/租户信息缺失等可恢复问题，返回 409 让线路侧重试
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(BaseResult.ofFail(409, e.getMessage()));
        }
    }
}
