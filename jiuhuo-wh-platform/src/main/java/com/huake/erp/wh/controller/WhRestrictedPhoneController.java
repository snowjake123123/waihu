package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhRestrictedPhone;
import com.huake.erp.wh.service.WhRestrictedPhoneService;
import com.huake.erp.wh.support.WhPhoneUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 受限电话（黑名单）Controller
 * <p>
 * 受限 ≠ 授权：这里只做「号码级」拦截台账，禁止外呼某个号码不代表禁止某个人外呼。
 *
 * @author mcf
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/wh/restricted")
@Api(tags = "外呼-受限电话")
public class WhRestrictedPhoneController {

    @Resource
    private WhRestrictedPhoneService whRestrictedPhoneService;

    @PostMapping("/page")
    @ApiOperation("受限电话分页列表（号码脱敏）")
    public BaseResult<Page<WhRestrictedPhone>> page(@RequestBody Map<String, Object> params) {
        return whRestrictedPhoneService.page(params);
    }

    @PostMapping("/save")
    @ApiOperation("新增/编辑受限号码")
    public BaseResult<WhRestrictedPhone> save(@RequestBody WhRestrictedPhone req) {
        return whRestrictedPhoneService.save(req);
    }

    @PostMapping("/release/{id}")
    @ApiOperation("解除受限（保留台账与审计）")
    public BaseResult<Integer> release(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        String remark = body == null || body.get("remark") == null ? null : body.get("remark").toString();
        return whRestrictedPhoneService.release(id, remark);
    }

    @GetMapping("/strategy")
    @ApiOperation("当前外呼策略")
    public BaseResult<Map<String, Object>> strategy() {
        return BaseResult.ofSuccess(whRestrictedPhoneService.strategyInfo());
    }

    @PostMapping("/strategy")
    @ApiOperation("保存外呼策略：WARN 提醒后可强制拨 / BLOCK 直接拦截")
    public BaseResult<Map<String, Object>> saveStrategy(@RequestBody Map<String, Object> body) {
        String strategy = body == null || body.get("strategy") == null ? null : body.get("strategy").toString();
        return whRestrictedPhoneService.saveStrategy(strategy);
    }

    @GetMapping("/check")
    @ApiOperation("号码是否命中受限电话（拨号前提示用）")
    public BaseResult<Map<String, Object>> check(@RequestParam(required = false) String phone) {
        WhRestrictedPhone hit = whRestrictedPhoneService.findActiveByPhone(phone);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("restricted", hit != null);
        result.put("maskedPhone", hit == null ? "" : WhPhoneUtil.mask(hit.getPhone()));
        result.put("reason", hit == null ? "" : hit.getRestrictReason());
        result.put("strategy", whRestrictedPhoneService.strategyInfo());
        return BaseResult.ofSuccess(result);
    }
}
