package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.huake.erp.wh.dao.mapper.WhLineEventMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineHealthMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineEvent;
import com.huake.erp.wh.entity.WhLineGroup;
import com.huake.erp.wh.entity.WhLineHealth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 线路主备切换与回切。
 *
 * <p>设计要点：</p>
 * <ul>
 *     <li>切换只改「组 → active_line_id」这一处状态，不删不改线路本身；</li>
 *     <li>对 group 行做乐观锁（{@code where id=? and active_line_id=?}），失败即放弃；</li>
 *     <li>自动切换只在组 failover_mode=AUTO 且存在 HEALTHY 备线时执行；</li>
 *     <li>冷却期（switch_cooldown_sec）内不重复切换，防抖；</li>
 *     <li>每次切换/回切都写 wh_line_event 审计。</li>
 * </ul>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhLineSwitchService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhLineSwitchService.class);

    @Resource
    private WhLineGroupMapper whLineGroupMapper;

    @Resource
    private WhLineMapper whLineMapper;

    @Resource
    private WhLineHealthMapper whLineHealthMapper;

    @Resource
    private WhLineEventMapper whLineEventMapper;

    /**
     * 手动切换。
     *
     * @param groupId 组 id
     * @param toLineId 目标线路
     * @param reason 原因
     * @param operatorId 操作人
     * @param operatorName 操作人姓名
     * @return 切换结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> manualSwitch(Long groupId, Long toLineId, String reason,
                                            Long operatorId, String operatorName) {
        WhLineGroup group = requireGroup(groupId);
        WhLine target = requireMember(group, toLineId);
        String state = stateOf(target.getId());
        if (WhLineHealthService.STATE_OFFLINE.equals(state)
                || WhLineHealthService.STATE_DEGRADED.equals(state)) {
            throw new IllegalStateException("目标线路状态为 " + state + "，不可作为主线路");
        }
        assertCooldown(group);
        return doSwitch(group, group.getActiveLineId(), target, "SWITCH",
                blankTo(reason, "人工切换"), "MANUAL", operatorId, operatorName);
    }

    /**
     * 手动回切：回到组内优先级最高的健康线路。
     *
     * @param groupId 组 id
     * @param reason 原因
     * @param operatorId 操作人
     * @param operatorName 操作人姓名
     * @return 切换结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> failback(Long groupId, String reason, Long operatorId, String operatorName) {
        WhLineGroup group = requireGroup(groupId);
        WhLine target = pickFailbackTarget(group, true);
        if (target == null) {
            throw new IllegalStateException("没有满足回切条件（健康且稳定）的线路");
        }
        assertCooldown(group);
        return doSwitch(group, group.getActiveLineId(), target, "FAILBACK",
                blankTo(reason, "人工回切"), "MANUAL", operatorId, operatorName);
    }

    /**
     * 自动切换/回切判定（巡检与拨测后调用）。
     *
     * @param group 主备组
     * @param source SYSTEM / MANUAL
     */
    @Transactional(rollbackFor = Exception.class)
    public void evaluateGroup(WhLineGroup group, String source) {
        if (group == null || group.getId() == null || !Integer.valueOf(1).equals(group.getStatus())) {
            return;
        }
        List<WhLine> members = membersOf(group.getId());
        if (members.isEmpty()) {
            return;
        }
        if (group.getActiveLineId() == null) {
            WhLine first = pickHealthy(members, null);
            if (first != null) {
                try {
                    doSwitch(group, null, first, "SWITCH", "组内无生效线路，自动初始化", source, null, null);
                } catch (Exception e) {
                    LOGGER.warn("线路组 {} 初始化主线路失败：{}", group.getGroupCode(), e.getMessage());
                }
            }
            return;
        }
        WhLine active = findLine(members, group.getActiveLineId());
        if (active == null) {
            return;
        }
        String state = stateOf(active.getId());
        boolean abnormal = WhLineHealthService.STATE_DEGRADED.equals(state)
                || WhLineHealthService.STATE_OFFLINE.equals(state);
        if (abnormal && "AUTO".equalsIgnoreCase(group.getFailoverMode())) {
            if (cooling(group)) {
                LOGGER.info("线路组 {} 处于切换冷却期，跳过自动切换", group.getGroupCode());
            } else {
                WhLine backup = pickHealthy(members, active.getId());
                if (backup != null) {
                    try {
                        doSwitch(group, active.getId(), backup, "SWITCH",
                                "主线路 " + state + "，自动切换", source, null, null);
                    } catch (Exception e) {
                        LOGGER.warn("线路组 {} 自动切换失败：{}", group.getGroupCode(), e.getMessage());
                    }
                } else {
                    LOGGER.warn("线路组 {} 主线路 {}，但组内没有健康备线，仅告警不切换",
                            group.getGroupCode(), state);
                }
            }
        }

        // 自动回切：当前生效的是备线，原主线路已健康且稳定
        if ("AUTO".equalsIgnoreCase(group.getFailbackMode()) && !cooling(group)) {
            WhLine current = findLine(members, group.getActiveLineId());
            WhLine target = pickFailbackTarget(group, false);
            if (current != null && target != null && !target.getId().equals(current.getId())) {
                try {
                    doSwitch(group, current.getId(), target, "FAILBACK",
                            "原主线路恢复稳定，自动回切", source, null, null);
                } catch (Exception e) {
                    LOGGER.warn("线路组 {} 自动回切失败：{}", group.getGroupCode(), e.getMessage());
                }
            }
        }
    }

    /**
     * 组内成员。
     *
     * @param groupId 组 id
     * @return 线路列表（按 priority 升序）
     */
    public List<WhLine> membersOf(Long groupId) {
        LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLine::getGroupId, groupId)
                .eq(WhLine::getDeleteFlag, 0)
                .orderByAsc(WhLine::getPriority)
                .orderByAsc(WhLine::getId);
        return whLineMapper.selectList(wrapper);
    }

    /**
     * 线路当前健康状态。
     *
     * @param lineId 线路 id
     * @return 状态，未拨测过返回 UNKNOWN
     */
    public String stateOf(Long lineId) {
        LambdaQueryWrapper<WhLineHealth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineHealth::getLineId, lineId).last("limit 1");
        WhLineHealth health = whLineHealthMapper.selectOne(wrapper);
        return health == null || health.getState() == null ? WhLineHealthService.STATE_UNKNOWN : health.getState();
    }

    private WhLineGroup requireGroup(Long groupId) {
        WhLineGroup group = groupId == null ? null : whLineGroupMapper.selectById(groupId);
        if (group == null) {
            throw new IllegalStateException("主备组不存在");
        }
        if (!Integer.valueOf(1).equals(group.getStatus())) {
            throw new IllegalStateException("主备组已停用");
        }
        return group;
    }

    private WhLine requireMember(WhLineGroup group, Long lineId) {
        WhLine line = lineId == null ? null : whLineMapper.selectById(lineId);
        if (line == null) {
            throw new IllegalStateException("目标线路不存在");
        }
        if (!Integer.valueOf(1).equals(line.getStatus())) {
            throw new IllegalStateException("目标线路已停用");
        }
        if (!group.getId().equals(line.getGroupId())) {
            throw new IllegalStateException("目标线路不属于该主备组");
        }
        return line;
    }

    private void assertCooldown(WhLineGroup group) {
        if (cooling(group)) {
            int cooldown = group.getSwitchCooldownSec() == null ? 60 : group.getSwitchCooldownSec();
            throw new IllegalStateException("切换冷却中（" + cooldown + " 秒内不可重复切换）");
        }
    }

    private boolean cooling(WhLineGroup group) {
        if (group.getLastSwitchTime() == null) {
            return false;
        }
        int cooldown = group.getSwitchCooldownSec() == null ? 60 : group.getSwitchCooldownSec();
        return System.currentTimeMillis() - group.getLastSwitchTime().getTime() < cooldown * 1000L;
    }

    /**
     * 挑选自动切换的目标：HEALTHY + 启用，优先 BACKUP，按 priority 升序。
     */
    private WhLine pickHealthy(List<WhLine> members, Long excludeLineId) {
        List<WhLine> candidates = new ArrayList<>();
        for (WhLine line : members) {
            if (excludeLineId != null && excludeLineId.equals(line.getId())) {
                continue;
            }
            if (!Integer.valueOf(1).equals(line.getStatus())) {
                continue;
            }
            if (WhLineHealthService.STATE_HEALTHY.equals(stateOf(line.getId()))) {
                candidates.add(line);
            }
        }
        candidates.sort(Comparator
                .comparing((WhLine line) -> "BACKUP".equalsIgnoreCase(line.getGroupRole()) ? 0 : 1)
                .thenComparing(line -> line.getPriority() == null ? 100 : line.getPriority())
                .thenComparing(WhLine::getId));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    /**
     * 回切目标：优先级优于当前生效线、HEALTHY 且满足恢复阈值/稳定时长。
     */
    private WhLine pickFailbackTarget(WhLineGroup group, boolean manual) {
        List<WhLine> members = membersOf(group.getId());
        WhLine active = findLine(members, group.getActiveLineId());
        int activePriority = active == null || active.getPriority() == null ? Integer.MAX_VALUE : active.getPriority();
        int recoverThreshold = group.getRecoverThreshold() == null ? 3 : group.getRecoverThreshold();
        int stableSec = group.getRecoverStableSec() == null ? 300 : group.getRecoverStableSec();
        List<WhLine> candidates = new ArrayList<>();
        for (WhLine line : members) {
            if (active != null && active.getId().equals(line.getId())) {
                continue;
            }
            if (!Integer.valueOf(1).equals(line.getStatus())) {
                continue;
            }
            int priority = line.getPriority() == null ? 100 : line.getPriority();
            if (active != null && priority >= activePriority) {
                continue;
            }
            if (!WhLineHealthService.STATE_HEALTHY.equals(stateOf(line.getId()))) {
                continue;
            }
            WhLineHealth health = healthOf(line.getId());
            if (health != null) {
                int consecutiveSuccess = health.getConsecutiveSuccess() == null ? 0 : health.getConsecutiveSuccess();
                if (consecutiveSuccess < recoverThreshold) {
                    continue;
                }
                if (health.getLastFailTime() != null
                        && System.currentTimeMillis() - health.getLastFailTime().getTime() < stableSec * 1000L) {
                    continue;
                }
            }
            candidates.add(line);
        }
        candidates.sort(Comparator
                .comparing((WhLine line) -> line.getPriority() == null ? 100 : line.getPriority())
                .thenComparing(WhLine::getId));
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    private WhLineHealth healthOf(Long lineId) {
        LambdaQueryWrapper<WhLineHealth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineHealth::getLineId, lineId).last("limit 1");
        return whLineHealthMapper.selectOne(wrapper);
    }

    private WhLine findLine(List<WhLine> members, Long lineId) {
        if (lineId == null) {
            return null;
        }
        for (WhLine line : members) {
            if (lineId.equals(line.getId())) {
                return line;
            }
        }
        return null;
    }

    /**
     * 执行切换：乐观锁更新组 active_line_id，失败即放弃并记录并发事件。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> doSwitch(WhLineGroup group, Long fromLineId, WhLine toLine,
                                        String eventType, String reason, String source,
                                        Long operatorId, String operatorName) {
        Date now = new Date();
        LambdaUpdateWrapper<WhLineGroup> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WhLineGroup::getId, group.getId());
        if (fromLineId == null) {
            wrapper.isNull(WhLineGroup::getActiveLineId);
        } else {
            wrapper.eq(WhLineGroup::getActiveLineId, fromLineId);
        }
        WhLineGroup update = new WhLineGroup();
        update.setActiveLineId(toLine.getId());
        update.setLastSwitchTime(now);
        update.setUpdateTime(now);
        update.setUpdateBy(operatorId);
        int updated = whLineGroupMapper.update(update, wrapper);
        if (updated == 0) {
            writeEvent(group, fromLineId, toLine.getId(), eventType, "CONCURRENT：主线路已被其它操作变更",
                    source, operatorId, operatorName, now);
            throw new IllegalStateException("切换失败：主线路已被其它操作变更，请刷新后重试");
        }

        writeEvent(group, fromLineId, toLine.getId(), eventType, reason, source, operatorId, operatorName, now);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("groupId", String.valueOf(group.getId()));
        result.put("fromLineId", fromLineId == null ? null : String.valueOf(fromLineId));
        result.put("toLineId", String.valueOf(toLine.getId()));
        result.put("toLineCode", toLine.getLineCode());
        result.put("switchTime", now);
        result.put("eventType", eventType);
        return result;
    }

    private void writeEvent(WhLineGroup group, Long fromLineId, Long toLineId, String eventType,
                            String reason, String source, Long operatorId, String operatorName, Date now) {
        WhLineEvent event = new WhLineEvent();
        event.setLineId(toLineId);
        event.setGroupId(group.getId());
        event.setEventType(eventType);
        event.setFromLineId(fromLineId);
        event.setToLineId(toLineId);
        event.setReason(reason);
        event.setSource(source == null ? "SYSTEM" : source);
        event.setOperatorId(operatorId);
        event.setOperatorName(operatorName);
        event.setEventTime(now);
        event.setTenantId(group.getTenantId() == null ? 0L : group.getTenantId());
        event.setDeleteFlag(0);
        whLineEventMapper.insert(event);
    }

    private String blankTo(String value, String defaultValue) {
        return value == null || value.trim().isEmpty() ? defaultValue : value.trim();
    }
}
