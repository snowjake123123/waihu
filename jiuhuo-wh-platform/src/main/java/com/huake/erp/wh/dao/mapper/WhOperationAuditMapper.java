package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhOperationAudit;
import org.apache.ibatis.annotations.Mapper;

/**
 * 外呼操作审计日志 Mapper
 *
 * @author mcf
 * @since 2026-11-14
 */
@Mapper
public interface WhOperationAuditMapper extends BaseMapper<WhOperationAudit> {
}
