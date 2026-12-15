package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.wh.vo.req.WhPhoneAuthPageReqVo;
import com.huake.erp.wh.vo.req.WhPhoneAuthSaveReqVo;
import com.huake.erp.wh.vo.resp.WhPhoneAuthPageRespVo;

import java.util.Map;

/**
 * 外呼电话授权 Service
 *
 * @author mcf
 * @since 2026-11-13
 */
public interface WhPhoneAuthService {

    /**
     * 分页查询电话授权列表
     */
    BaseResult<Page<WhPhoneAuthPageRespVo>> page(WhPhoneAuthPageReqVo reqVo);

    /**
     * 保存（新增/编辑）电话授权
     */
    BaseResult<Integer> save(WhPhoneAuthSaveReqVo reqVo);

    /**
     * 修改授权状态（启用/停用）
     */
    BaseResult<Integer> toggleStatus(Long id, Integer status);

    /**
     * 删除授权
     */
    BaseResult<Integer> delete(Long id);

    /**
     * 坐席配额使用情况（上限 / 已授权 / 剩余）
     *
     * @param tenantId 租户id，留空取当前登录租户
     * @param orgId    组织id，0 表示租户级
     */
    Map<String, Object> quota(Long tenantId, Long orgId);

    /**
     * 指定应用下的坐席配额使用情况
     * <p>
     * 企业端「按应用给学生分配坐席」的口径：上限取该应用的 seatQuota，
     * 已用按绑定了该应用的启用授权人数统计（与组织无关，组织只做分组展示）。
     *
     * @param tenantId 租户id
     * @param appId    应用id，为空时退化为租户/组织口径
     * @param orgId    组织id，仅用于回显
     */
    Map<String, Object> quota(Long tenantId, Long orgId, Long appId);

    /**
     * 该租户各应用的坐席配额与占用情况（企业端坐席页顶部展示）
     *
     * @param tenantId 租户id，留空取当前登录租户
     * @return 每个应用一条：应用名 / 总额 / 已用 / 剩余 / 按组织分布
     */
    java.util.List<Map<String, Object>> appQuotas(Long tenantId);
}
