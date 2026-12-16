package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhPhoneAuthMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.dao.mapper.WhSeatMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillMapper;
import com.huake.erp.wh.dao.mapper.WhSeatSkillRelMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateLogMapper;
import com.huake.erp.wh.dao.mapper.WhSeatStateMapper;
import com.huake.erp.wh.entity.WhPhoneAuth;
import com.huake.erp.wh.entity.WhPlatformApp;
import com.huake.erp.wh.entity.WhSeat;
import com.huake.erp.wh.entity.WhSeatSkill;
import com.huake.erp.wh.entity.WhSeatSkillRel;
import com.huake.erp.wh.entity.WhSeatState;
import com.huake.erp.wh.entity.WhSeatStateLog;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhSeatService;
import com.huake.erp.wh.service.support.WhDataScopeService;
import com.huake.erp.wh.support.WhBizException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 坐席授权实现
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhSeatServiceImpl implements WhSeatService {

    private static final Pattern SEAT_NO_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{2,32}$");

    private static final String ENABLED = "ENABLED";

    private static final String DISABLED = "DISABLED";

    private static final String OFFLINE = "OFFLINE";

    private static final String IDLE = "IDLE";

    private static final String RINGING = "RINGING";

    private static final String TALKING = "TALKING";

    private static final String ACW = "ACW";

    private static final String BREAK = "BREAK";

    /**
     * 状态机：key 当前态，value 允许进入的下一态
     */
    private static final Map<String, Set<String>> TRANSITIONS = new HashMap<>();

    static {
        TRANSITIONS.put(OFFLINE, new HashSet<>(Arrays.asList(IDLE)));
        TRANSITIONS.put(IDLE, new HashSet<>(Arrays.asList(RINGING, BREAK, OFFLINE)));
        TRANSITIONS.put(RINGING, new HashSet<>(Arrays.asList(TALKING, IDLE, ACW)));
        TRANSITIONS.put(TALKING, new HashSet<>(Arrays.asList(ACW)));
        TRANSITIONS.put(ACW, new HashSet<>(Arrays.asList(IDLE, BREAK, OFFLINE)));
        TRANSITIONS.put(BREAK, new HashSet<>(Arrays.asList(IDLE, OFFLINE)));
    }

    @Resource
    private WhSeatMapper whSeatMapper;

    @Resource
    private WhSeatSkillMapper whSeatSkillMapper;

    @Resource
    private WhSeatSkillRelMapper whSeatSkillRelMapper;

    @Resource
    private WhSeatStateMapper whSeatStateMapper;

    @Resource
    private WhSeatStateLogMapper whSeatStateLogMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Resource
    private WhPhoneAuthMapper whPhoneAuthMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Resource
    private WhDataScopeService whDataScopeService;

    @Override
    public BaseResult<Page<Map<String, Object>>> page(Map<String, Object> params) {
        Map<String, Object> query = params == null ? new HashMap<>() : params;
        boolean platform = bool(query.get("platform"), false);
        if (platform) {
            TenantIgnoreContext.setIgnore(true);
        }
        try {
            int pageNum = intVal(query.get("pageNum"), 1);
            int pageSize = intVal(query.get("pageSize"), 10);
            LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhSeat::getDeleteFlag, 0);
            // 数据权限：平台端跨租户总览不受租户内数据范围限制；企业端按 SELF/DEPT/ALL 收敛
            if (!platform) {
                whDataScopeService.applySeatScope(wrapper);
            }
            if (platform && query.get("tenantId") != null && longVal(query.get("tenantId"), 0L) > 0) {
                wrapper.eq(WhSeat::getTenantId, longVal(query.get("tenantId"), 0L));
            }
            if (query.get("orgId") != null && longVal(query.get("orgId"), 0L) > 0) {
                wrapper.eq(WhSeat::getOrgId, longVal(query.get("orgId"), 0L));
            }
            if (query.get("appId") != null && longVal(query.get("appId"), 0L) > 0) {
                wrapper.eq(WhSeat::getAppId, longVal(query.get("appId"), 0L));
            }
            if (StringUtils.hasText(text(query.get("status"), ""))) {
                wrapper.eq(WhSeat::getStatus, text(query.get("status"), ""));
            }
            if (StringUtils.hasText(text(query.get("workStatus"), ""))) {
                wrapper.eq(WhSeat::getWorkStatus, text(query.get("workStatus"), ""));
            }
            String keyword = text(query.get("keyword"), "");
            if (StringUtils.hasText(keyword)) {
                wrapper.and(w -> w.like(WhSeat::getSeatNo, keyword)
                        .or().like(WhSeat::getSeatName, keyword)
                        .or().like(WhSeat::getUserName, keyword));
            }
            Long skillGroupId = longVal(query.get("skillGroupId"), 0L);
            if (skillGroupId > 0) {
                List<Long> seatIds = seatIdsOfSkill(skillGroupId);
                if (seatIds.isEmpty()) {
                    return BaseResult.ofSuccess(new Page<>(pageNum, pageSize, 0));
                }
                wrapper.in(WhSeat::getId, seatIds);
            }
            wrapper.orderByDesc(WhSeat::getCreateTime);
            Page<WhSeat> seatPage = whSeatMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
            Map<Long, List<Map<String, Object>>> skillMap = skillsOf(seatPage.getRecords());
            Map<Long, WhSeatState> stateMap = statesOf(seatPage.getRecords());
            Map<Long, WhPhoneAuth> authMap = authsOf(seatPage.getRecords());
            Map<Long, String> appNames = appNamesOf(seatPage.getRecords());
            Map<Long, Map<String, Object>> todayMap = todayStatsOf(seatPage.getRecords());
            Page<Map<String, Object>> result = new Page<>(seatPage.getCurrent(), seatPage.getSize(), seatPage.getTotal());
            List<Map<String, Object>> rows = new ArrayList<>();
            for (WhSeat seat : seatPage.getRecords()) {
                Map<String, Object> row = seatRow(seat, skillMap, stateMap, authMap, appNames, todayMap);
                if (platform) {
                    row.put("tenantId", String.valueOf(seat.getTenantId()));
                }
                rows.add(row);
            }
            result.setRecords(rows);
            return BaseResult.ofSuccess(result);
        } finally {
            if (platform) {
                TenantIgnoreContext.setIgnore(false);
            }
        }
    }

    @Override
    public BaseResult<Map<String, Object>> detail(Long id) {
        WhSeat seat = whSeatMapper.selectById(id);
        if (seat == null || (seat.getDeleteFlag() != null && seat.getDeleteFlag() == 1)
                || (!TenantIgnoreContext.isIgnored() && !whDataScopeService.canViewSeat(seat))) {
            return BaseResult.ofFail(404, "坐席不存在或已删除");
        }
        List<WhSeat> list = new ArrayList<>();
        list.add(seat);
        Map<String, Object> row = seatRow(seat, skillsOf(list), statesOf(list), authsOf(list),
                appNamesOf(list), todayStatsOf(list));
        return BaseResult.ofSuccess(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhSeat> save(WhSeat seat, List<Map<String, Object>> skillGroups) {
        if (seat == null || seat.getUserId() == null) {
            return BaseResult.ofFail(4801, "请选择关联员工");
        }
        if (seat.getMaxConcurrent() == null) {
            seat.setMaxConcurrent(1);
        }
        if (seat.getMaxConcurrent() < 1 || seat.getMaxConcurrent() > 10) {
            return BaseResult.ofFail(4801, "单坐席并发需在 1-10 之间");
        }
        WhPlatformApp app = seat.getAppId() == null ? null : whPlatformAppMapper.selectById(seat.getAppId());
        if (seat.getAppId() != null && app == null) {
            return BaseResult.ofFail(4801, "所属应用不存在");
        }
        String quotaError = checkQuota(app, null);
        if (quotaError != null) {
            return BaseResult.ofFail(4801, quotaError);
        }
        String seatNo = StringUtils.hasText(seat.getSeatNo()) ? seat.getSeatNo().trim() : generateSeatNo(app);
        if (!SEAT_NO_PATTERN.matcher(seatNo).matches()) {
            return BaseResult.ofFail(4801, "坐席号需为 2-32 位字母、数字、下划线或短横线");
        }
        if (existsBySeatNo(seatNo, null)) {
            return BaseResult.ofFail(4801, "坐席号已存在：" + seatNo);
        }
        WhSeat existUser = findByUserId(seat.getUserId());
        if (existUser != null) {
            return BaseResult.ofFail(4801, "该员工已有坐席 " + existUser.getSeatNo());
        }
        if (!StringUtils.hasText(seat.getSeatName())) {
            seat.setSeatName(seat.getUserName());
        }
        if (!StringUtils.hasText(seat.getSeatName())) {
            return BaseResult.ofFail(4801, "坐席名称不能为空");
        }
        seat.setSeatNo(seatNo);
        String skillError = validateSkillGroups(skillGroups);
        if (skillError != null) {
            return BaseResult.ofFail(4801, skillError);
        }
        if (!StringUtils.hasText(seat.getStatus())) {
            seat.setStatus(ENABLED);
        }
        if (!StringUtils.hasText(seat.getSeatType())) {
            seat.setSeatType("NORMAL");
        }
        if (seat.getDailyCallLimit() == null) {
            seat.setDailyCallLimit(0);
        }
        if (seat.getOrgId() == null) {
            seat.setOrgId(0L);
        }
        seat.setWorkStatus(OFFLINE);
        seat.setCreateTime(new Date());
        bindPhoneAuth(seat);
        whSeatMapper.insert(seat);
        initState(seat);
        replaceSkills(seat, skillGroups);
        linkPhoneAuth(seat);
        return BaseResult.ofSuccess(whSeatMapper.selectById(seat.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhSeat> update(WhSeat seat, List<Map<String, Object>> skillGroups) {
        if (seat == null || seat.getId() == null) {
            return BaseResult.ofFail(4801, "坐席 ID 不能为空");
        }
        WhSeat existing = whSeatMapper.selectById(seat.getId());
        if (existing == null || (existing.getDeleteFlag() != null && existing.getDeleteFlag() == 1)) {
            return BaseResult.ofFail(4804, "坐席不存在或已删除");
        }
        int maxConcurrent = seat.getMaxConcurrent() == null
                ? (existing.getMaxConcurrent() == null ? 1 : existing.getMaxConcurrent()) : seat.getMaxConcurrent();
        if (maxConcurrent < 1 || maxConcurrent > 10) {
            return BaseResult.ofFail(4801, "单坐席并发需在 1-10 之间");
        }
        Long appId = seat.getAppId() == null ? existing.getAppId() : seat.getAppId();
        WhPlatformApp app = appId == null ? null : whPlatformAppMapper.selectById(appId);
        String quotaError = checkQuota(app, existing.getId());
        if (quotaError != null) {
            return BaseResult.ofFail(4801, quotaError);
        }
        seat.setSeatNo(null);
        seat.setStatus(null);
        seat.setWorkStatus(null);
        if (!StringUtils.hasText(seat.getSeatName())) {
            seat.setSeatName(existing.getSeatName());
        }
        if (skillGroups != null) {
            String skillError = validateSkillGroups(skillGroups);
            if (skillError != null) {
                return BaseResult.ofFail(4801, skillError);
            }
        }
        seat.setUpdateTime(new Date());
        whSeatMapper.updateById(seat);
        WhSeat fresh = whSeatMapper.selectById(existing.getId());
        if (skillGroups != null) {
            replaceSkills(fresh, skillGroups);
        }
        bindPhoneAuth(fresh);
        linkPhoneAuth(fresh);
        return BaseResult.ofSuccess(whSeatMapper.selectById(existing.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> changeStatus(Long id, String status) {
        WhSeat seat = whSeatMapper.selectById(id);
        if (seat == null) {
            return BaseResult.ofFail(4804, "坐席不存在或已删除");
        }
        String target = upper(status);
        if (!ENABLED.equals(target) && !DISABLED.equals(target)) {
            return BaseResult.ofFail(4801, "状态仅支持 ENABLED / DISABLED");
        }
        WhSeatState state = stateOf(seat.getId());
        if (DISABLED.equals(target) && state != null
                && (RINGING.equals(state.getState()) || TALKING.equals(state.getState()))) {
            return BaseResult.ofFail(4803, "坐席通话中，请先挂断后再停用");
        }
        if (DISABLED.equals(target) && state != null && !OFFLINE.equals(state.getState())) {
            applyState(seat, state, OFFLINE, "停用坐席强制下线", "SUPERVISOR", currentUserId(), null, null);
        }
        UpdateWrapper<WhSeat> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", id).set("status", target);
        whSeatMapper.update(null, wrapper);
        return BaseResult.ofSuccess(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> delete(Long id) {
        WhSeat seat = whSeatMapper.selectById(id);
        if (seat == null) {
            return BaseResult.ofFail(4804, "坐席不存在或已删除");
        }
        WhSeatState state = stateOf(id);
        if (state != null && (RINGING.equals(state.getState()) || TALKING.equals(state.getState()))) {
            return BaseResult.ofFail(4803, "坐席通话中，不能删除");
        }
        UpdateWrapper<WhSeatSkillRel> relWrapper = new UpdateWrapper<>();
        relWrapper.eq("seat_id", id).set("delete_flag", 1);
        whSeatSkillRelMapper.update(null, relWrapper);
        UpdateWrapper<WhSeatState> stateWrapper = new UpdateWrapper<>();
        stateWrapper.eq("seat_id", id).set("delete_flag", 1);
        whSeatStateMapper.update(null, stateWrapper);
        UpdateWrapper<WhPhoneAuth> authWrapper = new UpdateWrapper<>();
        authWrapper.eq("seat_id", id).set("seat_id", null);
        whPhoneAuthMapper.update(null, authWrapper);
        whSeatMapper.deleteById(id);
        return BaseResult.ofSuccess(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhSeat> changeNo(Long id, String seatNo) {
        WhSeat seat = whSeatMapper.selectById(id);
        if (seat == null) {
            return BaseResult.ofFail(4804, "坐席不存在或已删除");
        }
        String target = seatNo == null ? "" : seatNo.trim();
        if (!SEAT_NO_PATTERN.matcher(target).matches()) {
            return BaseResult.ofFail(4801, "坐席号需为 2-32 位字母、数字、下划线或短横线");
        }
        if (existsBySeatNo(target, id)) {
            return BaseResult.ofFail(4801, "坐席号已存在：" + target);
        }
        UpdateWrapper<WhSeat> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", id).set("seat_no", target);
        whSeatMapper.update(null, wrapper);
        return BaseResult.ofSuccess(whSeatMapper.selectById(id));
    }

    @Override
    public BaseResult<Page<WhSeatSkill>> skillPage(Map<String, Object> params) {
        Map<String, Object> query = params == null ? new HashMap<>() : params;
        int pageNum = intVal(query.get("pageNum"), 1);
        int pageSize = intVal(query.get("pageSize"), 10);
        LambdaQueryWrapper<WhSeatSkill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatSkill::getDeleteFlag, 0);
        String keyword = text(query.get("keyword"), "");
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(WhSeatSkill::getGroupCode, keyword).or().like(WhSeatSkill::getGroupName, keyword));
        }
        if (query.get("status") != null && StringUtils.hasText(query.get("status").toString())) {
            wrapper.eq(WhSeatSkill::getStatus, intVal(query.get("status"), 1));
        }
        wrapper.orderByAsc(WhSeatSkill::getPriority).orderByAsc(WhSeatSkill::getId);
        return BaseResult.ofSuccess(whSeatSkillMapper.selectPage(new Page<>(pageNum, pageSize), wrapper));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhSeatSkill> saveSkill(WhSeatSkill skill) {
        if (skill == null || !StringUtils.hasText(skill.getGroupCode()) || !StringUtils.hasText(skill.getGroupName())) {
            return BaseResult.ofFail(4801, "技能组编码与名称不能为空");
        }
        LambdaQueryWrapper<WhSeatSkill> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatSkill::getGroupCode, skill.getGroupCode().trim())
                .eq(WhSeatSkill::getDeleteFlag, 0);
        if (skill.getId() != null) {
            wrapper.ne(WhSeatSkill::getId, skill.getId());
        }
        if (whSeatSkillMapper.selectCount(wrapper) > 0) {
            return BaseResult.ofFail(4801, "技能组编码已存在：" + skill.getGroupCode());
        }
        if (skill.getStatus() == null) {
            skill.setStatus(1);
        }
        if (skill.getPriority() == null) {
            skill.setPriority(100);
        }
        if (!StringUtils.hasText(skill.getStrategy())) {
            skill.setStrategy("LONGEST_IDLE");
        }
        if (skill.getOrgId() == null) {
            skill.setOrgId(0L);
        }
        if (skill.getId() == null) {
            whSeatSkillMapper.insert(skill);
        } else {
            skill.setUpdateTime(new Date());
            whSeatSkillMapper.updateById(skill);
        }
        return BaseResult.ofSuccess(whSeatSkillMapper.selectById(skill.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> deleteSkill(Long id) {
        WhSeatSkill skill = whSeatSkillMapper.selectById(id);
        if (skill == null) {
            return BaseResult.ofFail(4801, "技能组不存在");
        }
        LambdaQueryWrapper<WhSeatSkillRel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatSkillRel::getSkillGroupId, id).eq(WhSeatSkillRel::getDeleteFlag, 0);
        List<WhSeatSkillRel> rels = whSeatSkillRelMapper.selectList(wrapper);
        if (!rels.isEmpty()) {
            List<String> seatIds = new ArrayList<>();
            for (WhSeatSkillRel rel : rels) {
                seatIds.add(String.valueOf(rel.getSeatId()));
            }
            return BaseResult.ofFail(4801, "技能组仍被坐席使用，请先解绑：" + String.join("、", seatIds));
        }
        whSeatSkillMapper.deleteById(id);
        return BaseResult.ofSuccess(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> bindSkills(List<Long> seatIds, List<Map<String, Object>> skillGroups) {
        if (seatIds == null || seatIds.isEmpty()) {
            return BaseResult.ofFail(4801, "请选择坐席");
        }
        String skillError = validateSkillGroups(skillGroups);
        if (skillError != null) {
            return BaseResult.ofFail(4801, skillError);
        }
        int updated = 0;
        for (Long seatId : seatIds) {
            WhSeat seat = whSeatMapper.selectById(seatId);
            if (seat == null) {
                continue;
            }
            replaceSkills(seat, skillGroups);
            updated++;
        }
        return BaseResult.ofSuccess(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> changeState(String state, String breakReason, Long seatId,
                                                       String source, Long operatorId) {
        WhSeat seat;
        if (seatId != null) {
            seat = whSeatMapper.selectById(seatId);
        } else {
            SecurityUserInfo user = currentUser();
            seat = user == null ? null : findByUserId(user.getUserId());
        }
        if (seat == null) {
            return BaseResult.ofFail(4804, "当前账号未创建坐席，请先在「坐席管理」中建档");
        }
        String target = upper(state);
        if (!TRANSITIONS.containsKey(target)) {
            return BaseResult.ofFail(4802, "不支持的状态：" + state);
        }
        WhSeatState current = ensureState(seat);
        String from = current.getState() == null ? OFFLINE : current.getState();
        if (target.equals(from)) {
            return BaseResult.ofSuccess(stateResult(seat, current, target));
        }
        boolean supervisor = "SUPERVISOR".equalsIgnoreCase(source);
        if (!supervisor && (RINGING.equals(from) || TALKING.equals(from))
                && (BREAK.equals(target) || OFFLINE.equals(target))) {
            return BaseResult.ofFail(4803, "通话中禁止小休或下线，请先挂断");
        }
        Set<String> allowed = TRANSITIONS.get(from);
        if (!supervisor && (allowed == null || !allowed.contains(target))) {
            return BaseResult.ofFail(4802, "不允许从 " + from + " 切换到 " + target);
        }
        WhSeatState updated = applyState(seat, current, target, breakReason,
                supervisor ? "SUPERVISOR" : (StringUtils.hasText(source) ? source : "SEAT"), operatorId, null, null);
        return BaseResult.ofSuccess(stateResult(seat, updated, target));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> heartbeat(Map<String, Object> body) {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        WhSeat seat = findByUserId(user.getUserId());
        if (seat == null) {
            return BaseResult.ofFail(4804, "当前账号未创建坐席");
        }
        WhSeatState state = ensureState(seat);
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        UpdateWrapper<WhSeatState> wrapper = new UpdateWrapper<>();
        wrapper.eq("seat_id", seat.getId())
                .set("heartbeat_time", new Date())
                .set("state_duration", secondsSince(state.getStateTime()));
        if (StringUtils.hasText(text(params.get("agentIp"), ""))) {
            wrapper.set("agent_ip", text(params.get("agentIp"), ""));
        }
        if (StringUtils.hasText(text(params.get("agentVersion"), ""))) {
            wrapper.set("agent_version", text(params.get("agentVersion"), ""));
        }
        whSeatStateMapper.update(null, wrapper);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("seatId", String.valueOf(seat.getId()));
        result.put("state", state.getState());
        result.put("stateTime", state.getStateTime());
        result.put("serverTime", new Date());
        result.put("maxConcurrent", seat.getMaxConcurrent());
        result.put("concurrencyUsed", state.getConcurrencyUsed());
        result.put("allowedNext", allowedNext(state.getState()));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Map<String, Object>> selfState() {
        SecurityUserInfo user = currentUser();
        if (user == null) {
            return BaseResult.ofFail(401, "登录状态已失效");
        }
        WhSeat seat = findByUserId(user.getUserId());
        if (seat == null) {
            return BaseResult.ofFail(4804, "当前账号未创建坐席");
        }
        WhSeatState state = ensureState(seat);
        Map<String, Object> result = new LinkedHashMap<>(stateResult(seat, state, state.getState()));
        Map<String, Object> worktime = todayWorktime(seat.getId());
        result.put("today", worktime);
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<Page<Map<String, Object>>> statePage(Map<String, Object> params) {
        Map<String, Object> query = params == null ? new HashMap<>() : params;
        int pageNum = intVal(query.get("pageNum"), 1);
        int pageSize = intVal(query.get("pageSize"), 50);
        LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeat::getDeleteFlag, 0);
        whDataScopeService.applySeatScope(wrapper);
        if (query.get("orgId") != null && longVal(query.get("orgId"), 0L) > 0) {
            wrapper.eq(WhSeat::getOrgId, longVal(query.get("orgId"), 0L));
        }
        String keyword = text(query.get("keyword"), "");
        if (StringUtils.hasText(keyword)) {
            wrapper.and(w -> w.like(WhSeat::getSeatNo, keyword).or().like(WhSeat::getSeatName, keyword));
        }
        wrapper.orderByAsc(WhSeat::getSeatNo);
        List<WhSeat> seats = whSeatMapper.selectList(wrapper);
        Map<Long, WhSeatState> stateMap = statesOf(seats);
        Set<String> states = new HashSet<>(split(text(query.get("state"), "")));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (WhSeat seat : seats) {
            WhSeatState state = stateMap.get(seat.getId());
            String current = state == null ? OFFLINE : state.getState();
            if (!states.isEmpty() && !states.contains(current)) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("seatId", String.valueOf(seat.getId()));
            row.put("seatNo", seat.getSeatNo());
            row.put("seatName", seat.getSeatName());
            row.put("orgId", seat.getOrgId() == null ? null : String.valueOf(seat.getOrgId()));
            row.put("state", current);
            row.put("stateTime", state == null ? null : state.getStateTime());
            row.put("stateDuration", state == null ? 0 : secondsSince(state.getStateTime()));
            row.put("currentCallId", state == null || state.getCurrentCallId() == null
                    ? null : String.valueOf(state.getCurrentCallId()));
            row.put("currentTaskId", state == null || state.getCurrentTaskId() == null
                    ? null : String.valueOf(state.getCurrentTaskId()));
            row.put("concurrencyUsed", state == null ? 0 : state.getConcurrencyUsed());
            row.put("maxConcurrent", seat.getMaxConcurrent());
            row.put("heartbeatTime", state == null ? null : state.getHeartbeatTime());
            row.put("breakReason", state == null ? null : state.getBreakReason());
            rows.add(row);
        }
        int from = Math.min((pageNum - 1) * pageSize, rows.size());
        int to = Math.min(from + pageSize, rows.size());
        Page<Map<String, Object>> page = new Page<>(pageNum, pageSize, rows.size());
        page.setRecords(new ArrayList<>(rows.subList(from, to)));
        return BaseResult.ofSuccess(page);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> forceState(Map<String, Object> body) {
        Map<String, Object> params = body == null ? new HashMap<>() : body;
        Long seatId = longVal(params.get("seatId"), 0L);
        String state = upper(text(params.get("state"), ""));
        String reason = text(params.get("reason"), "");
        if (seatId <= 0) {
            return BaseResult.ofFail(4801, "请选择坐席");
        }
        if (!StringUtils.hasText(state)) {
            return BaseResult.ofFail(4801, "请选择目标状态");
        }
        if ((OFFLINE.equals(state) || BREAK.equals(state)) && !StringUtils.hasText(reason)) {
            return BaseResult.ofFail(4801, "强制下线/小休必须填写原因");
        }
        BaseResult<Map<String, Object>> result = changeState(state, reason, seatId, "SUPERVISOR", currentUserId());
        if (!result.isSuccess()) {
            return BaseResult.ofFail(result.getCode(), result.getMsg());
        }
        return BaseResult.ofSuccess(1);
    }

    @Override
    public BaseResult<Map<String, Object>> statistics() {
        List<Map<String, Object>> rows = whSeatStateMapper.countByState();
        Map<String, Long> byState = new LinkedHashMap<>();
        for (String state : new String[]{IDLE, RINGING, TALKING, ACW, BREAK, OFFLINE}) {
            byState.put(state, 0L);
        }
        long online = 0;
        for (Map<String, Object> row : rows) {
            String state = row.get("state") == null ? OFFLINE : row.get("state").toString();
            long total = num(row.get("total"));
            byState.put(state, total);
            if (!OFFLINE.equals(state)) {
                online += total;
            }
        }
        Date todayStart = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
        Map<String, Object> today = whCallRecordMapper.statToday(todayStart);
        LambdaQueryWrapper<WhSeatState> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatState::getDeleteFlag, 0).ne(WhSeatState::getState, OFFLINE);
        List<WhSeatState> active = whSeatStateMapper.selectList(wrapper);
        long concurrency = 0;
        for (WhSeatState state : active) {
            concurrency += state.getConcurrencyUsed() == null ? 0 : state.getConcurrencyUsed();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("byState", byState);
        result.put("online", online);
        result.put("offline", byState.get(OFFLINE));
        result.put("idle", byState.get(IDLE));
        result.put("talking", byState.get(TALKING));
        result.put("break", byState.get(BREAK));
        result.put("currentConcurrency", concurrency);
        result.put("todayCalls", today == null ? 0 : num(today.get("calls")));
        result.put("todayConnected", today == null ? 0 : num(today.get("connected")));
        result.put("avgDurationSec", today == null ? 0 : Math.round(dbl(today.get("avgDurationSec"))));
        return BaseResult.ofSuccess(result);
    }

    @Override
    public BaseResult<List<Map<String, Object>>> worktime(Map<String, Object> params) {
        Map<String, Object> query = params == null ? new HashMap<>() : params;
        LocalDate startDay = parseDay(text(query.get("startDate"), ""), LocalDate.now());
        LocalDate endDay = parseDay(text(query.get("endDate"), ""), startDay);
        Date start = Date.from(startDay.atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date end = Date.from(endDay.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        List<Map<String, Object>> rows = whSeatStateLogMapper.sumWorktime(start, end);
        List<WhSeat> seats = whSeatMapper.selectList(new LambdaQueryWrapper<WhSeat>().eq(WhSeat::getDeleteFlag, 0));
        Map<Long, WhSeat> seatMap = new HashMap<>();
        for (WhSeat seat : seats) {
            seatMap.put(seat.getId(), seat);
        }
        Map<Long, WhSeatState> stateMap = statesOf(seats);
        String today = LocalDate.now().toString();
        for (Map<String, Object> row : rows) {
            Long seatId = row.get("seatId") == null ? null : Long.parseLong(row.get("seatId").toString());
            WhSeat seat = seatId == null ? null : seatMap.get(seatId);
            // 工时报表同样按数据权限收敛，越权坐席不出现在报表里
            if (seat == null || !whDataScopeService.canViewSeat(seat)) {
                continue;
            }
            row.put("seatNo", seat == null ? null : seat.getSeatNo());
            row.put("seatName", seat == null ? null : seat.getSeatName());
            // 当前未结束的状态尚未写流水，补进当天工时，避免报表比看板少一段
            if (today.equals(String.valueOf(row.get("workDate"))) && seatId != null) {
                WhSeatState state = stateMap.get(seatId);
                if (state != null && !OFFLINE.equals(state.getState())) {
                    long duration = secondsSince(state.getStateTime());
                    row.put("onlineSec", num(row.get("onlineSec")) + duration);
                    addStateSeconds(row, state.getState(), duration);
                }
            }
        }
        return BaseResult.ofSuccess(rows);
    }

    @Override
    public WhSeat findByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeat::getUserId, userId)
                .eq(WhSeat::getDeleteFlag, 0)
                .last("limit 1");
        return whSeatMapper.selectOne(wrapper);
    }

    @Override
    public WhSeatState getState(Long seatId) {
        return seatId == null ? null : stateOf(seatId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void systemState(Long seatId, String state, Long callId, Long taskId, String reason) {
        WhSeat seat = seatId == null ? null : whSeatMapper.selectById(seatId);
        if (seat == null) {
            throw new WhBizException(4804, "坐席不存在，无法同步状态");
        }
        WhSeatState current = ensureState(seat);
        String from = current.getState() == null ? OFFLINE : current.getState();
        String target = upper(state);
        if (!TRANSITIONS.containsKey(target)) {
            throw new WhBizException(4802, "不支持的状态：" + state);
        }
        if (target.equals(from)) {
            return;
        }
        Set<String> allowed = TRANSITIONS.get(from);
        if (allowed == null || !allowed.contains(target)) {
            // 非法流转必须外抛业务码：静默返回会让通话已发生但坐席仍停在原状态
            throw new WhBizException(4803, "坐席状态不允许从 " + from + " 切换到 " + target);
        }
        int concurrency = current.getConcurrencyUsed() == null ? 0 : current.getConcurrencyUsed();
        if (RINGING.equals(target)) {
            concurrency++;
        } else if ((ACW.equals(target) || IDLE.equals(target) || OFFLINE.equals(target))
                && (TALKING.equals(from) || RINGING.equals(from)) && concurrency > 0) {
            concurrency--;
        }
        WhSeatState updated = applyState(seat, current, target, reason, "SYSTEM", null, callId, taskId);
        UpdateWrapper<WhSeatState> wrapper = new UpdateWrapper<>();
        wrapper.eq("seat_id", seat.getId()).set("concurrency_used", Math.max(concurrency, 0));
        whSeatStateMapper.update(null, wrapper);
        updated.setConcurrencyUsed(Math.max(concurrency, 0));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int heartbeatTimeoutScan() {
        int timeout = intVal(configValue("seat.heartbeat.timeout.sec", "90"), 90);
        int acwTimeout = intVal(configValue("seat.acw.timeout.sec", "30"), 30);
        Date now = new Date();
        LambdaQueryWrapper<WhSeatState> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatState::getDeleteFlag, 0).ne(WhSeatState::getState, OFFLINE);
        List<WhSeatState> states = whSeatStateMapper.selectList(wrapper);
        int handled = 0;
        for (WhSeatState state : states) {
            WhSeat seat = whSeatMapper.selectById(state.getSeatId());
            if (seat == null) {
                continue;
            }
            if (ACW.equals(state.getState()) && secondsSince(state.getStateTime()) >= acwTimeout) {
                applyState(seat, state, IDLE, "话后处理超时自动空闲", "SYSTEM", null, null, null);
                handled++;
                continue;
            }
            Date heartbeat = state.getHeartbeatTime() == null ? state.getStateTime() : state.getHeartbeatTime();
            // 通话中不强制下线：真实线路的长通话可能没有前端心跳，强制下线会误伤坐席
            if (RINGING.equals(state.getState()) || TALKING.equals(state.getState())) {
                continue;
            }
            if (heartbeat != null && now.getTime() - heartbeat.getTime() > timeout * 1000L) {
                applyState(seat, state, OFFLINE, "心跳超时自动下线", "SYSTEM", null, null, null);
                UpdateWrapper<WhSeatState> uw = new UpdateWrapper<>();
                uw.eq("seat_id", seat.getId()).set("concurrency_used", 0);
                whSeatStateMapper.update(null, uw);
                handled++;
            }
        }
        return handled;
    }

    // ------------------------------------------------------------------
    // 内部工具
    // ------------------------------------------------------------------

    private String checkQuota(WhPlatformApp app, Long excludeSeatId) {
        if (app == null || app.getSeatQuota() == null || app.getSeatQuota() <= 0) {
            return null;
        }
        LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeat::getDeleteFlag, 0)
                .eq(WhSeat::getAppId, app.getId())
                .eq(WhSeat::getStatus, ENABLED);
        if (excludeSeatId != null) {
            wrapper.ne(WhSeat::getId, excludeSeatId);
        }
        long used = whSeatMapper.selectCount(wrapper);
        if (used >= app.getSeatQuota()) {
            return "坐席配额不足（已用 " + used + "/" + app.getSeatQuota() + "）";
        }
        return null;
    }

    private String generateSeatNo(WhPlatformApp app) {
        String prefix = app != null && StringUtils.hasText(app.getSeatNoPrefix()) ? app.getSeatNoPrefix() : "S";
        for (int i = 1; i <= 9999; i++) {
            String candidate = prefix + String.format("%04d", i);
            if (!existsBySeatNo(candidate, null)) {
                return candidate;
            }
        }
        throw new IllegalStateException("坐席号已用尽，请调整应用前缀");
    }

    private boolean existsBySeatNo(String seatNo, Long excludeId) {
        LambdaQueryWrapper<WhSeat> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeat::getSeatNo, seatNo).eq(WhSeat::getDeleteFlag, 0);
        if (excludeId != null) {
            wrapper.ne(WhSeat::getId, excludeId);
        }
        return whSeatMapper.selectCount(wrapper) > 0;
    }

    private void bindPhoneAuth(WhSeat seat) {
        WhPhoneAuth auth = null;
        if (seat.getPhoneAuthId() != null) {
            auth = whPhoneAuthMapper.selectById(seat.getPhoneAuthId());
            if (auth == null || (auth.getDeleteFlag() != null && auth.getDeleteFlag() == 1)) {
                throw new IllegalArgumentException("关联的电话授权不存在");
            }
            if (seat.getTenantId() == null) {
                SecurityUserInfo user = currentUser();
                seat.setTenantId(user == null ? auth.getTenantId() : user.getTenantId());
            }
            if (auth.getTenantId() != null && seat.getTenantId() != null
                    && !auth.getTenantId().equals(seat.getTenantId())) {
                throw new IllegalArgumentException("电话授权不属于当前租户");
            }
        } else if (seat.getUserId() != null) {
            LambdaQueryWrapper<WhPhoneAuth> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhPhoneAuth::getUserId, seat.getUserId())
                    .eq(WhPhoneAuth::getAuthStatus, 1)
                    .eq(WhPhoneAuth::getDeleteFlag, 0)
                    .last("limit 1");
            auth = whPhoneAuthMapper.selectOne(wrapper);
        }
        if (auth != null) {
            seat.setPhoneAuthId(auth.getId());
        }
    }

    private void linkPhoneAuth(WhSeat seat) {
        if (seat.getPhoneAuthId() == null) {
            return;
        }
        UpdateWrapper<WhPhoneAuth> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", seat.getPhoneAuthId()).set("seat_id", seat.getId());
        whPhoneAuthMapper.update(null, wrapper);
    }

    private void initState(WhSeat seat) {
        WhSeatState state = new WhSeatState();
        state.setState(OFFLINE);
        state.setStateTime(new Date());
        state.setStateDuration(0);
        state.setConcurrencyUsed(0);
        state.setSeatId(seat.getId());
        state.setDeleteFlag(0);
        state.setTenantId(seat.getTenantId());
        state.setUpdateTime(new Date());
        whSeatStateMapper.insert(state);
    }

    private WhSeatState stateOf(Long seatId) {
        LambdaQueryWrapper<WhSeatState> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhSeatState::getSeatId, seatId)
                .eq(WhSeatState::getDeleteFlag, 0)
                .last("limit 1");
        return whSeatStateMapper.selectOne(wrapper);
    }

    private WhSeatState ensureState(WhSeat seat) {
        WhSeatState state = stateOf(seat.getId());
        if (state == null) {
            initState(seat);
            state = stateOf(seat.getId());
        }
        return state;
    }

    private WhSeatState applyState(WhSeat seat, WhSeatState current, String target, String reason,
                                   String source, Long operatorId, Long callId, Long taskId) {
        Date now = new Date();
        String from = current.getState() == null ? OFFLINE : current.getState();
        int duration = secondsSince(current.getStateTime());
        UpdateWrapper<WhSeatState> wrapper = new UpdateWrapper<>();
        wrapper.eq("seat_id", seat.getId())
                .set("state", target)
                .set("state_time", now)
                .set("state_duration", 0)
                .set("break_reason", BREAK.equals(target) ? reason : null)
                .set("heartbeat_time", now)
                .set("update_time", now);
        if (callId != null) {
            wrapper.set("current_call_id", callId);
        }
        if (taskId != null) {
            wrapper.set("current_task_id", taskId);
        }
        if ("SUPERVISOR".equals(source) && OFFLINE.equals(target)) {
            wrapper.set("concurrency_used", 0);
        }
        whSeatStateMapper.update(null, wrapper);

        UpdateWrapper<WhSeat> seatWrapper = new UpdateWrapper<>();
        seatWrapper.eq("id", seat.getId()).set("work_status", target);
        whSeatMapper.update(null, seatWrapper);

        WhSeatStateLog log = new WhSeatStateLog();
        log.setSeatId(seat.getId());
        log.setFromState(from);
        log.setToState(target);
        log.setDurationSec(duration);
        log.setReason(reason);
        log.setSource(source);
        log.setOperatorId(operatorId);
        log.setChangeTime(now);
        log.setDeleteFlag(0);
        log.setTenantId(seat.getTenantId() != null ? seat.getTenantId()
                : (currentUser() == null ? null : currentUser().getTenantId()));
        whSeatStateLogMapper.insert(log);

        current.setState(target);
        current.setStateTime(now);
        current.setStateDuration(0);
        current.setBreakReason(BREAK.equals(target) ? reason : null);
        current.setHeartbeatTime(now);
        return current;
    }

    private String validateSkillGroups(List<Map<String, Object>> skillGroups) {
        if (skillGroups == null) {
            return null;
        }
        Set<Long> seen = new HashSet<>();
        int primaryCount = 0;
        for (Map<String, Object> item : skillGroups) {
            Long skillId = item.get("skillGroupId") == null ? null : longVal(item.get("skillGroupId"), 0L);
            if (skillId == null || skillId <= 0) {
                continue;
            }
            if (!seen.add(skillId)) {
                return "同一坐席不能重复绑定技能组";
            }
            if (whSeatSkillMapper.selectById(skillId) == null) {
                return "技能组不存在：" + skillId;
            }
            if (bool(item.get("isPrimary"), false)) {
                primaryCount++;
            }
        }
        if (primaryCount > 1) {
            return "主技能组最多只能设置 1 个";
        }
        return null;
    }

    private void replaceSkills(WhSeat seat, List<Map<String, Object>> skillGroups) {
        if (skillGroups == null) {
            return;
        }
        UpdateWrapper<WhSeatSkillRel> deleteWrapper = new UpdateWrapper<>();
        deleteWrapper.eq("seat_id", seat.getId()).set("delete_flag", 1);
        whSeatSkillRelMapper.update(null, deleteWrapper);
        Long primaryId = null;
        for (Map<String, Object> item : skillGroups) {
            Long skillId = item.get("skillGroupId") == null ? null : longVal(item.get("skillGroupId"), 0L);
            if (skillId == null || skillId <= 0) {
                continue;
            }
            WhSeatSkill skill = whSeatSkillMapper.selectById(skillId);
            if (skill == null) {
                continue;
            }
            int level = intVal(item.get("level"), 1);
            boolean primary = bool(item.get("isPrimary"), false);
            WhSeatSkillRel rel = new WhSeatSkillRel();
            rel.setSeatId(seat.getId());
            rel.setSkillGroupId(skillId);
            rel.setLevel(Math.max(1, Math.min(level, 5)));
            rel.setIsPrimary(primary ? 1 : 0);
            rel.setCreateTime(new Date());
            rel.setDeleteFlag(0);
            rel.setTenantId(seat.getTenantId());
            whSeatSkillRelMapper.insert(rel);
            if (primary) {
                primaryId = skillId;
            }
        }
        UpdateWrapper<WhSeat> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", seat.getId()).set("skill_group_id", primaryId);
        whSeatMapper.update(null, wrapper);
    }

    private List<Long> seatIdsOfSkill(Long skillGroupId) {
        List<WhSeatSkillRel> rels = whSeatSkillRelMapper.selectList(new LambdaQueryWrapper<WhSeatSkillRel>()
                .eq(WhSeatSkillRel::getSkillGroupId, skillGroupId)
                .eq(WhSeatSkillRel::getDeleteFlag, 0));
        List<Long> ids = new ArrayList<>();
        for (WhSeatSkillRel rel : rels) {
            ids.add(rel.getSeatId());
        }
        return ids;
    }

    private Map<Long, List<Map<String, Object>>> skillsOf(List<WhSeat> seats) {
        Map<Long, List<Map<String, Object>>> result = new HashMap<>();
        List<Long> seatIds = idsOf(seats);
        if (seatIds.isEmpty()) {
            return result;
        }
        List<WhSeatSkillRel> rels = whSeatSkillRelMapper.selectList(new LambdaQueryWrapper<WhSeatSkillRel>()
                .in(WhSeatSkillRel::getSeatId, seatIds)
                .eq(WhSeatSkillRel::getDeleteFlag, 0));
        Set<Long> skillIds = new HashSet<>();
        for (WhSeatSkillRel rel : rels) {
            skillIds.add(rel.getSkillGroupId());
        }
        Map<Long, WhSeatSkill> skillMap = new HashMap<>();
        if (!skillIds.isEmpty()) {
            for (WhSeatSkill skill : whSeatSkillMapper.selectBatchIds(skillIds)) {
                skillMap.put(skill.getId(), skill);
            }
        }
        for (WhSeatSkillRel rel : rels) {
            WhSeatSkill skill = skillMap.get(rel.getSkillGroupId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("skillGroupId", String.valueOf(rel.getSkillGroupId()));
            item.put("groupCode", skill == null ? null : skill.getGroupCode());
            item.put("groupName", skill == null ? null : skill.getGroupName());
            item.put("level", rel.getLevel());
            item.put("isPrimary", rel.getIsPrimary());
            result.computeIfAbsent(rel.getSeatId(), k -> new ArrayList<>()).add(item);
        }
        return result;
    }

    private Map<Long, WhSeatState> statesOf(List<WhSeat> seats) {
        Map<Long, WhSeatState> result = new HashMap<>();
        List<Long> seatIds = idsOf(seats);
        if (seatIds.isEmpty()) {
            return result;
        }
        List<WhSeatState> states = whSeatStateMapper.selectList(new LambdaQueryWrapper<WhSeatState>()
                .in(WhSeatState::getSeatId, seatIds)
                .eq(WhSeatState::getDeleteFlag, 0));
        for (WhSeatState state : states) {
            result.put(state.getSeatId(), state);
        }
        return result;
    }

    private Map<Long, WhPhoneAuth> authsOf(List<WhSeat> seats) {
        Map<Long, WhPhoneAuth> result = new HashMap<>();
        Set<Long> authIds = new HashSet<>();
        for (WhSeat seat : seats) {
            if (seat.getPhoneAuthId() != null) {
                authIds.add(seat.getPhoneAuthId());
            }
        }
        if (authIds.isEmpty()) {
            return result;
        }
        for (WhPhoneAuth auth : whPhoneAuthMapper.selectBatchIds(authIds)) {
            result.put(auth.getId(), auth);
        }
        return result;
    }

    private Map<Long, String> appNamesOf(List<WhSeat> seats) {
        Map<Long, String> result = new HashMap<>();
        Set<Long> appIds = new HashSet<>();
        for (WhSeat seat : seats) {
            if (seat.getAppId() != null) {
                appIds.add(seat.getAppId());
            }
        }
        if (appIds.isEmpty()) {
            return result;
        }
        for (WhPlatformApp app : whPlatformAppMapper.selectBatchIds(appIds)) {
            result.put(app.getId(), app.getAppName());
        }
        return result;
    }

    private Map<Long, Map<String, Object>> todayStatsOf(List<WhSeat> seats) {
        Map<Long, Map<String, Object>> result = new HashMap<>();
        List<Long> userIds = new ArrayList<>();
        for (WhSeat seat : seats) {
            if (seat.getUserId() != null) {
                userIds.add(seat.getUserId());
            }
        }
        if (userIds.isEmpty()) {
            return result;
        }
        Date todayStart = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
        for (Map<String, Object> row : whCallRecordMapper.statByCallerUsers(userIds, todayStart)) {
            Object userId = row.get("userId");
            if (userId != null) {
                result.put(Long.parseLong(userId.toString()), row);
            }
        }
        return result;
    }

    private Map<String, Object> seatRow(WhSeat seat, Map<Long, List<Map<String, Object>>> skillMap,
                                        Map<Long, WhSeatState> stateMap, Map<Long, WhPhoneAuth> authMap,
                                        Map<Long, String> appNames, Map<Long, Map<String, Object>> todayMap) {
        WhSeatState state = stateMap.get(seat.getId());
        WhPhoneAuth auth = seat.getPhoneAuthId() == null ? null : authMap.get(seat.getPhoneAuthId());
        Map<String, Object> today = seat.getUserId() == null ? null : todayMap.get(seat.getUserId());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", String.valueOf(seat.getId()));
        row.put("seatNo", seat.getSeatNo());
        row.put("seatName", seat.getSeatName());
        row.put("userId", seat.getUserId() == null ? null : String.valueOf(seat.getUserId()));
        row.put("userName", seat.getUserName());
        row.put("deptId", seat.getDeptId() == null ? null : String.valueOf(seat.getDeptId()));
        row.put("deptName", seat.getDeptName());
        row.put("orgId", seat.getOrgId() == null ? null : String.valueOf(seat.getOrgId()));
        row.put("orgName", seat.getOrgName());
        row.put("appId", seat.getAppId() == null ? null : String.valueOf(seat.getAppId()));
        row.put("appName", seat.getAppId() == null ? null : appNames.get(seat.getAppId()));
        row.put("extension", seat.getExtension());
        row.put("staffId", seat.getStaffId());
        row.put("maxConcurrent", seat.getMaxConcurrent());
        row.put("concurrencyUsed", state == null || state.getConcurrencyUsed() == null ? 0 : state.getConcurrencyUsed());
        row.put("skillGroups", skillMap.getOrDefault(seat.getId(), new ArrayList<>()));
        row.put("seatType", seat.getSeatType());
        row.put("status", seat.getStatus());
        row.put("workStatus", state == null ? OFFLINE : state.getState());
        row.put("currentCallId", state == null || state.getCurrentCallId() == null
                ? null : String.valueOf(state.getCurrentCallId()));
        row.put("currentTaskId", state == null || state.getCurrentTaskId() == null
                ? null : String.valueOf(state.getCurrentTaskId()));
        row.put("stateTime", state == null ? null : state.getStateTime());
        row.put("heartbeatTime", state == null ? null : state.getHeartbeatTime());
        row.put("displayPhone", auth == null ? null : auth.getDisplayPhone());
        row.put("authStatus", auth == null ? null : auth.getAuthStatus());
        row.put("todayCalls", today == null ? 0 : num(today.get("calls")));
        row.put("todayConnected", today == null ? 0 : num(today.get("connected")));
        row.put("todayTalkSec", today == null ? 0 : num(today.get("talkSec")));
        row.put("todayCost", today == null ? 0 : today.get("fee"));
        row.put("remark", seat.getRemark());
        row.put("dailyCallLimit", seat.getDailyCallLimit());
        return row;
    }

    private Map<String, Object> stateResult(WhSeat seat, WhSeatState state, String target) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("seatId", String.valueOf(seat.getId()));
        result.put("state", target);
        result.put("stateTime", state.getStateTime());
        result.put("allowedNext", allowedNext(target));
        result.put("maxConcurrent", seat.getMaxConcurrent());
        result.put("concurrencyUsed", state.getConcurrencyUsed());
        return result;
    }

    private List<String> allowedNext(String state) {
        Set<String> next = TRANSITIONS.get(state == null ? OFFLINE : state);
        if (IDLE.equals(state) || BREAK.equals(state)) {
            next = next == null ? new HashSet<>() : new HashSet<>(next);
            next.add(OFFLINE);
        }
        return next == null ? new ArrayList<>() : new ArrayList<>(next);
    }

    private Map<String, Object> todayWorktime(Long seatId) {
        Date start = Date.from(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date end = Date.from(LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        List<Map<String, Object>> rows = whSeatStateLogMapper.sumWorktime(start, end);
        for (Map<String, Object> row : rows) {
            if (seatId != null && row.get("seatId") != null
                    && seatId.toString().equals(row.get("seatId").toString())) {
                WhSeatState state = stateOf(seatId);
                if (state != null && !OFFLINE.equals(state.getState())) {
                    long duration = secondsSince(state.getStateTime());
                    row.put("onlineSec", num(row.get("onlineSec")) + duration);
                    addStateSeconds(row, state.getState(), duration);
                }
                return row;
            }
        }
        return new LinkedHashMap<>();
    }

    private void addStateSeconds(Map<String, Object> row, String state, long duration) {
        String key = IDLE.equals(state) ? "idleSec"
                : RINGING.equals(state) ? "ringingSec"
                : TALKING.equals(state) ? "talkSec"
                : ACW.equals(state) ? "acwSec"
                : BREAK.equals(state) ? "breakSec" : null;
        if (key != null) {
            row.put(key, num(row.get(key)) + duration);
        }
    }

    private String configValue(String key, String defaultValue) {
        return whPlatformResolver.config(key, defaultValue);
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentUserId() {
        SecurityUserInfo user = currentUser();
        return user == null ? null : user.getUserId();
    }

    private static List<Long> idsOf(List<WhSeat> seats) {
        List<Long> ids = new ArrayList<>();
        for (WhSeat seat : seats) {
            if (seat.getId() != null) {
                ids.add(seat.getId());
            }
        }
        return ids;
    }

    private static int secondsSince(Date time) {
        if (time == null) {
            return 0;
        }
        long seconds = (System.currentTimeMillis() - time.getTime()) / 1000L;
        return (int) Math.max(seconds, 0);
    }

    private static List<String> split(String text) {
        List<String> result = new ArrayList<>();
        if (!StringUtils.hasText(text)) {
            return result;
        }
        for (String item : text.split(",")) {
            if (StringUtils.hasText(item)) {
                result.add(item.trim().toUpperCase());
            }
        }
        return result;
    }

    private static LocalDate parseDay(String text, LocalDate defaultValue) {
        if (!StringUtils.hasText(text)) {
            return defaultValue;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static String text(Object value, String defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        return value.toString().trim();
    }

    private static String upper(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private static int intVal(Object value, int defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static long longVal(Object value, long defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static long num(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return value == null ? 0L : Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static double dbl(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        try {
            return value == null ? 0D : Double.parseDouble(value.toString());
        } catch (NumberFormatException e) {
            return 0D;
        }
    }

    private static boolean bool(Object value, boolean defaultValue) {
        if (value == null || !StringUtils.hasText(value.toString())) {
            return defaultValue;
        }
        String text = value.toString().trim();
        return "true".equalsIgnoreCase(text) || "1".equals(text);
    }
}
