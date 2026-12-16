package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.service.WhLineRoutingService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作台-线路状态（只读 + 坐席切换）。
 *
 * <p>不经过 {@code WhAdminGuard}，按当前登录租户/组织过滤；只返回可用性与默认外显，
 * <b>不返回成本费率</b>，避免把平台成本价暴露给租户坐席。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Api(tags = "外呼工作台-线路状态")
@RestController
@RequestMapping("/wh/line")
public class WhLineController {

    @Resource
    private WhLineRoutingService whLineRoutingService;

    /**
     * 当前坐席可用线路。
     */
    @GetMapping("/my")
    @ApiOperation("当前坐席可用线路")
    public BaseResult<Map<String, Object>> my() {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        Long tenantId = user.getTenantId() == null ? 0L : user.getTenantId();
        Long orgId = user.getOrgId() == null ? 0L : user.getOrgId();
        List<Map<String, Object>> lines = whLineRoutingService.myLines(tenantId, orgId, user.getUserId());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("routingEnabled", whLineRoutingService.enabled(tenantId));
        data.put("lines", lines);
        return BaseResult.ofSuccess(data);
    }

    /**
     * 坐席切换当前线路。
     */
    @PostMapping("/select")
    @ApiOperation("坐席切换当前线路")
    public BaseResult<Map<String, Object>> select(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        Long lineId = toLong(body == null ? null : body.get("lineId"));
        if (lineId == null) {
            return BaseResult.ofFail(400, "请选择线路");
        }
        Long tenantId = user.getTenantId() == null ? 0L : user.getTenantId();
        Long orgId = user.getOrgId() == null ? 0L : user.getOrgId();
        return BaseResult.ofSuccess(whLineRoutingService.selectLine(tenantId, orgId,
                user.getUserId(), lineId, user.getRealName()));
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
