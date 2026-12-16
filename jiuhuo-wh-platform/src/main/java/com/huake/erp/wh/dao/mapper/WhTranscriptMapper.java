package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhTranscript;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WhTranscriptMapper extends BaseMapper<WhTranscript> {

    /**
     * 幂等插入转写占位记录。
     *
     * <p>依赖唯一键 {@code uk_wh_transcript_tenant_call (tenant_id, call_record_id)}，
     * 并发回调时由数据库保证只落一条，避免重复 PENDING 记录。</p>
     *
     * @param tenantId 租户
     * @param callRecordId 通话记录 id
     * @return 影响行数
     */
    @Insert("INSERT INTO wh_transcript (call_record_id, tenant_id, status, retry_count, last_error, delete_flag, create_time, update_time) "
            + "VALUES (#{callRecordId}, #{tenantId}, 'PENDING', 0, '', 0, NOW(), NOW()) "
            + "ON DUPLICATE KEY UPDATE update_time = NOW()")
    int upsertPending(@Param("tenantId") Long tenantId, @Param("callRecordId") Long callRecordId);
}
