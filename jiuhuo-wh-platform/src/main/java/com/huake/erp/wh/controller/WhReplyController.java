package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhReplyTaskMapper;
import com.huake.erp.wh.entity.WhReplyTask;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;

import javax.annotation.Resource;
import java.util.Map;

/**
 * 企微回复 Controller
 * @author mcf
 */
@RestController
@RequestMapping("/wh/reply")
@Api(tags = "外呼-企微回复")
public class WhReplyController {

    @Resource
    private WhReplyTaskMapper whReplyTaskMapper;

    @PostMapping("/page")
    @ApiOperation("回复任务分页列表")
    public BaseResult<Page<WhReplyTask>> page(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhReplyTask> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhReplyTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhReplyTask::getDeleteFlag, 0);
        if (params.get("status") != null && StringUtils.hasText(params.get("status").toString())) {
            wrapper.eq(WhReplyTask::getStatus, params.get("status"));
        }
        wrapper.orderByDesc(WhReplyTask::getCreateTime);
        return BaseResult.ofSuccess(whReplyTaskMapper.selectPage(page, wrapper));
    }

    @GetMapping("/{id}")
    @ApiOperation("回复任务详情")
    public BaseResult<WhReplyTask> detail(@PathVariable Long id) {
        return BaseResult.ofSuccess(whReplyTaskMapper.selectById(id));
    }

    @PostMapping("/send/{id}")
    @ApiOperation("确认发送回复")
    public BaseResult<WhReplyTask> send(@PathVariable Long id) {
        WhReplyTask task = whReplyTaskMapper.selectById(id);
        task.setStatus("SENT");
        task.setMsgId("mock-msg-" + System.currentTimeMillis());
        whReplyTaskMapper.updateById(task);
        return BaseResult.ofSuccess(task);
    }
}
