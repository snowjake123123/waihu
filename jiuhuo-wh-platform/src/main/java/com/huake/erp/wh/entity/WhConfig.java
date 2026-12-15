package com.huake.erp.wh.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.annotations.ApiModel;
import lombok.Data;
import java.util.Date;

/**
 * 系统配置
 * @author mcf
 */
@Data
@TableName("wh_config")
@ApiModel("系统配置")
public class WhConfig {
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String configKey;
    private String configValue;
    private Long tenantId;
    private Long updatedBy;
    private Date updatedTime;
}
