package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhPlatformApp;
import com.huake.erp.wh.service.WhPhoneAuthService;
import com.huake.erp.wh.vo.req.WhPhoneAuthPageReqVo;
import com.huake.erp.wh.vo.req.WhPhoneAuthSaveReqVo;
import com.huake.erp.wh.vo.resp.WhPhoneAuthPageRespVo;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼电话授权 Service 实现
 * <p>
 * 授权记录按「租户 + 组织 + 员工」三级存储：租户维度决定计费归属，组织维度决定坐席配额归属。
 * 坐席上限来自「应用与坐席」里该租户/组织的 seat_quota，已授权数实时取启用中的授权记录，
 * 不再依赖人工填写的 seat_used。
 *
 * @author mcf
 * @since 2026-11-13
 */
@Service
public class WhPhoneAuthServiceImpl implements WhPhoneAuthService {

    /** 启用状态 */
    private static final int AUTH_ENABLED = 1;

    /** 租户级组织标识 */
    private static final long TENANT_LEVEL_ORG = 0L;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Override
    public BaseResult<Page<WhPhoneAuthPageRespVo>> page(WhPhoneAuthPageReqVo reqVo) {
        Long tenantId = resolveTenantId(reqVo.getTenantId());
        Long orgId = reqVo.getOrgId();
        Page<WhPhoneAuth> page = new Page<>(reqVo.getPageNum(), reqVo.getPageSize());
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0);
        // 授权表跨租户维护，租户条件由业务显式传入，未指定时回落当前登录租户
        if (tenantId != null && tenantId > 0) {
            wrapper.eq(WhPhoneAuth::getTenantId, tenantId);
        }
        if (StringUtils.hasText(reqVo.getUserName())) {
            wrapper.like(WhPhoneAuth::getUserName, reqVo.getUserName());
        }
        if (orgId != null && orgId > 0) {
            wrapper.eq(WhPhoneAuth::getOrgId, orgId);
        }
        if (reqVo.getDeptId() != null) {
            wrapper.eq(WhPhoneAuth::getDeptId, reqVo.getDeptId());
        }
        if (reqVo.getAppId() != null && reqVo.getAppId() > 0) {
            wrapper.eq(WhPhoneAuth::getAppId, reqVo.getAppId());
        }
        if (reqVo.getAuthStatus() != null) {
            wrapper.eq(WhPhoneAuth::getAuthStatus, reqVo.getAuthStatus());
        }
        wrapper.orderByDesc(WhPhoneAuth::getCreateTime);

        Page<WhPhoneAuth> resultPage = whPhoneAuthMapper.selectPage(page, wrapper);

        // 列表行需展示本月通话次数与本月话费（需求 4.1 授权列表字段）
        Map<Long, Map<String, Object>> monthStat = monthStat(tenantId);

        Page<WhPhoneAuthPageRespVo> respPage = new Page<>(resultPage.getCurrent(), resultPage.getSize(), resultPage.getTotal());
        respPage.setRecords(resultPage.getRecords().stream().map(entity -> {
            WhPhoneAuthPageRespVo vo = new WhPhoneAuthPageRespVo();
            BeanUtils.copyProperties(entity, vo);
            Map<String, Object> stat = entity.getUserId() == null ? null : monthStat.get(entity.getUserId());
            if (stat != null) {
                vo.setMonthCallCount((Integer) stat.get("callCount"));
                vo.setMonthFee((BigDecimal) stat.get("fee"));
                vo.setMonthConnectedCount((Integer) stat.get("connectedCount"));
            } else {
                vo.setMonthCallCount(0);
                vo.setMonthFee(BigDecimal.ZERO);
                vo.setMonthConnectedCount(0);
            }
            return vo;
        }).collect(java.util.stream.Collectors.toList()));

        return BaseResult.ofSuccess(respPage);
    }

    /**
     * 本月按主叫员工聚合通话次数、接通次数与话费
     * <p>
     * 管理端可能查看其他租户的授权记录，通话统计需临时放开租户拦截并按传入租户精确过滤，
     * 否则非当前租户的行会全部统计为 0。
     */
    private Map<Long, Map<String, Object>> monthStat(Long tenantId) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        Date monthStart = calendar.getTime();

        List<WhCallRecord> records;
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            LambdaQueryWrapper<WhCallRecord> cw = new LambdaQueryWrapper<>();
            cw.eq(WhCallRecord::getDeleteFlag, 0).ge(WhCallRecord::getCallTime, monthStart);
            if (tenantId != null && tenantId > 0) {
                cw.eq(WhCallRecord::getTenantId, tenantId);
            }
            records = whCallRecordMapper.selectList(cw);
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }

        Map<Long, Map<String, Object>> statMap = new HashMap<>(records.size());
        for (WhCallRecord record : records) {
            Long userId = record.getCallerUserId();
            if (userId == null) {
                continue;
            }
            Map<String, Object> item = statMap.computeIfAbsent(userId, k -> {
                Map<String, Object> m = new HashMap<>(6);
                m.put("callCount", 0);
                m.put("connectedCount", 0);
                m.put("fee", BigDecimal.ZERO);
                return m;
            });
            item.put("callCount", ((Integer) item.get("callCount")) + 1);
            if ("CONNECTED".equals(record.getStatus())) {
                item.put("connectedCount", ((Integer) item.get("connectedCount")) + 1);
            }
            BigDecimal fee = record.getFee() == null ? BigDecimal.ZERO : record.getFee();
            item.put("fee", ((BigDecimal) item.get("fee")).add(fee));
        }
        return statMap;
    }

    @Override
    public BaseResult<Integer> save(WhPhoneAuthSaveReqVo reqVo) {
        Long tenantId = resolveTenantId(reqVo.getTenantId());
        if (tenantId == null || tenantId <= 0) {
            return BaseResult.ofFail(4600, "无法确定授权所属租户，请选择租户后再保存");
        }
        Long orgId = reqVo.getOrgId() == null ? TENANT_LEVEL_ORG : reqVo.getOrgId();
        Integer authStatus = reqVo.getAuthStatus() == null ? AUTH_ENABLED : reqVo.getAuthStatus();
        Long appId = reqVo.getAppId();

        // 绑定应用时校验归属：只能使用分配给本租户的应用，并同步应用名称快照
        String appName = "";
        if (appId != null && appId > 0) {
            WhPlatformApp app = whPlatformAppMapper.selectById(appId);
            if (app == null || Integer.valueOf(1).equals(app.getDeleteFlag())) {
                return BaseResult.ofFail(4600, "所选应用不存在或已删除，请重新选择");
            }
            if (app.getTenantId() != null && !app.getTenantId().equals(tenantId)) {
                return BaseResult.ofFail(4600, "所选应用不属于当前企业，请重新选择");
            }
            appName = app.getAppName() == null ? "" : app.getAppName();
        }

        // 启用中才占用坐席：新增记录、停用转启用、或改绑到另一个应用时都要校验剩余配额
        WhPhoneAuth current = reqVo.getId() == null ? null : whPhoneAuthMapper.selectById(reqVo.getId());
        boolean appChanged = current != null && !java.util.Objects.equals(current.getAppId(), appId);
        boolean turningOn = authStatus == AUTH_ENABLED
                && (current == null || !Integer.valueOf(AUTH_ENABLED).equals(current.getAuthStatus()) || appChanged);
        if (turningOn) {
            Map<String, Object> quota = quota(tenantId, orgId, appId);
            int limit = toInt(quota.get("quota"));
            int used = toInt(quota.get("authorized"));
            // 同一租户、同一应用已占用的记录改绑时不算新增，避免"自我占满"
            if (limit > 0 && appChanged && used >= limit) {
                String scope = appId != null && appId > 0 ? "应用「" + appName + "」" : "该租户/组织";
                return BaseResult.ofFail(4600, scope + "坐席已用完（已用 " + used + " / 上限 " + limit
                        + "），请先停用其他坐席或联系平台运营调整配额");
            }
        }

        WhPhoneAuth entity = new WhPhoneAuth();
        BeanUtils.copyProperties(reqVo, entity);
        entity.setTenantId(tenantId);
        entity.setOrgId(orgId);
        entity.setOrgName(reqVo.getOrgName() == null ? "" : reqVo.getOrgName());
        entity.setAppId(appId);
        entity.setAppName(appName);
        entity.setAuthStatus(authStatus);

        if (reqVo.getId() == null) {
            // 新增：同一租户下同一员工只允许一条有效授权，已存在则直接更新，避免唯一键冲突
            LambdaQueryWrapper<WhPhoneAuth> existWrapper = new LambdaQueryWrapper<>();
            existWrapper.eq(WhPhoneAuth::getUserId, reqVo.getUserId())
                    .eq(WhPhoneAuth::getTenantId, tenantId)
                    .eq(WhPhoneAuth::getDeleteFlag, 0)
                    .last("limit 1");
            WhPhoneAuth exist = whPhoneAuthMapper.selectOne(existWrapper);
            if (exist != null) {
                entity.setId(exist.getId());
                if (entity.getAuthTime() == null) {
                    entity.setAuthTime(exist.getAuthTime());
                }
                whPhoneAuthMapper.updateById(entity);
                return BaseResult.ofSuccess(1);
            }
            entity.setAuthTime(new Date());
            entity.setMonthCallCount(0);
            entity.setMonthFee(BigDecimal.ZERO);
            whPhoneAuthMapper.insert(entity);
        } else {
            // 编辑
            whPhoneAuthMapper.updateById(entity);
        }
        return BaseResult.ofSuccess(entity.getId() == null ? 0 : 1);
    }

    @Override
    public BaseResult<Integer> toggleStatus(Long id, Integer status) {
        WhPhoneAuth current = whPhoneAuthMapper.selectById(id);
        if (current == null) {
            return BaseResult.ofFail(4600, "授权记录不存在");
        }
        // 停用转启用时占用一个新的坐席，需要复核配额
        boolean turningOn = status != null && status == AUTH_ENABLED
                && (current.getAuthStatus() == null || current.getAuthStatus() != AUTH_ENABLED);
        if (turningOn) {
            Map<String, Object> quota = quota(current.getTenantId(), current.getOrgId(), current.getAppId());
            int limit = toInt(quota.get("quota"));
            int used = toInt(quota.get("authorized"));
            if (Boolean.TRUE.equals(quota.get("bound")) && limit > 0 && used >= limit) {
                return BaseResult.ofFail(4600, "坐席配额已用完（已用 " + used + " / 上限 " + limit + "），无法启用");
            }
        }
        WhPhoneAuth entity = new WhPhoneAuth();
        entity.setId(id);
        entity.setAuthStatus(status);
        return BaseResult.ofSuccess(whPhoneAuthMapper.updateById(entity));
    }

    @Override
    public BaseResult<Integer> delete(Long id) {
        WhPhoneAuth entity = new WhPhoneAuth();
        entity.setId(id);
        entity.setDeleteFlag(1);
        return BaseResult.ofSuccess(whPhoneAuthMapper.updateById(entity));
    }

    @Override
    public Map<String, Object> quota(Long tenantId, Long orgId) {
        return quota(tenantId, orgId, null);
    }

    /**
     * 坐席配额：显式传应用时按「该应用」统计，否则沿用租户/组织口径。
     * <p>
     * 新口径（运营端按租户分配应用与坐席总数，企业端按应用占用）：
     * 上限取应用 seat_quota，已用按绑定了该应用的启用授权统计，
     * 与组织无关 —— 同一应用可以被企业内多个组织使用，只要总数不超上限。
     */
    @Override
    public Map<String, Object> quota(Long tenantId, Long orgId, Long appId) {
        Long tid = resolveTenantId(tenantId);
        Long oid = orgId == null ? TENANT_LEVEL_ORG : orgId;
        Map<String, Object> result = new LinkedHashMap<>(12);
        result.put("tenantId", tid);
        result.put("orgId", oid);

        // 显式指定应用：直接按应用口径
        if (appId != null && appId > 0) {
            WhPlatformApp bound = whPlatformAppMapper.selectById(appId);
            if (bound == null || Integer.valueOf(1).equals(bound.getDeleteFlag())) {
                result.put("bound", false);
                result.put("appId", appId);
                result.put("appName", null);
                result.put("quota", 0);
                result.put("unlimited", true);
                result.put("authorized", 0);
                result.put("disabled", 0);
                result.put("remaining", -1);
                result.put("usagePercent", 0);
                return result;
            }
            int limit = bound.getSeatQuota() == null ? 0 : bound.getSeatQuota();
            int authorized = countByApp(bound.getTenantId(), appId, AUTH_ENABLED);
            int disabled = countByApp(bound.getTenantId(), appId, 0);
            result.put("bound", true);
            result.put("appId", bound.getId());
            result.put("appName", bound.getAppName());
            result.put("quota", limit);
            result.put("unlimited", limit <= 0);
            result.put("authorized", authorized);
            result.put("disabled", disabled);
            result.put("remaining", limit > 0 ? Math.max(0, limit - authorized) : -1);
            result.put("usagePercent", limit > 0 ? (int) Math.min(100, Math.round(authorized * 100.0 / limit)) : 0);
            return result;
        }

        WhPlatformApp app = findApp(tid, oid);
        int limit = app == null || app.getSeatQuota() == null ? 0 : app.getSeatQuota();
        boolean bound = app != null;

        // 租户级请求（orgId=0）且该租户按组织分配了多个应用时，findApp 无法给出唯一应用：
        // 此时配额按该租户全部应用合计，已授权仍按整租户统计，
        // 避免企业端显示"不限"、实际却被组织级配额卡住。
        if (app == null && oid != null && oid == TENANT_LEVEL_ORG) {
            LambdaQueryWrapper<WhPlatformApp> listWrapper = new LambdaQueryWrapper<>();
            listWrapper.eq(WhPlatformApp::getDeleteFlag, 0).eq(WhPlatformApp::getTenantId, tid);
            List<WhPlatformApp> tenantApps = whPlatformAppMapper.selectList(listWrapper);
            int totalQuota = 0;
            for (WhPlatformApp item : tenantApps) {
                totalQuota += item.getSeatQuota() == null ? 0 : item.getSeatQuota();
            }
            limit = totalQuota;
            bound = !tenantApps.isEmpty();
        }

        result.put("bound", bound);
        result.put("appId", app == null ? null : app.getId());
        result.put("appName", app == null ? null : app.getAppName());
        result.put("quota", limit);
        result.put("unlimited", limit <= 0);

        // 已授权按「应用所属组织」统计：租户级应用统计整租户，组织级应用只统计该组织
        Long statOrg = app == null ? oid : (app.getOrgId() == null ? TENANT_LEVEL_ORG : app.getOrgId());
        int authorized = countByStatus(tid, statOrg, AUTH_ENABLED);
        int disabled = countByStatus(tid, statOrg, 0);
        result.put("authorized", authorized);
        result.put("disabled", disabled);
        result.put("remaining", limit > 0 ? Math.max(0, limit - authorized) : -1);
        result.put("usagePercent", limit > 0 ? (int) Math.min(100, Math.round(authorized * 100.0 / limit)) : 0);
        return result;
    }

    /**
     * 企业端坐席页：按应用汇总配额与占用，并带上组织分布
     */
    @Override
    public List<Map<String, Object>> appQuotas(Long tenantId) {
        Long tid = resolveTenantId(tenantId);
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        if (tid == null || tid <= 0) {
            return result;
        }
        LambdaQueryWrapper<WhPlatformApp> appWrapper = new LambdaQueryWrapper<>();
        appWrapper.eq(WhPlatformApp::getDeleteFlag, 0)
                .eq(WhPlatformApp::getTenantId, tid)
                .orderByAsc(WhPlatformApp::getId);
        List<WhPlatformApp> apps = whPlatformAppMapper.selectList(appWrapper);
        if (apps.isEmpty()) {
            return result;
        }

        // 该租户启用中的授权一次取出，按应用分组
        LambdaQueryWrapper<WhPhoneAuth> authWrapper = new LambdaQueryWrapper<>();
        authWrapper.eq(WhPhoneAuth::getDeleteFlag, 0)
                .eq(WhPhoneAuth::getTenantId, tid)
                .eq(WhPhoneAuth::getAuthStatus, AUTH_ENABLED);
        List<WhPhoneAuth> auths = whPhoneAuthMapper.selectList(authWrapper);

        for (WhPlatformApp app : apps) {
            int limit = app.getSeatQuota() == null ? 0 : app.getSeatQuota();
            int used = 0;
            Map<String, Map<String, Object>> orgMap = new LinkedHashMap<>();
            for (WhPhoneAuth auth : auths) {
                if (auth.getAppId() == null || !auth.getAppId().equals(app.getId())) {
                    continue;
                }
                used++;
                String orgName = StringUtils.hasText(auth.getOrgName())
                        ? auth.getOrgName()
                        : (auth.getOrgId() == null || auth.getOrgId() == 0 ? "本企业（不限组织）" : "组织 " + auth.getOrgId());
                Map<String, Object> orgItem = orgMap.computeIfAbsent(orgName, k -> {
                    Map<String, Object> m = new LinkedHashMap<>(4);
                    m.put("orgId", auth.getOrgId());
                    m.put("orgName", k);
                    m.put("used", 0);
                    return m;
                });
                orgItem.put("used", ((Number) orgItem.get("used")).intValue() + 1);
            }
            Map<String, Object> item = new LinkedHashMap<>(10);
            item.put("appId", app.getId());
            item.put("appName", app.getAppName());
            item.put("provider", app.getProvider());
            item.put("appCode", app.getAppId());
            item.put("quota", limit);
            item.put("used", used);
            item.put("remaining", limit > 0 ? Math.max(0, limit - used) : -1);
            item.put("unlimited", limit <= 0);
            item.put("usagePercent", limit > 0 ? (int) Math.min(100, Math.round(used * 100.0 / limit)) : 0);
            item.put("orgs", new java.util.ArrayList<>(orgMap.values()));
            result.add(item);
        }

        // 升级前的老授权没有 app_id：单列一项提示，避免「看起来 0 占用」与实际不符
        int unbound = 0;
        Map<String, Map<String, Object>> unboundOrgs = new LinkedHashMap<>();
        for (WhPhoneAuth auth : auths) {
            if (auth.getAppId() != null && auth.getAppId() > 0) {
                continue;
            }
            unbound++;
            String orgName = StringUtils.hasText(auth.getOrgName()) ? auth.getOrgName() : "本企业（不限组织）";
            Map<String, Object> orgItem = unboundOrgs.computeIfAbsent(orgName, k -> {
                Map<String, Object> m = new LinkedHashMap<>(4);
                m.put("orgId", auth.getOrgId());
                m.put("orgName", k);
                m.put("used", 0);
                return m;
            });
            orgItem.put("used", ((Number) orgItem.get("used")).intValue() + 1);
        }
        if (unbound > 0) {
            Map<String, Object> item = new LinkedHashMap<>(10);
            item.put("appId", null);
            item.put("appName", "未绑定应用");
            item.put("provider", null);
            item.put("appCode", null);
            item.put("quota", 0);
            item.put("used", unbound);
            item.put("remaining", -1);
            item.put("unlimited", true);
            item.put("usagePercent", 0);
            item.put("unbound", true);
            item.put("orgs", new java.util.ArrayList<>(unboundOrgs.values()));
            result.add(item);
        }
        return result;
    }

    /**
     * 统计某租户下绑定了指定应用的授权数量
     */
    private int countByApp(Long tenantId, Long appId, int authStatus) {
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0)
                .eq(WhPhoneAuth::getAuthStatus, authStatus)
                .eq(WhPhoneAuth::getAppId, appId);
        if (tenantId != null && tenantId > 0) {
            wrapper.eq(WhPhoneAuth::getTenantId, tenantId);
        }
        return Math.toIntExact(whPhoneAuthMapper.selectCount(wrapper));
    }


    /**
     * 统计指定租户/组织下某状态的授权数量
     */
    private int countByStatus(Long tenantId, Long orgId, int authStatus) {
        LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPhoneAuth::getDeleteFlag, 0).eq(WhPhoneAuth::getAuthStatus, authStatus);
        if (tenantId != null && tenantId > 0) {
            wrapper.eq(WhPhoneAuth::getTenantId, tenantId);
        }
        if (orgId != null && orgId > 0) {
            wrapper.eq(WhPhoneAuth::getOrgId, orgId);
        }
        return Math.toIntExact(whPhoneAuthMapper.selectCount(wrapper));
    }

    /**
     * 定位该租户/组织绑定的应用：组织级精确匹配 → 租户级（org_id=0）→ 该租户唯一应用
     */
    private WhPlatformApp findApp(Long tenantId, Long orgId) {
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        if (orgId != null && orgId > 0) {
            LambdaQueryWrapper<WhPlatformApp> orgWrapper = new LambdaQueryWrapper<>();
            orgWrapper.eq(WhPlatformApp::getDeleteFlag, 0)
                    .eq(WhPlatformApp::getTenantId, tenantId)
                    .eq(WhPlatformApp::getOrgId, orgId)
                    .last("limit 1");
            return whPlatformAppMapper.selectOne(orgWrapper);
        }
        LambdaQueryWrapper<WhPlatformApp> tenantWrapper = new LambdaQueryWrapper<>();
        tenantWrapper.eq(WhPlatformApp::getDeleteFlag, 0)
                .eq(WhPlatformApp::getTenantId, tenantId)
                .eq(WhPlatformApp::getOrgId, TENANT_LEVEL_ORG)
                .last("limit 1");
        WhPlatformApp tenantLevel = whPlatformAppMapper.selectOne(tenantWrapper);
        if (tenantLevel != null) {
            return tenantLevel;
        }
        LambdaQueryWrapper<WhPlatformApp> listWrapper = new LambdaQueryWrapper<>();
        listWrapper.eq(WhPlatformApp::getDeleteFlag, 0).eq(WhPlatformApp::getTenantId, tenantId);
        List<WhPlatformApp> list = whPlatformAppMapper.selectList(listWrapper);
        return list.size() == 1 ? list.get(0) : null;
    }

    /**
     * 是否已处于启用状态
     */
    private boolean isEnabled(Long id) {
        WhPhoneAuth entity = whPhoneAuthMapper.selectById(id);
        return entity != null && entity.getAuthStatus() != null && entity.getAuthStatus() == AUTH_ENABLED;
    }

    /**
     * 解析租户：请求显式指定优先，否则取当前登录租户
     */
    private Long resolveTenantId(Long requested) {
        if (requested != null && requested > 0) {
            return requested;
        }
        SecurityUserInfo user = SecurityUtil.getUser();
        return user == null ? null : user.getTenantId();
    }

    private static int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }
}
