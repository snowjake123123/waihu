package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.vo.req.WhCallRecordPageReqVo;
import com.huake.erp.wh.vo.resp.WhCallRecordDetailRespVo;
import com.huake.erp.wh.vo.resp.WhCallRecordPageRespVo;

import java.util.List;
import java.util.Map;

/**
 * 外呼通话记录 Service
 *
 * @author mcf
 * @since 2026-11-13
 */
public interface WhCallRecordService {

    /**
     * 分页查询通话记录
     */
    BaseResult<Page<WhCallRecordPageRespVo>> page(WhCallRecordPageReqVo reqVo);

    /**
     * 批量删除通话记录（软删除）
     * <p>
     * 只删当前账号数据范围内可见的记录；进行中的通话（DIALING）跳过不删，
     * 同时把该通话的转写记录一起置为删除，避免详情仍能读到。
     *
     * @param ids 通话记录id集合
     */
    BaseResult<Map<String, Object>> batchDelete(List<Long> ids);

    /**
     * 查询通话记录详情
     */
    BaseResult<WhCallRecordDetailRespVo> detail(Long id);

    /**
     * 获取录音播放地址（含过期校验）
     * 对应需求 F4 / F6：录音在线试听，保存期内可听，过期显示已过期
     */
    BaseResult<Map<String, Object>> recording(Long id);

    /**
     * 手工导入通话录音：落盘后异步识别成转写稿
     * <p>
     * 线路侧没有回传录音（或本地已有音频需补录）时，由坐席直接上传音频文件，
     * 录音保存在平台侧，识别结果写回 wh_transcript 与通话记录的转写全文。
     *
     * @param id   通话记录id
     * @param file 音频文件（mp3/wav/m4a/amr/aac/ogg/flac）
     */
    BaseResult<Map<String, Object>> importRecording(Long id, org.springframework.web.multipart.MultipartFile file);

    /**
     * 重新识别已有录音（识别失败或文本需要刷新时使用）
     */
    BaseResult<Map<String, Object>> retryTranscript(Long id);

    /**
     * 获取转写全文（分说话人展示）
     * 对应需求 F4 / F6
     */
    BaseResult<Map<String, Object>> transcript(Long id);

    /**
     * 生成跟进小结
     * 对应需求 F5：通话结束自动生成小结
     */
    BaseResult<Map<String, Object>> generateSummary(Long id);

    /**
     * 将小结以「电话」跟进方式写入对应档案跟进记录
     * 对应需求 F5：自动跟进
     */
    BaseResult<Map<String, Object>> writeFollowUp(Long id);

    /**
     * 未建档号码识别
     * 对应需求 F8：自动从通话内容提取公司名称与身份线索
     */
    BaseResult<Map<String, Object>> recognize(Long id);

    /**
     * 认领通话到目标档案
     * 对应需求 F8 / 归属判定：档案外拨打＝弱关联（可认领）
     */
    BaseResult<Map<String, Object>> claim(Long id, Map<String, Object> body);

    /**
     * 暂不建档
     */
    BaseResult<Map<String, Object>> ignoreClaim(Long id);

    /**
     * 保存期信息（录音/转写剩余天数）
     * 对应需求五：存储与留存规则
     */
    BaseResult<Map<String, Object>> retention(Long id);

    /**
     * 设置本通话的录音/转写保存期档位
     * 对应需求 4.2：录音 3/6/12 个月、转写 3/6/12/72 个月可选
     */
    BaseResult<Map<String, Object>> setRetention(Long id, Map<String, Object> body);

    /**
     * 按档案维度回溯全部通话
     * 对应需求五：通过通话 ID 与档案双向关联，可按档案维度回溯全部通话
     */
    BaseResult<Map<String, Object>> byArchive(Map<String, Object> body);

    /**
     * 跟进草稿（供档案「以电话跟进方式调取」时自动填充文本框）
     * 对应需求六：自动填充
     */
    BaseResult<Map<String, Object>> followupDraft(Long id);

    /**
     * 待建档清单（未匹配档案且未认领的通话）
     * 对应需求 F8：提示新建档案 / 暂不建档
     */
    BaseResult<List<Map<String, Object>>> pendingArchive();

    /**
     * 清理已过期录音
     * 对应需求五：到期自动清理
     */
    BaseResult<Map<String, Object>> purgeExpired();

    /**
     * 导出通话记录（返回扁平数据，由 Controller 输出 CSV）
     * 对应需求 4.2：支持导出
     */
    BaseResult<List<Map<String, Object>>> exportList(WhCallRecordPageReqVo reqVo);
}
