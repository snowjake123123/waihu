package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhFollowupLogMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhFollowupLog;
import com.huake.erp.wh.service.WhCallRecordService;
import com.huake.erp.wh.support.WhRecordingStore;
import com.huake.erp.wh.vo.req.WhCallRecordPageReqVo;
import com.huake.erp.wh.vo.resp.WhCallRecordDetailRespVo;
import com.huake.erp.wh.vo.resp.WhCallRecordPageRespVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 外呼通话记录 Controller
 * 覆盖需求 F4（录音与转写）、F5（日小结与自动跟进）、F6（通话记录台账）、F8（未建档识别与认领）
 *
 * @author mcf
 * @since 2026-11-13
 */
@RestController
@RequestMapping("/wh/record")
@Api(tags = "外呼-通话记录")
public class WhCallRecordController {

    @Resource
    private WhCallRecordService whCallRecordService;

    @Resource
    private WhFollowupLogMapper whFollowupLogMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhRecordingStore whRecordingStore;

    /**
     * 该通话已经写入的跟进流水
     * <p>
     * 「写入跟进」的落点是外呼平台的 wh_followup_log（不写回 ERP 客户档案），
     * 详情页据此展示「写到哪里、什么时间、谁写的、成功与否」，避免误解。
     */
    @GetMapping("/{id}/followups")
    @ApiOperation("通话已写入的跟进流水")
    public BaseResult<List<WhFollowupLog>> followups(@PathVariable Long id) {
        LambdaQueryWrapper<WhFollowupLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhFollowupLog::getCallRecordId, id)
                .eq(WhFollowupLog::getDeleteFlag, 0)
                .orderByDesc(WhFollowupLog::getCreateTime);
        return BaseResult.ofSuccess(whFollowupLogMapper.selectList(wrapper));
    }

    @PostMapping("/page")
    @ApiOperation("通话记录分页列表")
    public BaseResult<Page<WhCallRecordPageRespVo>> page(@RequestBody WhCallRecordPageReqVo reqVo) {
        return whCallRecordService.page(reqVo);
    }

    @PostMapping("/delete")
    @ApiOperation("批量删除通话记录（软删除，按数据权限过滤，进行中的通话跳过）")
    public BaseResult<Map<String, Object>> delete(@RequestBody Map<String, Object> body) {
        return whCallRecordService.batchDelete(parseIds(body == null ? null : body.get("ids")));
    }

    /**
     * ids 兼容数组、数字、字符串三种传参（雪花 id 用字符串传递避免前端精度丢失）
     */
    private List<Long> parseIds(Object raw) {
        List<Long> ids = new ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item == null) {
                    continue;
                }
                if (item instanceof Number) {
                    ids.add(((Number) item).longValue());
                    continue;
                }
                String text = String.valueOf(item).trim();
                if (!text.isEmpty()) {
                    try {
                        ids.add(Long.valueOf(text));
                    } catch (NumberFormatException e) {
                        // 非法 id 直接忽略，避免整批失败
                    }
                }
            }
        }
        return ids;
    }

    @GetMapping("/detail/{id}")
    @ApiOperation("通话记录详情")
    public BaseResult<WhCallRecordDetailRespVo> detail(@PathVariable Long id) {
        return whCallRecordService.detail(id);
    }

    @GetMapping("/{id}/recording")
    @ApiOperation("录音播放地址（含过期校验）")
    public BaseResult<Map<String, Object>> recording(@PathVariable Long id) {
        return whCallRecordService.recording(id);
    }

    @GetMapping("/{id}/transcript")
    @ApiOperation("转写全文（分说话人）")
    public BaseResult<Map<String, Object>> transcript(@PathVariable Long id) {
        return whCallRecordService.transcript(id);
    }

    @PostMapping("/{id}/recording/upload")
    @ApiOperation("导入通话录音（保存后自动识别成转写稿）")
    public BaseResult<Map<String, Object>> uploadRecording(@PathVariable Long id,
                                                           @RequestParam("file") MultipartFile file) {
        return whCallRecordService.importRecording(id, file);
    }

    @GetMapping("/{id}/recording/audio")
    @ApiOperation("播放导入的录音（登录态校验，支持 Range 拖动）")
    public void recordingAudio(@PathVariable Long id, HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        WhCallRecord record = whCallRecordMapper.selectById(id);
        if (record == null || !whRecordingStore.isLocal(record.getRecordingUrl())) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "录音不存在");
            return;
        }
        String key = whRecordingStore.keyOf(record.getRecordingUrl());
        byte[] audio;
        try {
            audio = whRecordingStore.read(key);
        } catch (Exception e) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "录音文件不存在");
            return;
        }
        response.setContentType(whRecordingStore.mimeType(key));
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Cache-Control", "private, max-age=3600");
        long total = audio.length;
        String range = request.getHeader("Range");
        if (range != null && range.startsWith("bytes=")) {
            // 只处理单段 Range，够浏览器音频拖动进度
            String spec = range.substring("bytes=".length()).split(",")[0].trim();
            long start = 0;
            long end = total - 1;
            int dash = spec.indexOf('-');
            try {
                if (dash > 0) {
                    start = Long.parseLong(spec.substring(0, dash));
                }
                if (dash >= 0 && dash < spec.length() - 1) {
                    end = Long.parseLong(spec.substring(dash + 1));
                }
            } catch (NumberFormatException ignored) {
                start = 0;
                end = total - 1;
            }
            if (start < 0) {
                start = 0;
            }
            if (end >= total) {
                end = total - 1;
            }
            if (start > end) {
                response.setStatus(HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE);
                response.setHeader("Content-Range", "bytes */" + total);
                return;
            }
            long length = end - start + 1;
            response.setStatus(HttpServletResponse.SC_PARTIAL_CONTENT);
            response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + total);
            response.setContentLengthLong(length);
            try (OutputStream out = response.getOutputStream()) {
                out.write(audio, (int) start, (int) length);
                out.flush();
            }
            return;
        }
        response.setContentLengthLong(total);
        try (OutputStream out = response.getOutputStream()) {
            out.write(audio);
            out.flush();
        }
    }

    @PostMapping("/{id}/transcript/retry")
    @ApiOperation("重新识别已有录音")
    public BaseResult<Map<String, Object>> retryTranscript(@PathVariable Long id) {
        return whCallRecordService.retryTranscript(id);
    }

    @PostMapping("/{id}/summary/generate")
    @ApiOperation("生成跟进小结")
    public BaseResult<Map<String, Object>> generateSummary(@PathVariable Long id) {
        return whCallRecordService.generateSummary(id);
    }

    @PostMapping("/{id}/summary/writeFollowUp")
    @ApiOperation("以电话跟进方式写入档案跟进记录")
    public BaseResult<Map<String, Object>> writeFollowUp(@PathVariable Long id) {
        return whCallRecordService.writeFollowUp(id);
    }

    @PostMapping("/{id}/recognize")
    @ApiOperation("未建档号码识别（提取公司名称与身份线索）")
    public BaseResult<Map<String, Object>> recognize(@PathVariable Long id) {
        return whCallRecordService.recognize(id);
    }

    @PostMapping("/{id}/claim")
    @ApiOperation("认领通话并补挂到目标档案")
    public BaseResult<Map<String, Object>> claim(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return whCallRecordService.claim(id, body);
    }

    @PostMapping("/{id}/ignoreClaim")
    @ApiOperation("暂不建档")
    public BaseResult<Map<String, Object>> ignoreClaim(@PathVariable Long id) {
        return whCallRecordService.ignoreClaim(id);
    }

    @GetMapping("/{id}/retention")
    @ApiOperation("录音与转写保存期信息")
    public BaseResult<Map<String, Object>> retention(@PathVariable Long id) {
        return whCallRecordService.retention(id);
    }

    @PostMapping("/{id}/retention/set")
    @ApiOperation("设置本通话的录音/转写保存期档位（录音 3/6/12，转写 3/6/12/72）")
    public BaseResult<Map<String, Object>> setRetention(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return whCallRecordService.setRetention(id, body);
    }

    @PostMapping("/byArchive")
    @ApiOperation("按档案维度回溯该档案的全部通话")
    public BaseResult<Map<String, Object>> byArchive(@RequestBody Map<String, Object> body) {
        return whCallRecordService.byArchive(body);
    }

    @GetMapping("/{id}/followupDraft")
    @ApiOperation("跟进草稿（供档案以电话跟进方式调取时自动填充）")
    public BaseResult<Map<String, Object>> followupDraft(@PathVariable Long id) {
        return whCallRecordService.followupDraft(id);
    }

    @GetMapping("/pendingArchive")
    @ApiOperation("待建档清单（未匹配档案且未认领的通话）")
    public BaseResult<List<Map<String, Object>>> pendingArchive() {
        return whCallRecordService.pendingArchive();
    }

    @PostMapping("/purgeExpired")
    @ApiOperation("清理已过期录音（按保存期规则，到期自动清理）")
    public BaseResult<Map<String, Object>> purgeExpired() {
        return whCallRecordService.purgeExpired();
    }

    @PostMapping("/export")
    @ApiOperation("导出通话记录 CSV")
    public void export(@RequestBody WhCallRecordPageReqVo reqVo, HttpServletResponse response) throws IOException {
        BaseResult<List<Map<String, Object>>> result = whCallRecordService.exportList(reqVo);
        List<Map<String, Object>> rows = result.getData() == null ? java.util.Collections.emptyList() : result.getData();

        StringBuilder sb = new StringBuilder();
        if (!rows.isEmpty()) {
            sb.append(String.join(",", rows.get(0).keySet())).append("\r\n");
            for (Map<String, Object> row : rows) {
                int i = 0;
                for (Object value : row.values()) {
                    sb.append(csvCell(value));
                    if (++i < row.size()) {
                        sb.append(",");
                    }
                }
                sb.append("\r\n");
            }
        } else {
            sb.append("通话时间,通话编号,主叫人,被叫号码\r\n");
        }

        String fileName = URLEncoder.encode("外呼通话记录.csv", StandardCharsets.UTF_8.name()).replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + fileName);
        // 加 UTF-8 BOM（必须是 3 字节 EF BB BF），Excel 才能正确识别中文
        // 注意：OutputStream.write(int) 只写低 8 位，os.write('\uFEFF') 会退化成单字节 0xFF
        try (OutputStream os = response.getOutputStream()) {
            os.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            os.write(sb.toString().getBytes(StandardCharsets.UTF_8));
            os.flush();
        }
    }

    /**
     * CSV 单元格序列化。
     * Excel / WPS 打开 CSV 时，会把以 = + - @ 开头的单元格当公式求值
     * （例如号码 "+86-13232232322" 会被算成 -13232232236），
     * 这里统一前置一个制表符，强制按文本展示。
     */
    private String csvCell(Object value) {
        String cell = value == null ? "" : String.valueOf(value);
        if (!cell.isEmpty() && "=+-@".indexOf(cell.charAt(0)) >= 0) {
            cell = "\t" + cell;
        }
        return "\"" + cell.replace("\"", "\"\"") + "\"";
    }
}
