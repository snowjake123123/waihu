package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhCallTaskCustomer;
import com.huake.erp.wh.service.WhCallTaskService;
import com.huake.erp.wh.service.WhTaskDispatchService;
import com.huake.erp.wh.service.WhTaskImportService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 外呼任务 Controller
 * @author mcf
 */
@RestController
@RequestMapping("/wh/task")
@Api(tags = "外呼-外呼任务")
public class WhCallTaskController {

    @Resource
    private WhCallTaskService whCallTaskService;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private WhTaskImportService whTaskImportService;

    @Resource
    private WhTaskDispatchService whTaskDispatchService;

    @PostMapping("/pause/{id}")
    @ApiOperation("暂停任务")
    public BaseResult<Map<String, Object>> pause(@PathVariable Long id,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        String reason = body == null || body.get("reason") == null ? null : body.get("reason").toString();
        return whCallTaskService.pause(id, reason);
    }

    @PostMapping("/resume/{id}")
    @ApiOperation("继续任务")
    public BaseResult<Map<String, Object>> resume(@PathVariable Long id) {
        return whCallTaskService.resume(id);
    }

    @PostMapping("/assign")
    @ApiOperation("批量分配名单")
    public BaseResult<Map<String, Object>> assign(@RequestBody Map<String, Object> body) {
        return whTaskDispatchService.assign(body);
    }

    @PostMapping("/assign/preview")
    @ApiOperation("预览分配结果")
    public BaseResult<Map<String, Object>> assignPreview(@RequestBody Map<String, Object> body) {
        return whTaskDispatchService.preview(body);
    }

    @PostMapping("/pick")
    @ApiOperation("坐席领取下一条名单")
    public BaseResult<Map<String, Object>> pick(@RequestBody(required = false) Map<String, Object> body) {
        return whTaskDispatchService.pick(body);
    }

    @PostMapping("/{id}/assign/reset")
    @ApiOperation("回收未拨打名单")
    public BaseResult<Integer> resetAssign(@PathVariable Long id) {
        return whTaskDispatchService.resetAssign(id);
    }

    @PostMapping("/{id}/retry")
    @ApiOperation("手动重试")
    public BaseResult<Map<String, Object>> retry(@PathVariable Long id,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        return whTaskDispatchService.retry(id, body);
    }

    @PostMapping("/{id}/retry/policy")
    @ApiOperation("修改重试策略")
    public BaseResult<WhCallTask> retryPolicy(@PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        return whTaskDispatchService.updateRetryPolicy(id, body);
    }

    @GetMapping("/{id}/progress")
    @ApiOperation("任务实时进度")
    public BaseResult<Map<String, Object>> progress(@PathVariable Long id) {
        return whCallTaskService.progress(id);
    }

    @PostMapping("/progress/batch")
    @ApiOperation("任务批量进度")
    public BaseResult<Map<String, Object>> progressBatch(@RequestBody Map<String, Object> body) {
        Object raw = body == null ? null : body.get("taskIds");
        List<Long> taskIds = new java.util.ArrayList<>();
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                if (item != null) {
                    taskIds.add(Long.parseLong(item.toString()));
                }
            }
        }
        return whCallTaskService.progressBatch(taskIds);
    }

    @GetMapping("/{id}/progress/trend")
    @ApiOperation("任务进度趋势")
    public BaseResult<List<com.huake.erp.wh.entity.WhTaskProgressSnapshot>> progressTrend(
            @PathVariable Long id,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return whCallTaskService.progressTrend(id, limit);
    }

    @PostMapping("/page")
    @ApiOperation("外呼任务分页列表")
    public BaseResult<Page<WhCallTask>> page(@RequestBody Map<String, Object> params) {
        return whCallTaskService.page(params);
    }

    @PostMapping("/create")
    @ApiOperation("创建外呼任务")
    public BaseResult<WhCallTask> create(@RequestBody Map<String, Object> body) {
        WhCallTask task = new WhCallTask();
        task.setTaskName((String) body.get("taskName"));
        task.setSourceType((String) body.get("sourceType"));
        task.setOwnerUserId(body.get("ownerUserId") != null ? Long.parseLong(body.get("ownerUserId").toString()) : null);
        task.setOwnerUserName((String) body.get("ownerUserName"));
        task.setOwnerOrgId(body.get("ownerOrgId") != null ? Long.parseLong(body.get("ownerOrgId").toString()) : null);
        task.setRemark((String) body.get("remark"));
        task.setPlanTime(parseDate(body.get("planTime")));
        task.setRemoveRestricted(parseSwitch(body.get("removeRestricted"), 1));
        task.setDedupeByPhone(parseSwitch(body.get("dedupeByPhone"), 1));
        // 名单 JSON 反序列化：不能直接强转 List，否则 foreach 时必然 ClassCastException
        List<WhCallTaskCustomer> customers = null;
        Object rawCustomers = body.get("customers");
        if (rawCustomers instanceof List && !((List<?>) rawCustomers).isEmpty()) {
            customers = objectMapper.convertValue(rawCustomers, new TypeReference<List<WhCallTaskCustomer>>() {
            });
        }
        return whCallTaskService.create(task, customers);
    }

    @PostMapping("/update")
    @ApiOperation("编辑外呼任务")
    public BaseResult<WhCallTask> update(@RequestBody Map<String, Object> body) {
        Object idRaw = body.get("id");
        if (idRaw == null) {
            return BaseResult.ofFail(4600, "任务 ID 不能为空");
        }
        WhCallTask task = new WhCallTask();
        task.setId(Long.parseLong(idRaw.toString()));
        task.setTaskName((String) body.get("taskName"));
        task.setSourceType((String) body.get("sourceType"));
        task.setOwnerUserId(body.get("ownerUserId") != null ? Long.parseLong(body.get("ownerUserId").toString()) : null);
        task.setOwnerUserName((String) body.get("ownerUserName"));
        task.setOwnerOrgId(body.get("ownerOrgId") != null ? Long.parseLong(body.get("ownerOrgId").toString()) : null);
        task.setRemark((String) body.get("remark"));
        task.setPlanTime(parseDate(body.get("planTime")));
        task.setRemoveRestricted(parseSwitch(body.get("removeRestricted"), null));
        task.setDedupeByPhone(parseSwitch(body.get("dedupeByPhone"), null));
        List<WhCallTaskCustomer> customers = null;
        Object rawCustomers = body.get("customers");
        if (rawCustomers instanceof List && !((List<?>) rawCustomers).isEmpty()) {
            customers = objectMapper.convertValue(rawCustomers, new TypeReference<List<WhCallTaskCustomer>>() {
            });
        }
        return whCallTaskService.update(task, customers);
    }

    /**
     * 解析前端传来的日期：支持 yyyy-MM-dd 与 yyyy-MM-ddTHH:mm:ss。
     *
     * @param raw 原始值
     * @return 日期，解析失败返回 null
     */
    private Date parseDate(Object raw) {
        if (raw == null || !StringUtils.hasText(raw.toString())) {
            return null;
        }
        String text = raw.toString().trim();
        try {
            if (text.length() >= 19) {
                return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss").parse(text.substring(0, 19));
            }
            return new SimpleDateFormat("yyyy-MM-dd").parse(text);
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * 解析名单处理开关（任务级配置）：支持 true/false、1/0。
     *
     * @param raw        原始值
     * @param defaultVal 缺省值，新增传 1（默认开启），编辑传 null（不覆盖已有值）
     * @return 1 / 0 / null
     */
    private Integer parseSwitch(Object raw, Integer defaultVal) {
        if (raw == null || !StringUtils.hasText(raw.toString())) {
            return defaultVal;
        }
        String text = raw.toString().trim();
        if ("true".equalsIgnoreCase(text) || "1".equals(text)) {
            return 1;
        }
        if ("false".equalsIgnoreCase(text) || "0".equals(text)) {
            return 0;
        }
        return defaultVal;
    }

    @GetMapping("/detail/{id}")
    @ApiOperation("任务详情")
    public BaseResult<WhCallTask> detail(@PathVariable Long id) {
        return whCallTaskService.detail(id);
    }

    @GetMapping("/{id}/customers")
    @ApiOperation("任务名单明细")
    public BaseResult<List<WhCallTaskCustomer>> customers(@PathVariable Long id) {
        return whCallTaskService.taskCustomers(id);
    }

    @PostMapping("/close/{id}")
    @ApiOperation("关闭任务")
    public BaseResult<Integer> close(@PathVariable Long id) {
        return whCallTaskService.close(id);
    }

    @PostMapping("/reopen/{id}")
    @ApiOperation("重新打开任务")
    public BaseResult<Integer> reopen(@PathVariable Long id) {
        return whCallTaskService.reopen(id);
    }

    @PostMapping("/delete/{id}")
    @ApiOperation("删除任务")
    public BaseResult<Integer> delete(@PathVariable Long id) {
        return whCallTaskService.delete(id);
    }

    /**
     * 批量导入预览：解析文件 + 号码校验 + 受限剔除 + 按号码去重，结果由前端确认后再并入名单
     *
     * @param file             上传的 xlsx / xls / csv / txt
     * @param removeRestricted 自动剔除命中「受限电话」的号码
     * @param dedupeByPhone    按号码去重，保留最新联系人
     */
    @PostMapping("/import/preview")
    @ApiOperation("任务名单批量导入预览")
    public BaseResult<Map<String, Object>> importPreview(@RequestPart("file") MultipartFile file,
                                                         @RequestParam(value = "removeRestricted", defaultValue = "true") boolean removeRestricted,
                                                         @RequestParam(value = "dedupeByPhone", defaultValue = "true") boolean dedupeByPhone) {
        return BaseResult.ofSuccess(whTaskImportService.preview(file, removeRestricted, dedupeByPhone));
    }

    @GetMapping("/import/template")
    @ApiOperation("下载名单导入模板")
    public void importTemplate(HttpServletResponse response) {
        byte[] bytes = whTaskImportService.template();
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=wh-task-import-template.xlsx");
        try {
            response.getOutputStream().write(bytes);
            response.getOutputStream().flush();
        } catch (IOException e) {
            throw new IllegalStateException("模板下载失败：" + e.getMessage());
        }
    }
}
