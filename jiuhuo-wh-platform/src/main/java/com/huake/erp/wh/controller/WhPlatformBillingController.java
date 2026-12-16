package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.entity.WhRecharge;
import com.huake.erp.wh.entity.WhReconcileResult;
import com.huake.erp.wh.service.WhAccountService;
import com.huake.erp.wh.service.WhBillService;
import com.huake.erp.wh.service.WhInvoiceApplyService;
import com.huake.erp.wh.vo.resp.WhPlatformBillDetailRespVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Date;
import java.util.Map;

/**
 * 平台运营端账单与资金接口：充值管理、账单出账/作废/毛利、开票审核、对账。
 *
 * <p>成本与毛利只在本控制器（平台端）返回，企业端 DTO 不包含这些字段。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh/platform")
@Api(tags = "外呼平台-账单资金运营")
public class WhPlatformBillingController {

    @Resource
    private WhAccountService whAccountService;

    @Resource
    private WhBillService whBillService;

    @Resource
    private WhInvoiceApplyService whInvoiceApplyService;

    // ==================== 充值 ====================

    @PostMapping("/recharge/page")
    @ApiOperation("充值流水分页")
    public BaseResult<Map<String, Object>> rechargePage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whAccountService.rechargePage(null, body));
    }

    @PostMapping("/recharge/save")
    @ApiOperation("登记充值（默认待确认）")
    public BaseResult<WhRecharge> rechargeSave(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whAccountService.register(body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/recharge/confirm")
    @ApiOperation("确认到账（幂等：同一支付单号只上账一次）")
    public BaseResult<Map<String, Object>> rechargeConfirm(@RequestBody Map<String, Object> body) {
        Long id = toLong(body == null ? null : body.get("id"));
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whAccountService.confirm(id, body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/recharge/cancel")
    @ApiOperation("撤销未到账充值单")
    public BaseResult<Map<String, Object>> rechargeCancel(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whAccountService.cancel(toLong(body == null ? null : body.get("id")),
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/recharge/refund")
    @ApiOperation("充值退款（生成反向流水）")
    public BaseResult<Map<String, Object>> rechargeRefund(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whAccountService.refund(toLong(body == null ? null : body.get("id")), body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    // ==================== 账户与账单 ====================

    @GetMapping("/account/{tenantId}")
    @ApiOperation("运营视角账户详情")
    public BaseResult<Map<String, Object>> account(@PathVariable Long tenantId) {
        return BaseResult.ofSuccess(whAccountService.accountOverview(tenantId));
    }

    @GetMapping("/invoice/{id}")
    @ApiOperation("账单详情（含成本与毛利）")
    public BaseResult<WhPlatformBillDetailRespVo> invoiceDetail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whBillService.platformDetail(id));
    }

    @PostMapping("/invoice/recalculate/{id}")
    @ApiOperation("重算草稿账单")
    public BaseResult<Map<String, Object>> invoiceRecalculate(@PathVariable Long id) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whBillService.recalculate(id,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/invoice/{id}/void")
    @ApiOperation("作废账单（不物理删除）")
    public BaseResult<Map<String, Object>> invoiceVoid(@PathVariable Long id) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whBillService.voidBill(id,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @GetMapping("/invoice/{id}/profit")
    @ApiOperation("成本与毛利（平台专用）")
    public BaseResult<WhPlatformBillDetailRespVo> invoiceProfit(@PathVariable Long id) {
        return BaseResult.ofSuccess(whBillService.platformDetail(id));
    }

    // ==================== 开票 ====================

    @PostMapping("/invoice/apply/page")
    @ApiOperation("开票申请管理")
    public BaseResult<Map<String, Object>> invoiceApplyPage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whInvoiceApplyService.page(null, body));
    }

    @PostMapping("/invoice/apply/audit")
    @ApiOperation("开票申请审核通过/驳回")
    public BaseResult<Map<String, Object>> invoiceApplyAudit(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whInvoiceApplyService.audit(toLong(body == null ? null : body.get("id")), body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/invoice/apply/issue")
    @ApiOperation("登记已开票")
    public BaseResult<Map<String, Object>> invoiceApplyIssue(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whInvoiceApplyService.issue(toLong(body == null ? null : body.get("id")), body,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    // ==================== 对账 ====================

    @PostMapping("/reconcile/run")
    @ApiOperation("触发对账（四表勾稽）")
    public BaseResult<Map<String, Object>> reconcileRun(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? new java.util.HashMap<>() : body;
        String period = params.get("period") == null ? null : params.get("period").toString();
        Date date = params.get("date") == null ? null : new Date();
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whBillService.reconcile(period, date,
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName()));
    }

    @PostMapping("/reconcile/page")
    @ApiOperation("对账结果列表")
    public BaseResult<Map<String, Object>> reconcilePage(@RequestBody(required = false) Map<String, Object> body) {
        return BaseResult.ofSuccess(whBillService.reconcilePage(body));
    }

    @GetMapping("/reconcile/{id}")
    @ApiOperation("对账差异明细")
    public BaseResult<WhReconcileResult> reconcileDetail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whBillService.reconcileDetail(id));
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
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
