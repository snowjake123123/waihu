package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.dao.mapper.WhKnowledgeDocMapper;
import com.huake.erp.wh.dao.mapper.WhRequirementMapper;
import com.huake.erp.wh.entity.WhKnowledgeDoc;
import com.huake.erp.wh.entity.WhRequirement;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;

import javax.annotation.Resource;
import java.util.Date;
import java.util.Map;

/**
 * 研发需求池 Controller
 * @author mcf
 */
@RestController
@RequestMapping("/wh/requirement")
@Api(tags = "外呼-研发需求池")
public class WhRequirementController {

    @Resource
    private WhRequirementMapper whRequirementMapper;
    @Resource
    private WhKnowledgeDocMapper whKnowledgeDocMapper;

    @PostMapping("/page")
    @ApiOperation("需求分页列表")
    public BaseResult<Page<WhRequirement>> page(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhRequirement> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhRequirement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhRequirement::getDeleteFlag, 0);
        if (hasText(params.get("status"))) {
            wrapper.eq(WhRequirement::getStatus, params.get("status"));
        }
        if (hasText(params.get("priority"))) {
            wrapper.eq(WhRequirement::getPriority, params.get("priority"));
        }
        wrapper.orderByDesc(WhRequirement::getCreateTime);
        return BaseResult.ofSuccess(whRequirementMapper.selectPage(page, wrapper));
    }

    /**
     * 前端下拉清空时会传空串，不能当成过滤条件，否则查询结果恒为空
     */
    private boolean hasText(Object value) {
        return value != null && StringUtils.hasText(value.toString());
    }

    @PostMapping("/create")
    @ApiOperation("创建需求")
    public BaseResult<WhRequirement> create(@RequestBody WhRequirement requirement) {
        if (!StringUtils.hasText(requirement.getTitle())) {
            return BaseResult.ofFail(4600, "需求标题不能为空");
        }
        // 防重复提交：同标题 10 分钟内已存在未删除需求时直接拒绝
        LambdaQueryWrapper<WhRequirement> dup = new LambdaQueryWrapper<>();
        dup.eq(WhRequirement::getTitle, requirement.getTitle().trim())
                .eq(WhRequirement::getDeleteFlag, 0)
                .ge(WhRequirement::getCreateTime, new Date(System.currentTimeMillis() - 10 * 60 * 1000L));
        if (whRequirementMapper.selectCount(dup) > 0) {
            return BaseResult.ofFail(4600, "相同标题的需求刚刚已提交，请勿重复提交");
        }
        requirement.setTitle(requirement.getTitle().trim());
        requirement.setReqNo("REQ" + System.currentTimeMillis());
        requirement.setStatus("PENDING");
        whRequirementMapper.insert(requirement);
        return BaseResult.ofSuccess(requirement);
    }

    @PostMapping("/updateStatus/{id}")
    @ApiOperation("更新需求状态")
    public BaseResult<Integer> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        WhRequirement req = new WhRequirement();
        req.setId(id);
        req.setStatus((String) body.get("status"));
        if (body.get("assigneeUserId") != null) {
            req.setAssigneeUserId(Long.parseLong(body.get("assigneeUserId").toString()));
        }
        if (body.get("assigneeUserName") != null) {
            req.setAssigneeUserName((String) body.get("assigneeUserName"));
        }
        return BaseResult.ofSuccess(whRequirementMapper.updateById(req));
    }

    @PostMapping("/knowledge/page")
    @ApiOperation("知识文档分页列表")
    public BaseResult<Page<WhKnowledgeDoc>> knowledgePage(@RequestBody Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        Page<WhKnowledgeDoc> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<WhKnowledgeDoc> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhKnowledgeDoc::getDeleteFlag, 0);
        wrapper.orderByDesc(WhKnowledgeDoc::getUpdateTime);
        return BaseResult.ofSuccess(whKnowledgeDocMapper.selectPage(page, wrapper));
    }

    @PostMapping("/knowledge/save")
    @ApiOperation("保存知识文档")
    public BaseResult<WhKnowledgeDoc> saveKnowledge(@RequestBody WhKnowledgeDoc doc) {
        if (doc.getId() == null) {
            doc.setVersion(1);
            whKnowledgeDocMapper.insert(doc);
        } else {
            doc.setVersion(doc.getVersion() == null ? 1 : doc.getVersion() + 1);
            whKnowledgeDocMapper.updateById(doc);
        }
        return BaseResult.ofSuccess(doc);
    }
}
