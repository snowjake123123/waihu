package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * ERP 档案写回审计
 *
 * <p>{@code payload_hash} 唯一键保证「同一份内容不重复写」，内容变化才会二次写回。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Data
@TableName("wh_erp_writeback_log")
@ApiModel("ERP 档案写回审计")
public class WhErpWritebackLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @ApiModelProperty(value = "主键id")
    private Long id;

    @ApiModelProperty(value = "通话记录id")
    @TableField(value = "call_record_id")
    private Long callRecordId;

    @ApiModelProperty(value = "写回对象：CUSTOMER/SUPPLIER/LOGISTICS/OTHER（历史 CARRIER/DEALINGS 读取兼容）")
    @TableField(value = "target_type")
    private String targetType;

    @ApiModelProperty(value = "档案id")
    @TableField(value = "target_id")
    private Long targetId;

    @ApiModelProperty(value = "实际写回的字段JSON")
    @TableField(value = "payload_json")
    private String payloadJson;

    @ApiModelProperty(value = "字段指纹")
    @TableField(value = "payload_hash")
    private String payloadHash;

    @ApiModelProperty(value = "SUCCESS/FAILED")
    @TableField(value = "result")
    private String result;

    @ApiModelProperty(value = "ERP 返回信息")
    @TableField(value = "response_msg")
    private String responseMsg;

    @ApiModelProperty(value = "手动写回人，自动为空")
    @TableField(value = "operator_id")
    private Long operatorId;

    @ApiModelProperty(value = "创建时间")
    @TableField(value = "create_time")
    private Date createTime;

    @ApiModelProperty(value = "租户id")
    @TableField(value = "tenant_id")
    private Long tenantId;
}
