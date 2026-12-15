package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhScriptDoc;

import java.util.List;
import java.util.Map;

/**
 * 话术文档 Service
 *
 * @author mcf
 * @since 2026-12-10
 */
public interface WhScriptDocService {

    /**
     * 分页查询
     *
     * @param params keyword / scene / status / pageNum / pageSize
     */
    BaseResult<Page<WhScriptDoc>> page(Map<String, Object> params);

    /**
     * 新增或编辑话术（编辑内容时自动升次版本号）
     *
     * @param doc 话术
     */
    BaseResult<WhScriptDoc> save(WhScriptDoc doc);

    /**
     * 详情
     *
     * @param id 主键
     */
    BaseResult<WhScriptDoc> detail(Long id);

    /**
     * 复制为新草稿
     *
     * @param id 源话术
     */
    BaseResult<WhScriptDoc> copy(Long id);

    /**
     * 逻辑删除
     *
     * @param id 主键
     */
    BaseResult<Integer> delete(Long id);

    /**
     * 适用场景候选：固定场景 + 存量话术里出现过的自定义场景
     */
    List<String> scenes();
}
