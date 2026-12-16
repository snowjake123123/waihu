package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.service.WhSeatService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 平台端坐席总览（跨租户只读）
 * <p>
 * 只对平台运营白名单开放（/wh/platform/** 统一鉴权），用于排查配额与在线情况。
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh/platform/seat")
@Api(tags = "外呼-平台端坐席总览")
public class WhPlatformSeatController {

    @Resource
    private WhSeatService whSeatService;

    @PostMapping("/page")
    @ApiOperation("跨租户坐席分页")
    public BaseResult<Page<Map<String, Object>>> page(@RequestBody Map<String, Object> params) {
        params.put("platform", true);
        return whSeatService.page(params);
    }

    @GetMapping("/{id}")
    @ApiOperation("坐席详情")
    public BaseResult<Map<String, Object>> detail(@PathVariable Long id) {
        boolean ignored = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            return whSeatService.detail(id);
        } finally {
            TenantIgnoreContext.setIgnore(ignored);
        }
    }

    @GetMapping("/statistics")
    @ApiOperation("全平台坐席实时汇总")
    public BaseResult<Map<String, Object>> statistics() {
        boolean ignored = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            return whSeatService.statistics();
        } finally {
            TenantIgnoreContext.setIgnore(ignored);
        }
    }
}
