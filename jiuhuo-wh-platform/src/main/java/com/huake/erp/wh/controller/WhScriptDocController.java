package com.huake.erp.wh.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhScriptDoc;
import com.huake.erp.wh.service.WhScriptDocService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * 话术文档 Controller
 * <p>
 * 电销团队话术沉淀：按场景分类，通话过程中可快捷查看。
 *
 * @author mcf
 * @since 2026-12-10
 */
@RestController
@RequestMapping("/wh/script")
@Api(tags = "外呼-话术文档")
public class WhScriptDocController {

    @Resource
    private WhScriptDocService whScriptDocService;

    @PostMapping("/page")
    @ApiOperation("话术文档分页列表")
    public BaseResult<Page<WhScriptDoc>> page(@RequestBody Map<String, Object> params) {
        return whScriptDocService.page(params);
    }

    @PostMapping("/save")
    @ApiOperation("新增/编辑话术文档")
    public BaseResult<WhScriptDoc> save(@RequestBody WhScriptDoc doc) {
        return whScriptDocService.save(doc);
    }

    @GetMapping("/detail/{id}")
    @ApiOperation("话术详情（含正文）")
    public BaseResult<WhScriptDoc> detail(@PathVariable Long id) {
        return whScriptDocService.detail(id);
    }

    @PostMapping("/copy/{id}")
    @ApiOperation("复制话术为新草稿")
    public BaseResult<WhScriptDoc> copy(@PathVariable Long id) {
        return whScriptDocService.copy(id);
    }

    @PostMapping("/delete/{id}")
    @ApiOperation("删除话术")
    public BaseResult<Integer> delete(@PathVariable Long id) {
        return whScriptDocService.delete(id);
    }

    @GetMapping("/scenes")
    @ApiOperation("适用场景候选")
    public BaseResult<List<String>> scenes() {
        return BaseResult.ofSuccess(whScriptDocService.scenes());
    }
}
