package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.wh.ai.WhAsrClient;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhTranscriptMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.service.WhAiAnalysisService;
import com.huake.erp.wh.support.WhRecordingStore;
import com.huake.erp.wh.vo.req.WhCallRecordPageReqVo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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

    @InjectMocks
    private WhCallRecordServiceImpl whCallRecordService;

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
    }
}
