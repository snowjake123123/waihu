package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.entity.WhRestrictedPhone;

import java.util.Map;

/**
 * 受限电话（黑名单）Service
 *
 * @author mcf
 * @since 2026-12-10
 */
public interface WhRestrictedPhoneService {

    /**
     * 分页查询（号码已脱敏，明文不外发）
     *
     * @param params keyword / status / pageNum / pageSize
     */
    BaseResult<Page<WhRestrictedPhone>> page(Map<String, Object> params);

    /**
     * 新增或编辑受限号码
     *
     * @param req 号码、公司、联系人、原因、来源
     */
    BaseResult<WhRestrictedPhone> save(WhRestrictedPhone req);

    /**
     * 解除受限（保留台账，写解除人/时间/说明）
     *
     * @param id     记录 ID
     * @param remark 解除说明
     */
    BaseResult<Integer> release(Long id, String remark);

    /**
     * 当前外呼策略
     *
     * @return strategy（WARN/BLOCK）+ label + 说明
     */
    Map<String, Object> strategyInfo();

    /**
     * 保存外呼策略
     *
     * @param strategy WARN / BLOCK
     * @return 保存后的策略信息
     */
    BaseResult<Map<String, Object>> saveStrategy(String strategy);

    /**
     * 按号码查生效中的受限记录
     *
     * @param phone 标准化号码
     * @return 命中记录，未命中返回 null
     */
    WhRestrictedPhone findActiveByPhone(String phone);

    /**
     * 当前租户生效中的受限号码，key 为后 8 位
     * <p>批量导入一次性取出，避免逐个号码查库</p>
     */
    Map<String, WhRestrictedPhone> activeBySuffix();
}
