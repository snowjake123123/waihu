package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.huake.erp.wh.dao.mapper.WhLineBindMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.dao.mapper.WhLineNumberMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineBind;
import com.huake.erp.wh.entity.WhLineGroup;
import com.huake.erp.wh.entity.WhLineNumber;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 选路解析：把「坐席 + 组织 + 任务 + 显式选择」翻译成一条可拨号的线路。
 *
 * <p>解析顺序（与设计 §4.4 一致）：</p>
 * <ol>
 *     <li>请求显式 line_id（坐席在工作台选择）；</li>
 *     <li>wh_line_bind：SEAT(当前坐席) → ORG(坐席组织) → TASK(任务)；</li>
 *     <li>绑定主备组时取 group.active_line_id；</li>
 *     <li>线路状态校验：OFFLINE 拒绝；DEGRADED 允许但打标；</li>
 *     <li>无任何命中返回 null，调用方回退旧的 WhPlatformResolver。</li>
 * </ol>
 *
 * <p>总开关 {@code line.routing.enabled} 默认 false，关闭时本服务不参与拨号。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhLineRoutingService {

    public static final String MODE_EXPLICIT = "EXPLICIT";

    public static final String MODE_BOUND = "BOUND";

    public static final String MODE_GROUP = "GROUP";

    public static final String MODE_FALLBACK = "FALLBACK";

    @Resource
    private WhLineMapper whLineMapper;

    @Resource
    private WhLineBindMapper whLineBindMapper;

    @Resource
    private WhLineGroupMapper whLineGroupMapper;

    @Resource
    private WhLineNumberMapper whLineNumberMapper;

    @Resource
    private WhLineSettings whLineSettings;

    @Resource
    private WhLineSwitchService whLineSwitchService;

    /**
     * 选路总开关（按租户灰度）。
     *
     * @param tenantId 租户
     * @return 是否启用
     */
    public boolean enabled(Long tenantId) {
        return whLineSettings.routingEnabled(tenantId);
    }

    /**
     * 解析一条可拨号线路。
     *
     * @param tenantId 租户
     * @param orgId 组织
     * @param userId 坐席
     * @param taskId 任务，可为空
     * @param explicitLineId 显式选择的线路
     * @return 解析结果，未命中返回 available=false、line=null
     */
    public RouteResult resolve(Long tenantId, Long orgId, Long userId, Long taskId, Long explicitLineId) {
        Long tenant = tenantId == null ? 0L : tenantId;
        RouteResult result = new RouteResult();
        if (explicitLineId != null) {
            WhLine line = whLineMapper.selectById(explicitLineId);
            if (line == null) {
                result.message = "指定的线路不存在";
                return result;
            }
            assertTenant(line, tenant);
            return describe(line, MODE_EXPLICIT, result);
        }

        WhLineBind bind = firstBind(tenant, orgId, userId, taskId);
        if (bind == null) {
            result.message = "未绑定线路";
            return result;
        }
        if (bind.getGroupId() != null) {
            WhLineGroup group = whLineGroupMapper.selectById(bind.getGroupId());
            if (group == null || !Integer.valueOf(1).equals(group.getStatus())) {
                result.message = "绑定的主备组不存在或已停用";
                return result;
            }
            assertTenant(group.getTenantId(), tenant);
            WhLine line = activeLineOf(group);
            if (line == null) {
                result.message = "主备组内没有可用线路";
                return result;
            }
            return describe(line, MODE_GROUP, result);
        }
        if (bind.getLineId() != null) {
            WhLine line = whLineMapper.selectById(bind.getLineId());
            if (line == null) {
                result.message = "绑定的线路不存在";
                return result;
            }
            assertTenant(line, tenant);
            return describe(line, MODE_BOUND, result);
        }
        result.message = "绑定关系未指定线路";
        return result;
    }

    /**
     * 当前坐席可用线路（工作台只读，不返回成本费率）。
     *
     * @param tenantId 租户
     * @param orgId 组织
     * @param userId 坐席
     * @return 线路列表
     */
    public List<Map<String, Object>> myLines(Long tenantId, Long orgId, Long userId) {
        Long tenant = tenantId == null ? 0L : tenantId;
        List<WhLine> candidates = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        List<WhLineBind> binds = bindsOf(tenant);
        for (WhLineBind bind : binds) {
            boolean mine = ("SEAT".equals(bind.getBindType()) && userId != null && userId.equals(bind.getBindId()))
                    || ("ORG".equals(bind.getBindType()) && orgId != null && orgId > 0 && orgId.equals(bind.getBindId()));
            if (!mine) {
                continue;
            }
            if (bind.getGroupId() != null) {
                WhLineGroup group = whLineGroupMapper.selectById(bind.getGroupId());
                if (group == null || !Integer.valueOf(1).equals(group.getStatus())) {
                    continue;
                }
                WhLine line = activeLineOf(group);
                if (line != null && seen.add(line.getId())) {
                    candidates.add(line);
                }
            } else if (bind.getLineId() != null) {
                WhLine line = whLineMapper.selectById(bind.getLineId());
                if (line != null && seen.add(line.getId())) {
                    candidates.add(line);
                }
            }
        }
        if (candidates.isEmpty()) {
            // 没有显式绑定时回退到「本租户线路 + 平台通用线路」，保证升级后工作台可用
            LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhLine::getStatus, 1)
                    .eq(WhLine::getDeleteFlag, 0)
                    .and(w -> w.eq(WhLine::getTenantId, tenant).or().eq(WhLine::getTenantId, 0L))
                    .orderByAsc(WhLine::getPriority)
                    .orderByAsc(WhLine::getId)
                    .last("limit 50");
            candidates = whLineMapper.selectList(wrapper);
        }
        Long currentLineId = currentLineId(tenant, userId);
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLine line : candidates) {
            Map<String, Object> item = baseLineMap(line);
            item.put("current", line.getId().equals(currentLineId));
            list.add(item);
        }
        return list;
    }

    /**
     * 坐席切换当前线路：写 wh_line_bind(SEAT) 默认标记。
     *
     * @param tenantId 租户
     * @param orgId 组织
     * @param userId 坐席
     * @param lineId 目标线路
     * @param userName 操作人姓名
     * @return 切换结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> selectLine(Long tenantId, Long orgId, Long userId, Long lineId, String userName) {
        Long tenant = tenantId == null ? 0L : tenantId;
        WhLine line = lineId == null ? null : whLineMapper.selectById(lineId);
        if (line == null) {
            // 线路不存在返回 404 业务码，避免前端拿到笼统 500
            throw new com.huake.erp.wh.support.WhBizException(404, "线路不存在");
        }
        assertTenant(line, tenant);
        if (!Integer.valueOf(1).equals(line.getStatus())) {
            throw new IllegalStateException("线路已停用");
        }
        if (WhLineHealthService.STATE_OFFLINE.equals(whLineSwitchService.stateOf(line.getId()))) {
            throw new IllegalStateException("线路当前离线，不可选择");
        }
        boolean authorized = false;
        for (Map<String, Object> item : myLines(tenant, orgId, userId)) {
            if (String.valueOf(item.get("id")).equals(String.valueOf(line.getId()))) {
                authorized = true;
                break;
            }
        }
        if (!authorized) {
            throw new IllegalStateException("当前坐席无权使用该线路");
        }

        Date now = new Date();
        LambdaUpdateWrapper<WhLineBind> clear = new LambdaUpdateWrapper<>();
        clear.eq(WhLineBind::getBindType, "SEAT")
                .eq(WhLineBind::getBindId, userId)
                .in(WhLineBind::getTenantId, tenant, 0L)
                .eq(WhLineBind::getDeleteFlag, 0)
                .set(WhLineBind::getIsDefault, 0);
        whLineBindMapper.update(null, clear);

        LambdaQueryWrapper<WhLineBind> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhLineBind::getBindType, "SEAT")
                .eq(WhLineBind::getBindId, userId)
                .in(WhLineBind::getTenantId, tenant, 0L)
                .eq(WhLineBind::getLineId, line.getId())
                .eq(WhLineBind::getDeleteFlag, 0)
                .last("limit 1");
        WhLineBind bind = whLineBindMapper.selectOne(existWrapper);
        if (bind == null) {
            bind = new WhLineBind();
            bind.setBindType("SEAT");
            bind.setBindId(userId);
            bind.setLineId(line.getId());
            bind.setIsDefault(1);
            bind.setTenantId(tenant);
            bind.setOrgId(orgId == null ? 0L : orgId);
            bind.setCreateBy(userId);
            bind.setCreateTime(now);
            bind.setDeleteFlag(0);
            whLineBindMapper.insert(bind);
        } else {
            bind.setIsDefault(1);
            whLineBindMapper.updateById(bind);
        }
        Map<String, Object> result = baseLineMap(line);
        result.put("current", true);
        result.put("operatorName", userName);
        return result;
    }

    /**
     * 解析结果为拨号可用。
     */
    private RouteResult describe(WhLine line, String routeMode, RouteResult result) {
        result.line = line;
        result.routeMode = routeMode;
        result.state = whLineSwitchService.stateOf(line.getId());
        result.available = false;
        if (!Integer.valueOf(1).equals(line.getStatus())) {
            result.message = "线路已停用";
            return result;
        }
        if (WhLineHealthService.STATE_OFFLINE.equals(result.state)) {
            result.message = "线路当前离线，已停止使用";
            return result;
        }
        result.defaultNumber = defaultNumber(line.getId());
        result.available = true;
        result.message = WhLineHealthService.STATE_DEGRADED.equals(result.state)
                ? "线路当前为降级状态，将带风险外呼" : "线路可用";
        return result;
    }

    private WhLineBind firstBind(Long tenant, Long orgId, Long userId, Long taskId) {
        List<WhLineBind> binds = bindsOf(tenant);
        // 先按「坐席 → 组织 → 任务」优先级挑选，再按默认标记与创建时间
        binds.sort(Comparator
                .comparing((WhLineBind bind) -> bindPriority(bind, orgId, userId, taskId))
                .thenComparing((WhLineBind bind) -> bind.getIsDefault() == null ? 0 : bind.getIsDefault(),
                        Comparator.reverseOrder())
                .thenComparing(WhLineBind::getId, Comparator.reverseOrder()));
        for (WhLineBind bind : binds) {
            if (matches(bind, orgId, userId, taskId)) {
                return bind;
            }
        }
        return null;
    }

    private List<WhLineBind> bindsOf(Long tenant) {
        LambdaQueryWrapper<WhLineBind> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.eq(WhLineBind::getTenantId, tenant)
                        .or().eq(WhLineBind::getTenantId, 0L))
                .eq(WhLineBind::getDeleteFlag, 0);
        return whLineBindMapper.selectList(wrapper);
    }

    private int bindPriority(WhLineBind bind, Long orgId, Long userId, Long taskId) {
        if ("SEAT".equals(bind.getBindType()) && userId != null && userId.equals(bind.getBindId())) {
            return 0;
        }
        if ("ORG".equals(bind.getBindType()) && orgId != null && orgId.equals(bind.getBindId())) {
            return 1;
        }
        if ("TASK".equals(bind.getBindType()) && taskId != null && taskId.equals(bind.getBindId())) {
            return 2;
        }
        return 99;
    }

    private boolean matches(WhLineBind bind, Long orgId, Long userId, Long taskId) {
        return bindPriority(bind, orgId, userId, taskId) < 99;
    }

    private WhLine activeLineOf(WhLineGroup group) {
        if (group.getActiveLineId() != null) {
            WhLine active = whLineMapper.selectById(group.getActiveLineId());
            if (active != null && Integer.valueOf(1).equals(active.getStatus())) {
                return active;
            }
        }
        List<WhLine> members = whLineSwitchService.membersOf(group.getId());
        for (WhLine line : members) {
            if (Integer.valueOf(1).equals(line.getStatus())) {
                return line;
            }
        }
        return null;
    }

    private Long currentLineId(Long tenant, Long userId) {
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<WhLineBind> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineBind::getBindType, "SEAT")
                .eq(WhLineBind::getBindId, userId)
                .in(WhLineBind::getTenantId, tenant, 0L)
                .eq(WhLineBind::getIsDefault, 1)
                .eq(WhLineBind::getDeleteFlag, 0)
                .last("limit 1");
        WhLineBind bind = whLineBindMapper.selectOne(wrapper);
        if (bind == null) {
            return null;
        }
        if (bind.getLineId() != null) {
            return bind.getLineId();
        }
        if (bind.getGroupId() != null) {
            WhLineGroup group = whLineGroupMapper.selectById(bind.getGroupId());
            return group == null ? null : group.getActiveLineId();
        }
        return null;
    }

    private String defaultNumber(Long lineId) {
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineNumber::getLineId, lineId)
                .eq(WhLineNumber::getStatus, 1)
                .eq(WhLineNumber::getDeleteFlag, 0)
                .orderByDesc(WhLineNumber::getIsDefault)
                .orderByAsc(WhLineNumber::getId)
                .last("limit 1");
        WhLineNumber number = whLineNumberMapper.selectOne(wrapper);
        return number == null ? null : number.getPhoneNo();
    }

    private Map<String, Object> baseLineMap(WhLine line) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", String.valueOf(line.getId()));
        item.put("lineCode", line.getLineCode());
        item.put("lineName", line.getLineName());
        item.put("provider", line.getProvider());
        item.put("direction", line.getDirection());
        item.put("groupId", line.getGroupId() == null ? null : String.valueOf(line.getGroupId()));
        item.put("state", whLineSwitchService.stateOf(line.getId()));
        item.put("defaultNumber", defaultNumber(line.getId()));
        item.put("status", line.getStatus());
        return item;
    }

    private void assertTenant(WhLine line, Long tenant) {
        if (line.getTenantId() != null && line.getTenantId() != 0L
                && !line.getTenantId().equals(tenant)
                && !"PLATFORM".equalsIgnoreCase(line.getOwnerType())) {
            throw new IllegalStateException("线路不属于当前租户");
        }
    }

    private void assertTenant(Long groupTenantId, Long tenant) {
        if (groupTenantId != null && groupTenantId != 0L && !groupTenantId.equals(tenant)) {
            throw new IllegalStateException("主备组不属于当前租户");
        }
    }

    /**
     * 选路结果。
     */
    public static class RouteResult {
        private WhLine line;
        private String routeMode;
        private String state;
        private String defaultNumber;
        private boolean available;
        private String message;

        public WhLine getLine() {
            return line;
        }

        public String getRouteMode() {
            return routeMode;
        }

        public String getState() {
            return state;
        }

        public String getDefaultNumber() {
            return defaultNumber;
        }

        public boolean isAvailable() {
            return available;
        }

        public String getMessage() {
            return message;
        }
    }
}
