package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.service.WhAccountService;
import com.huake.erp.wh.service.WhBillService;
import com.huake.erp.wh.service.WhInvoiceApplyService;
import com.huake.erp.wh.vo.resp.WhBillDetailRespVo;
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
 * 企业端账户与账单接口：余额/流水、账单详情与支付、开票申请。
 *
 * <p>租户一律取自登录态，不接受前端传入 tenantId，从接口层锁死数据域。
 * 所有出参使用企业端 DTO，不含线路成本与毛利。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh/tenant")
@Api(tags = "外呼平台-企业账户与账单")
public class WhTenantBillingController {

    @Resource
    private WhAccountService whAccountService;

    @Resource
    private WhBillService whBillService;

    @Resource
    private WhInvoiceApplyService whInvoiceApplyService;

    @GetMapping("/account")
    @ApiOperation("当前余额/信用/欠费/未出账/预计期末")
    public BaseResult<Map<String, Object>> account() {
        return BaseResult.ofSuccess(whAccountService.accountOverview(currentTenantId()));
    }

    @PostMapping("/account/flow/page")
    @ApiOperation("资金流水分页")
    public BaseResult<Map<String, Object>> flowPage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whAccountService.flowPage(currentTenantId(), body));
    }

    @PostMapping("/recharge/page")
    @ApiOperation("本租户充值记录（只读）")
    public BaseResult<Map<String, Object>> rechargePage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whAccountService.rechargePage(currentTenantId(), body));
    }

    @GetMapping("/invoice/{id}")
    @ApiOperation("账单详情（期初/充值/消费/调整/期末，无成本字段）")
    public BaseResult<WhBillDetailRespVo> invoiceDetail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whBillService.tenantDetail(id, currentTenantId()));
    }

    @PostMapping("/invoice/{id}/pay")
    @ApiOperation("确认账单已支付")
    public BaseResult<Map<String, Object>> invoicePay(@PathVariable Long id) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whAccountService.payBill(id, currentTenantId(),
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/invoice/apply")
    @ApiOperation("提交开票申请")
    public BaseResult<Map<String, Object>> invoiceApply(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        Map<String, Object> result = whInvoiceApplyService.apply(currentTenantId(), body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName());
        return wrap(result);
    }

    @PostMapping("/invoice/apply/page")
    @ApiOperation("我的开票记录与状态")
    public BaseResult<Map<String, Object>> invoiceApplyPage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whInvoiceApplyService.page(currentTenantId(), body));
    }

    @PostMapping("/invoice/apply/cancel")
    @ApiOperation("撤销开票申请（仅已申请）")
    public BaseResult<Map<String, Object>> invoiceApplyCancel(@RequestBody Map<String, Object> body) {
        Long id = toLong(body == null ? null : body.get("id"));
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whInvoiceApplyService.cancel(id, currentTenantId(),
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    private BaseResult<Map<String, Object>> wrap(Map<String, Object> result) {
        if (result != null && result.containsKey("code")) {
            Integer code = result.get("code") == null ? 4600 : Integer.parseInt(result.get("code").toString());
            return BaseResult.ofFail(code, String.valueOf(result.get("message")));
        }
        return BaseResult.ofSuccess(result);
    }

    private Long currentTenantId() {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null || user.getTenantId() == null) {
            throw new IllegalStateException("无法确定当前所属企业，请重新从 ERP 进入");
        }
        return user.getTenantId();
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        return Long.parseLong(value.toString().trim());
    }
}
