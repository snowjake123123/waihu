package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.entity.WhPostcallTask;
import com.huake.erp.wh.service.WhPostcallService;
import com.huake.erp.wh.vo.req.WhPostcallPageReqVo;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 通话后处理流水线接口（状态查询、手动重试/跳过、运维队列与配置）。
 *
 * <p>权限码 {@code menu.workbench.record} / {@code menu.platform.postcall}
 * 由前端菜单与按钮控制，后端按登录态收敛租户与数据域。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh")
@Api(tags = "外呼-通话后处理")
public class WhPostcallController {

    @Resource
    private WhPostcallService whPostcallService;

    @GetMapping("/record/{id}/postcall")
    @ApiOperation("单通话后处理状态（三阶段 + 时间线）")
    public BaseResult<Map<String, Object>> status(@PathVariable Long id) {
        Map<String, Object> data = whPostcallService.status(id);
        if (data == null) {
            return BaseResult.ofFail(4600, "通话记录不存在");
        }
        return BaseResult.ofSuccess(data);
    }

    @PostMapping("/record/postcall/batch")
    @ApiOperation("批量后处理状态（列表页防 N+1）")
    public BaseResult<Map<Long, Map<String, Object>>> batch(@RequestBody Map<String, Object> body) {
        List<Long> recordIds = new ArrayList<>();
        Object raw = body == null ? null : body.get("recordIds");
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                Long value = toLong(item);
                if (value != null) {
                    recordIds.add(value);
                }
            }
        }
        return BaseResult.ofSuccess(whPostcallService.batchStatus(recordIds));
    }

    @PostMapping("/record/{id}/postcall/retry")
    @ApiOperation("重试指定后处理阶段")
    public BaseResult<Map<String, Object>> retry(@PathVariable Long id,
                                                 @RequestBody(required = false) Map<String, Object> body) {
        String stage = body == null || body.get("stage") == null ? null : body.get("stage").toString();
        Map<String, Object> result = whPostcallService.retry(id, stage, currentUserId());
        return wrap(result);
    }

    @PostMapping("/record/{id}/postcall/skip")
    @ApiOperation("跳过指定后处理阶段（原因必填）")
    public BaseResult<Map<String, Object>> skip(@PathVariable Long id,
                                                @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        String stage = params.get("stage") == null ? null : params.get("stage").toString();
        String reason = params.get("reason") == null ? null : params.get("reason").toString();
        Map<String, Object> result = whPostcallService.skip(id, stage, reason, currentUserId());
        return wrap(result);
    }

    @PostMapping("/platform/postcall/page")
    @ApiOperation("后处理运维队列（按阶段/状态/错误码筛选）")
    public BaseResult<Map<String, Object>> page(@RequestBody(required = false) WhPostcallPageReqVo reqVo) {
        return BaseResult.ofSuccess(whPostcallService.page(reqVo));
    }

    @GetMapping("/platform/postcall/statistics")
    @ApiOperation("后处理成功率/平均耗时/失败 TOP 错误码")
    public BaseResult<Map<String, Object>> statistics() {
        return BaseResult.ofSuccess(whPostcallService.statistics());
    }

    @PostMapping("/platform/postcall/retry/batch")
    @ApiOperation("批量重试（最多 500 条）")
    public BaseResult<Map<String, Object>> batchRetry(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        List<Long> taskIds = new ArrayList<>();
        Object ids = params.get("taskIds");
        if (ids instanceof List && !((List<?>) ids).isEmpty()) {
            for (Object item : (List<?>) ids) {
                Long taskId = toLong(item);
                if (taskId != null) {
                    taskIds.add(taskId);
                }
            }
        }
        int success = 0;
        List<Map<String, Object>> failures = new ArrayList<>();
        if (!taskIds.isEmpty()) {
            for (Long taskId : taskIds) {
                Map<String, Object> result = whPostcallService.retryByTaskId(taskId, currentUserId());
                if (result != null && !result.containsKey("code")) {
                    success++;
                } else {
                    failures.add(result);
                }
            }
            return retrySummary(taskIds.size(), success, failures);
        }
        WhPostcallPageReqVo query = new WhPostcallPageReqVo();
        query.setStage(params.get("stage") == null ? null : params.get("stage").toString());
        query.setStatus(params.get("status") == null ? "FAILED" : params.get("status").toString());
        query.setErrorCode(params.get("errorCode") == null ? null : params.get("errorCode").toString());
        query.setTenantId(toLong(params.get("tenantId")));
        query.setPageNum(1);
        query.setPageSize(500);
        Object list = whPostcallService.page(query).get("list");
        int total = 0;
        if (list instanceof List) {
            for (Object row : (List<?>) list) {
                Map<?, ?> map = (Map<?, ?>) row;
                Long taskId = toLong(map.get("taskId"));
                if (taskId == null) {
                    continue;
                }
                total++;
                Map<String, Object> result = whPostcallService.retryByTaskId(taskId, currentUserId());
                if (result != null && !result.containsKey("code")) {
                    success++;
                } else {
                    failures.add(result);
                }
            }
        }
        return retrySummary(total, success, failures);
    }

    private BaseResult<Map<String, Object>> retrySummary(int total, int success, List<Map<String, Object>> failures) {
        Map<String, Object> result = new HashMap<>(4);
        result.put("total", total);
        result.put("success", success);
        result.put("failures", failures);
        return BaseResult.ofSuccess(result);
    }

    @GetMapping("/platform/postcall/config")
    @ApiOperation("读取后处理开关与参数")
    public BaseResult<Map<String, Object>> config() {
        return BaseResult.ofSuccess(whPostcallService.config());
    }

    @PostMapping("/platform/postcall/config")
    @ApiOperation("写入后处理开关与参数")
    public BaseResult<Map<String, Object>> saveConfig(@RequestBody Map<String, Object> body) {
        whPostcallService.saveConfig(body);
        return BaseResult.ofSuccess(whPostcallService.config());
    }

    /**
     * 服务层用 code 字段表达业务错误（4901/4902/4903），这里转成 BaseResult 失败。
     */
    private BaseResult<Map<String, Object>> wrap(Map<String, Object> result) {
        if (result != null && result.containsKey("code")) {
            Integer code = toInt(result.get("code"));
            return BaseResult.ofFail(code == null ? 4600 : code, String.valueOf(result.get("message")));
        }
        return BaseResult.ofSuccess(result);
    }

    private Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long currentUserId() {
        try {
            SecurityUserInfo user = SecurityUtil.getUser();
            return user == null ? null : user.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
