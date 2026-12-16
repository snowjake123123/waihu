package com.huake.erp.wh.controller;

import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.service.WhLineHealthService;
import com.huake.erp.wh.service.WhLineService;
import com.huake.erp.wh.service.WhLineSettings;
import com.huake.erp.wh.service.WhLineSwitchService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台运营端-线路管理。
 *
 * <p>路径统一 {@code /wh/platform/line/**}，由 {@code WhAdminInterceptor} 做平台管理员校验。
 * 权限码 {@code menu.platform.line} / {@code btn.platform.line.*} 由前端菜单与按钮控制。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Api(tags = "外呼平台-线路管理")
@RestController
@RequestMapping("/wh/platform/line")
public class WhPlatformLineController {

    @Resource
    private WhLineService whLineService;

    @Resource
    private WhLineHealthService whLineHealthService;

    @Resource
    private WhLineSwitchService whLineSwitchService;

    @Resource
    private WhLineSettings whLineSettings;

    /**
     * 线路下拉与枚举。
     */
    @GetMapping("/options")
    @ApiOperation("线路管理下拉选项")
    public BaseResult<Map<String, Object>> options() {
        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, Object>> lineTypes = new ArrayList<>();
        lineTypes.add(option("CLOUD_API", "云 API"));
        lineTypes.add(option("SIP_TRUNK", "SIP 中继"));
        lineTypes.add(option("GATEWAY", "自建网关"));
        result.put("lineTypes", lineTypes);

        List<Map<String, Object>> providers = new ArrayList<>();
        providers.add(option("TENCENT_TCCC", "腾讯云 TCCC"));
        providers.add(option("ALI_CCC", "阿里云 CCC"));
        providers.add(option("GENERIC_HTTP", "通用 HTTP"));
        result.put("providers", providers);

        List<Map<String, Object>> states = new ArrayList<>();
        states.add(option("HEALTHY", "健康"));
        states.add(option("DEGRADED", "降级"));
        states.add(option("OFFLINE", "离线"));
        states.add(option("UNKNOWN", "未探测"));
        states.add(option("RECOVERING", "恢复中"));
        result.put("states", states);

        List<Map<String, Object>> bindTypes = new ArrayList<>();
        bindTypes.add(option("SEAT", "坐席"));
        bindTypes.add(option("TASK", "任务"));
        bindTypes.add(option("ORG", "组织"));
        result.put("bindTypes", bindTypes);

        result.put("routingEnabled", whLineSettings.routingEnabled(null));
        result.put("billingStep", whLineSettings.billingStep());
        result.put("probeEnabled", whLineSettings.probeEnabled());
        result.put("probeIntervalSec", whLineSettings.probeIntervalSec());
        result.put("testCallEnabled", whLineSettings.testCallEnabled());
        return BaseResult.ofSuccess(result);
    }

    /**
     * 线路分页。
     */
    @PostMapping("/page")
    @ApiOperation("线路分页")
    public BaseResult<Map<String, Object>> page(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.page(params));
    }

    /**
     * 线路详情。
     */
    @GetMapping("/{id}")
    @ApiOperation("线路详情")
    public BaseResult<Map<String, Object>> detail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whLineService.detail(id));
    }

    /**
     * 新增线路。
     */
    @PostMapping("/save")
    @ApiOperation("新增线路")
    public BaseResult<Map<String, Object>> save(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.save(body, false));
    }

    /**
     * 修改线路。
     */
    @PostMapping("/update")
    @ApiOperation("修改线路")
    public BaseResult<Map<String, Object>> update(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.save(body, true));
    }

    /**
     * 启用/停用线路。
     */
    @PostMapping("/status")
    @ApiOperation("启用/停用线路")
    public BaseResult<Map<String, Object>> status(@RequestBody Map<String, Object> body) {
        Long id = toLong(body == null ? null : body.get("id"));
        Integer status = body == null || body.get("status") == null ? 1
                : Integer.parseInt(body.get("status").toString());
        return BaseResult.ofSuccess(whLineService.status(id, status));
    }

    /**
     * 逻辑删除线路。
     */
    @PostMapping("/delete")
    @ApiOperation("删除线路")
    public BaseResult<Void> delete(@RequestBody Map<String, Object> body) {
        whLineService.delete(toLong(body == null ? null : body.get("id")));
        return BaseResult.ofSuccess();
    }

    /**
     * 号码分页。
     */
    @PostMapping("/number/page")
    @ApiOperation("号码分页")
    public BaseResult<Map<String, Object>> numberPage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.numberPage(params));
    }

    /**
     * 批量新增号码。
     */
    @PostMapping("/number/save")
    @ApiOperation("新增号码")
    public BaseResult<Map<String, Object>> numberSave(@RequestBody Map<String, Object> body) {
        int count = whLineService.saveNumbers(body);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("count", count);
        return BaseResult.ofSuccess(data);
    }

    /**
     * 删除号码。
     */
    @PostMapping("/number/delete")
    @ApiOperation("删除号码")
    public BaseResult<Void> numberDelete(@RequestBody Map<String, Object> body) {
        whLineService.deleteNumber(toLong(body == null ? null : body.get("id")));
        return BaseResult.ofSuccess();
    }

    /**
     * 主备组分页。
     */
    @PostMapping("/group/page")
    @ApiOperation("主备组分页")
    public BaseResult<Map<String, Object>> groupPage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.groupPage(params));
    }

    /**
     * 新增/修改主备组。
     */
    @PostMapping("/group/save")
    @ApiOperation("保存主备组")
    public BaseResult<Map<String, Object>> groupSave(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.saveGroup(body));
    }

    /**
     * 删除主备组。
     */
    @PostMapping("/group/delete")
    @ApiOperation("删除主备组")
    public BaseResult<Void> groupDelete(@RequestBody Map<String, Object> body) {
        whLineService.deleteGroup(toLong(body == null ? null : body.get("id")));
        return BaseResult.ofSuccess();
    }

    /**
     * 修改组策略。
     */
    @PostMapping("/group/mode")
    @ApiOperation("修改主备组策略")
    public BaseResult<Map<String, Object>> groupMode(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.updateGroupMode(body));
    }

    /**
     * 手动/批量拨测。
     */
    @PostMapping("/probe")
    @ApiOperation("线路拨测")
    public BaseResult<Map<String, Object>> probe(@RequestBody Map<String, Object> body) {
        List<Long> lineIds = new ArrayList<>();
        Object raw = body == null ? null : body.get("lineIds");
        if (raw instanceof List) {
            for (Object item : (List<?>) raw) {
                Long id = toLong(item);
                if (id != null) {
                    lineIds.add(id);
                }
            }
        }
        Long single = toLong(body == null ? null : body.get("lineId"));
        if (lineIds.isEmpty() && single != null) {
            lineIds.add(single);
        }
        if (lineIds.isEmpty()) {
            return BaseResult.ofFail(400, "请选择至少一条线路");
        }
        String probeType = body.get("probeType") == null ? "TCP" : body.get("probeType").toString();
        String testPhone = body.get("testPhone") == null ? null : body.get("testPhone").toString();
        SecurityUserInfo user = currentUser();
        List<Map<String, Object>> results = whLineHealthService.probeBatch(lineIds, probeType, "MANUAL",
                user == null ? null : user.getUserId(), user == null ? null : user.getRealName(), testPhone);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("results", results);
        return BaseResult.ofSuccess(data);
    }

    /**
     * 拨测历史。
     */
    @PostMapping("/probe/page")
    @ApiOperation("拨测历史")
    public BaseResult<Map<String, Object>> probePage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.probePage(params));
    }

    /**
     * 巡检配置（只读，修改走系统配置）。
     */
    @GetMapping("/probe/config")
    @ApiOperation("巡检配置")
    public BaseResult<Map<String, Object>> probeConfig() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("enabled", whLineSettings.probeEnabled());
        data.put("intervalSec", whLineSettings.probeIntervalSec());
        data.put("testCallEnabled", whLineSettings.testCallEnabled());
        data.put("billingStep", whLineSettings.billingStep());
        return BaseResult.ofSuccess(data);
    }

    /**
     * 单线路健康详情。
     */
    @GetMapping("/health")
    @ApiOperation("线路健康详情")
    public BaseResult<Map<String, Object>> health(@RequestParam Long lineId) {
        return BaseResult.ofSuccess(whLineService.healthDetail(lineId));
    }

    /**
     * 健康总览。
     */
    @PostMapping("/health/page")
    @ApiOperation("健康总览")
    public BaseResult<Map<String, Object>> healthPage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.healthPage(params));
    }

    /**
     * 手动切换主线路。
     */
    @PostMapping("/switch")
    @ApiOperation("主备切换")
    public BaseResult<Map<String, Object>> switchLine(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whLineSwitchService.manualSwitch(
                toLong(body == null ? null : body.get("groupId")),
                toLong(body == null ? null : body.get("toLineId")),
                body == null ? null : text(body.get("reason")),
                user == null ? null : user.getUserId(),
                user == null ? null : user.getRealName()));
    }

    /**
     * 手动回切。
     */
    @PostMapping("/failback")
    @ApiOperation("主备回切")
    public BaseResult<Map<String, Object>> failback(@RequestBody Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        return BaseResult.ofSuccess(whLineSwitchService.failback(
                toLong(body == null ? null : body.get("groupId")),
                body == null ? null : text(body.get("reason")),
                user == null ? null : user.getUserId(),
                user == null ? null : user.getRealName()));
    }

    /**
     * 绑定关系分页。
     */
    @PostMapping("/bind/page")
    @ApiOperation("绑定关系分页")
    public BaseResult<Map<String, Object>> bindPage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.bindPage(params));
    }

    /**
     * 新增绑定。
     */
    @PostMapping("/bind")
    @ApiOperation("新增线路绑定")
    public BaseResult<Map<String, Object>> bind(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.saveBind(body));
    }

    /**
     * 解绑。
     */
    @PostMapping("/bind/delete")
    @ApiOperation("解绑")
    public BaseResult<Void> bindDelete(@RequestBody Map<String, Object> body) {
        whLineService.deleteBind(toLong(body == null ? null : body.get("id")));
        return BaseResult.ofSuccess();
    }

    /**
     * 线路费率分页。
     */
    @PostMapping("/rate/page")
    @ApiOperation("线路费率分页")
    public BaseResult<Map<String, Object>> ratePage(@RequestBody(required = false) Map<String, Object> params) {
        return BaseResult.ofSuccess(whLineService.ratePage(params));
    }

    /**
     * 新增/修改线路费率。
     */
    @PostMapping("/rate/save")
    @ApiOperation("保存线路费率")
    public BaseResult<Map<String, Object>> rateSave(@RequestBody Map<String, Object> body) {
        return BaseResult.ofSuccess(whLineService.saveRate(body));
    }

    /**
     * 删除线路费率。
     */
    @PostMapping("/rate/delete")
    @ApiOperation("删除线路费率")
    public BaseResult<Void> rateDelete(@RequestBody Map<String, Object> body) {
        whLineService.deleteRate(toLong(body == null ? null : body.get("id")));
        return BaseResult.ofSuccess();
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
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

    private String text(Object value) {
        return value == null ? null : value.toString();
    }

    private Map<String, Object> option(String value, String label) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }
}
