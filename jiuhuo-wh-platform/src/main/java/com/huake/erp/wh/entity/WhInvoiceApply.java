package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 开票申请
 *
 * <p>一张账单可分次开票，累计开票金额不得超过该账单已支付金额；
 * 赠送金额不可开票。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName(value = "wh_invoice_apply")
@ApiModel(value = "WhInvoiceApply", description = "开票申请")
public class WhInvoiceApply {

    @ApiModelProperty(value = "主键id")
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    @ApiModelProperty(value = "申请单号")
    @TableField(value = "apply_no")
    private String applyNo;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;

    @ApiModelProperty(value = "租户名称")
    @TableField(value = "tenant_name")
    private String tenantName;

    @ApiModelProperty(value = "指定账期")
    @TableField(value = "period")
    private String period;

    @ApiModelProperty(value = "关联账单id，逗号分隔")
    @TableField(value = "bill_ids")
    private String billIds;

    @ApiModelProperty(value = "ELECTRONIC/SPECIAL/NORMAL")
    @TableField(value = "invoice_type")
    private String invoiceType;

    @ApiModelProperty(value = "COMPANY/PERSONAL")
    @TableField(value = "title_type")
    private String titleType;

    @ApiModelProperty(value = "发票抬头")
    @TableField(value = "title")
    private String title;

    @ApiModelProperty(value = "纳税人识别号")
    @TableField(value = "tax_no")
    private String taxNo;

    @ApiModelProperty(value = "开户行")
    @TableField(value = "bank_name")
    private String bankName;

    @ApiModelProperty(value = "银行账号")
    @TableField(value = "bank_account")
    private String bankAccount;

    @ApiModelProperty(value = "注册地址")
    @TableField(value = "reg_address")
    private String regAddress;

    @ApiModelProperty(value = "注册电话")
    @TableField(value = "reg_phone")
    private String regPhone;

    @ApiModelProperty(value = "电子票接收邮箱")
    @TableField(value = "receive_email")
    private String receiveEmail;

    @ApiModelProperty(value = "纸质票收件人")
    @TableField(value = "receive_name")
    private String receiveName;

    @ApiModelProperty(value = "收件人电话")
    @TableField(value = "receive_phone")
    private String receivePhone;

    @ApiModelProperty(value = "收件地址")
    @TableField(value = "receive_address")
    private String receiveAddress;

    @ApiModelProperty(value = "申请开票金额")
    @TableField(value = "amount")
    private BigDecimal amount;

    @ApiModelProperty(value = "税率%")
    @TableField(value = "tax_rate")
    private BigDecimal taxRate;

    @ApiModelProperty(value = "APPLIED/APPROVED/ISSUED/REJECTED/CANCELLED")
    @TableField(value = "status")
    private String status;

    @ApiModelProperty(value = "发票号码")
    @TableField(value = "invoice_no")
    private String invoiceNo;

    @ApiModelProperty(value = "发票代码")
    @TableField(value = "invoice_code")
    private String invoiceCode;

    @ApiModelProperty(value = "开票时间")
    @TableField(value = "issued_time")
    private Date issuedTime;

    @ApiModelProperty(value = "电子票文件/寄送凭证")
    @TableField(value = "file_url")
    private String fileUrl;

    @ApiModelProperty(value = "快递单号")
    @TableField(value = "express_no")
    private String expressNo;

    @ApiModelProperty(value = "驳回原因")
    @TableField(value = "reject_reason")
    private String rejectReason;

    @ApiModelProperty(value = "审核人")
    @TableField(value = "audit_by")
    private Long auditBy;

    @ApiModelProperty(value = "审核人姓名")
    @TableField(value = "audit_name")
    private String auditName;

    @ApiModelProperty(value = "审核时间")
    @TableField(value = "audit_time")
    private Date auditTime;

    @ApiModelProperty(value = "创建人")
    @TableField(value = "create_by")
    private Long createBy;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "更新时间")
    @TableField(value = "update_time")
    private Date updateTime;

    @ApiModelProperty(value = "删除标记：0正常 1删除")
    @TableLogic
    @TableField(value = "delete_flag")
    private Integer deleteFlag;
}
