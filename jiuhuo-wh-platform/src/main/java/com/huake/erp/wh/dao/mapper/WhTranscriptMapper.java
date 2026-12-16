package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhTranscript;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface WhTranscriptMapper extends BaseMapper<WhTranscript> {

    /**
     * 重转写前物理清理已软删的占位记录。
     *
     * <p>唯一键包含 delete_flag，若不清理，反复“软删 + 重新转写”会在同一
     * (tenant_id, call_record_id, delete_flag=1) 上冲突。</p>
     *
     * @param tenantId 租户
     * @param callRecordId 通话记录 id
     * @return 删除行数
     */
    @Delete("DELETE FROM wh_transcript WHERE tenant_id = #{tenantId} "
            + "AND call_record_id = #{callRecordId} AND delete_flag = 1")
    int deleteSoftDeleted(@Param("tenantId") Long tenantId, @Param("callRecordId") Long callRecordId);

    /**
     * 批量软删通话前，物理清理这些通话已存在的软删转写行。
     *
     * <p>唯一键包含 delete_flag，活跃行(df=0)与软删行(df=1)并存时，
     * 直接把活跃行改成 df=1 会撞唯一键，必须先移除旧的 df=1 行。</p>
     *
     * @param callRecordIds 通话记录 id 列表
     * @return 删除行数
     */
    @Delete("<script>DELETE FROM wh_transcript WHERE delete_flag = 1 AND call_record_id IN "
            + "<foreach collection='callRecordIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int deleteSoftDeletedByCallRecordIds(@Param("callRecordIds") List<Long> callRecordIds);

    /**
     * 幂等插入转写占位记录。
     *
     * <p>依赖唯一键 {@code uk_wh_transcript_tenant_call (tenant_id, call_record_id, delete_flag)}，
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
