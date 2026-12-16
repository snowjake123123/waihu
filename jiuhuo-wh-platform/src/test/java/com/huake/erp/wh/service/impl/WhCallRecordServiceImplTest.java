package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.ai.WhAsrClient;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhTranscript;
import com.huake.erp.wh.service.WhAiAnalysisService;
import com.huake.erp.wh.service.support.WhDataScopeService;
import com.huake.erp.wh.support.WhRecordingStore;
import com.huake.erp.wh.vo.req.WhCallRecordPageReqVo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 通话记录分页回归测试：读路径不允许触发写操作
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhCallRecordServiceImplTest {

    @Mock
    private WhCallRecordMapper whCallRecordMapper;

    @Mock
    private WhTranscriptMapper whTranscriptMapper;

    @Mock
    private WhFollowupLogMapper whFollowupLogMapper;

    @Mock
    private WhConfigMapper whConfigMapper;

    @Mock
    private WhOperationAuditMapper whOperationAuditMapper;

    @Mock
    private WhAiAnalysisService whAiAnalysisService;

    @Mock
    private WhRecordingStore whRecordingStore;

    @Mock
    private WhAsrClient whAsrClient;

    @Mock
    private WhDataScopeService whDataScopeService;

    @InjectMocks
    private WhCallRecordServiceImpl whCallRecordService;

    @BeforeAll
    static void initTableInfo() {
        // 纯单元测试没有 MyBatis 启动流程，手工初始化 Lambda Wrapper 需要的表元数据
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhCallRecord.class);
        TableInfoHelper.initTableInfo(assistant, WhTranscript.class);
    }

    @Test
    @DisplayName("分页查询只读，不再顺带收口僵尸通话")
    void pageQueryDoesNotWrite() {
        Page<WhCallRecord> emptyPage = new Page<>(1, 10, 0);
        doReturn(emptyPage).when(whCallRecordMapper).selectPage(any(), any());

        WhCallRecordPageReqVo reqVo = new WhCallRecordPageReqVo();
        reqVo.setPageNum(1);
        reqVo.setPageSize(10);
        assertTrue(whCallRecordService.page(reqVo).isSuccess());

        verify(whCallRecordMapper).selectPage(any(), any());
        verify(whCallRecordMapper, never()).selectList(any());
        verify(whCallRecordMapper, never()).updateById(any(WhCallRecord.class));
        verify(whCallRecordMapper, never()).update(any(), any());
        // 列表查询必须经过统一数据权限收敛
        verify(whDataScopeService).applyCallRecordScope(any());
    }

    @Test
    @DisplayName("详情越权：数据范围外的通话按不存在返回 404")
    void detailOutOfScopeReturns404() {
        WhCallRecord record = new WhCallRecord();
        record.setId(9L);
        record.setDeleteFlag(0);
        record.setCallerUserId(2L);
        when(whCallRecordMapper.selectById(9L)).thenReturn(record);
        when(whDataScopeService.canViewCallRecord(record)).thenReturn(false);

        BaseResult<?> result = whCallRecordService.detail(9L);

        assertEquals(404, result.getCode());
    }

    @Test
    @DisplayName("详情在数据范围内：正常返回")
    void detailInScopeReturnsRecord() {
        WhCallRecord record = new WhCallRecord();
        record.setId(9L);
        record.setDeleteFlag(0);
        record.setCallerUserId(2L);
        when(whCallRecordMapper.selectById(9L)).thenReturn(record);
        when(whDataScopeService.canViewCallRecord(record)).thenReturn(true);

        BaseResult<?> result = whCallRecordService.detail(9L);

        assertTrue(result.isSuccess());
    }

    @Test
    @DisplayName("批量软删前先物理清理旧软删转写，避免唯一键冲突")
    void batchDeletePurgesSoftDeletedTranscriptsFirst() {
        WhCallRecord record = new WhCallRecord();
        record.setId(501L);
        record.setTenantId(10L);
        record.setStatus("CONNECTED");
        record.setDeleteFlag(0);
        when(whCallRecordMapper.selectList(any())).thenReturn(Collections.singletonList(record));
        when(whCallRecordMapper.update(any(), any())).thenReturn(1);
        when(whTranscriptMapper.deleteSoftDeletedByCallRecordIds(anyList())).thenReturn(1);
        when(whTranscriptMapper.update(any(), any())).thenReturn(1);

        BaseResult<Map<String, Object>> result = whCallRecordService.batchDelete(Collections.singletonList(501L));

        assertTrue(result.isSuccess());
        InOrder order = inOrder(whTranscriptMapper);
        order.verify(whTranscriptMapper).deleteSoftDeletedByCallRecordIds(anyList());
        order.verify(whTranscriptMapper).update(any(), any());
        verify(whCallRecordMapper).update(any(), any());
    }
}
