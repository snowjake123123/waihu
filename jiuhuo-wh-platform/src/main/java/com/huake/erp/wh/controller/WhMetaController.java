package com.huake.erp.wh.controller;

import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.support.WhErpSelectorClient;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台字典接口
 * <p>
 * 租户与组织属于 ERP 主数据，外呼库不复制，这里按路径转发 ERP 的
 * /wh/selector/tenants 与 /wh/selector/orgs，供管理端做下拉选择与名称展示。
 *
 * @author mcf
 * @since 2026-11-20
 */
@Api(tags = "外呼平台-字典")
@RestController
@RequestMapping("/wh/meta")
public class WhMetaController {

    @Resource
    private WhErpSelectorClient whErpSelectorClient;

    /**
     * 租户下拉数据
     */
    @ApiOperation("租户下拉数据")
    @GetMapping("/tenants")
    public BaseResult<List<Map<String, Object>>> tenants(@RequestParam(required = false) String keyword) {
        if (!whErpSelectorClient.enabled()) {
            return BaseResult.ofSuccess(Collections.emptyList());
        }
        Map<String, String> params = new HashMap<>(2);
        params.put("keyword", keyword);
        return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/tenants", params));
    }

    /**
     * 组织下拉数据
     *
     * @param tenantId 指定租户时只返回该租户下的组织，留空返回全部
     */
    @ApiOperation("组织下拉数据")
    @GetMapping("/orgs")
    public BaseResult<List<Map<String, Object>>> orgs(@RequestParam(required = false) String tenantId,
                                                      @RequestParam(required = false) String keyword) {
        if (!whErpSelectorClient.enabled()) {
            return BaseResult.ofSuccess(Collections.emptyList());
        }
        Map<String, String> params = new HashMap<>(4);
        params.put("tenantId", tenantId);
        params.put("keyword", keyword);
        return BaseResult.ofSuccess(whErpSelectorClient.fetch("/wh/selector/orgs", params));
    }
}
