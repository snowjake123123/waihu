package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhErpWritebackLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface WhErpWritebackLogMapper extends BaseMapper<WhErpWritebackLog> {

    /**
     * 按内容指纹查写回记录，用于判定是否重复写回。
     */
    @Select("SELECT * FROM wh_erp_writeback_log "
            + "WHERE tenant_id = #{tenantId} AND call_record_id = #{callRecordId} AND payload_hash = #{payloadHash} LIMIT 1")
    WhErpWritebackLog selectByHash(@Param("tenantId") Long tenantId,
                                   @Param("callRecordId") Long callRecordId,
                                   @Param("payloadHash") String payloadHash);

    /**
     * 写回结果落库：同一指纹重复执行时更新结果，不新增行。
     */
    @Insert("INSERT INTO wh_erp_writeback_log "
            + "(id, call_record_id, target_type, target_id, payload_json, payload_hash, result, response_msg, operator_id, create_time, tenant_id) "
            + "VALUES (#{id}, #{callRecordId}, #{targetType}, #{targetId}, #{payloadJson}, #{payloadHash}, #{result}, #{responseMsg}, #{operatorId}, NOW(), #{tenantId}) "
            + "ON DUPLICATE KEY UPDATE result = VALUES(result), response_msg = VALUES(response_msg)")
    int upsertResult(WhErpWritebackLog log);
}
