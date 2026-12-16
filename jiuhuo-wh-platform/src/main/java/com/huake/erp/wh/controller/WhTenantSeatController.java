package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkill;
import com.huake.erp.wh.service.WhSeatService;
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
import java.util.List;
import java.util.Map;

/**
 * 企业端坐席管理
 * <p>
 * 数据域由 /wh/tenant/** 拦截器锁死在本租户；坐席档案、技能组、状态看板与工时都在这里维护。
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh/tenant/seat")
@Api(tags = "外呼-企业端坐席管理")
public class WhTenantSeatController {

    @Resource
    private WhSeatService whSeatService;

    @Resource
    private ObjectMapper objectMapper;

    @PostMapping("/page")
    @ApiOperation("坐席分页")
    public BaseResult<Page<Map<String, Object>>> page(@RequestBody Map<String, Object> params) {
        return whSeatService.page(params);
    }

    @GetMapping("/{id}")
    @ApiOperation("坐席详情")
    public BaseResult<Map<String, Object>> detail(@PathVariable Long id) {
        return whSeatService.detail(id);
    }

    @PostMapping("/save")
    @ApiOperation("新增坐席")
    public BaseResult<WhSeat> save(@RequestBody Map<String, Object> body) {
        return whSeatService.save(toSeat(body), skillGroups(body));
    }

    @PostMapping("/update")
    @ApiOperation("编辑坐席")
    public BaseResult<WhSeat> update(@RequestBody Map<String, Object> body) {
        return whSeatService.update(toSeat(body), skillGroups(body));
    }

    @PostMapping("/status")
    @ApiOperation("启用/停用坐席")
    public BaseResult<Integer> status(@RequestBody Map<String, Object> body) {
        Long id = toLong(body.get("id"));
        String status = body.get("status") == null ? null : body.get("status").toString();
        return whSeatService.changeStatus(id, status);
    }

    @PostMapping("/delete")
    @ApiOperation("删除坐席")
    public BaseResult<Integer> delete(@RequestBody Map<String, Object> body) {
        return whSeatService.delete(toLong(body.get("id")));
    }

    @PostMapping("/changeNo")
    @ApiOperation("修改坐席号")
    public BaseResult<WhSeat> changeNo(@RequestBody Map<String, Object> body) {
        String seatNo = body.get("seatNo") == null ? null : body.get("seatNo").toString();
        return whSeatService.changeNo(toLong(body.get("id")), seatNo);
    }

    @PostMapping("/skill/page")
    @ApiOperation("技能组分页")
    public BaseResult<Page<WhSeatSkill>> skillPage(@RequestBody Map<String, Object> params) {
        return whSeatService.skillPage(params);
    }

    @PostMapping("/skill/save")
    @ApiOperation("新增/修改技能组")
    public BaseResult<WhSeatSkill> saveSkill(@RequestBody WhSeatSkill skill) {
        return whSeatService.saveSkill(skill);
    }

    @PostMapping("/skill/delete")
    @ApiOperation("删除技能组")
    public BaseResult<Integer> deleteSkill(@RequestBody Map<String, Object> body) {
        return whSeatService.deleteSkill(toLong(body.get("id")));
    }

    @PostMapping("/skill/bind")
    @ApiOperation("批量设置坐席技能组")
    public BaseResult<Integer> bindSkills(@RequestBody Map<String, Object> body) {
        List<Long> seatIds = new ArrayList<>();
        Object rawIds = body.get("seatIds");
        if (rawIds instanceof List) {
            for (Object item : (List<?>) rawIds) {
                Long id = toLong(item);
                if (id != null) {
                    seatIds.add(id);
                }
            }
        }
        return whSeatService.bindSkills(seatIds, skillGroups(body));
    }

    @PostMapping("/state/page")
    @ApiOperation("坐席状态看板")
    public BaseResult<Page<Map<String, Object>>> statePage(@RequestBody Map<String, Object> params) {
        return whSeatService.statePage(params);
    }

    @PostMapping("/state/force")
    @ApiOperation("班长强制下线/小休")
    public BaseResult<Integer> forceState(@RequestBody Map<String, Object> body) {
        return whSeatService.forceState(body);
    }

    @GetMapping("/statistics")
    @ApiOperation("坐席实时汇总")
    public BaseResult<Map<String, Object>> statistics() {
        return whSeatService.statistics();
    }

    @PostMapping("/worktime")
    @ApiOperation("坐席工时报表")
    public BaseResult<List<Map<String, Object>>> worktime(@RequestBody Map<String, Object> params) {
        return whSeatService.worktime(params);
    }

    private WhSeat toSeat(Map<String, Object> body) {
        return objectMapper.convertValue(body, WhSeat.class);
    }

    private List<Map<String, Object>> skillGroups(Map<String, Object> body) {
        Object raw = body.get("skillGroups");
        if (!(raw instanceof List)) {
            return null;
        }
        return objectMapper.convertValue(raw, new TypeReference<List<Map<String, Object>>>() {
        });
    }

    private static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
