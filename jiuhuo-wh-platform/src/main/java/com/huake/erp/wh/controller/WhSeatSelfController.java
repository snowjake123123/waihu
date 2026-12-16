package com.huake.erp.wh.controller;

import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.service.WhSeatService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 坐席本人状态接口：上线/小休/下线、心跳、查询本人状态
 * <p>
 * 仅校验登录态与本人身份，不要求管理端权限。
 *
 * @author mcf
 * @since 2026-12-16
 */
@RestController
@RequestMapping("/wh/seat/self")
@Api(tags = "外呼-坐席本人状态")
public class WhSeatSelfController {

    @Resource
    private WhSeatService whSeatService;

    @PostMapping("/state")
    @ApiOperation("切换本人状态")
    public BaseResult<Map<String, Object>> changeState(@RequestBody Map<String, Object> body) {
        String state = body == null || body.get("state") == null ? null : body.get("state").toString();
        String breakReason = body == null || body.get("breakReason") == null
                ? null : body.get("breakReason").toString();
        return whSeatService.changeState(state, breakReason, null, "SEAT", null);
    }

    @PostMapping("/heartbeat")
    @ApiOperation("坐席心跳")
    public BaseResult<Map<String, Object>> heartbeat(@RequestBody(required = false) Map<String, Object> body) {
        return whSeatService.heartbeat(body);
    }

    @GetMapping("/state")
    @ApiOperation("本人当前状态与今日工时")
    public BaseResult<Map<String, Object>> selfState() {
        return whSeatService.selfState();
    }
}
