package com.huake.erp.wh.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhBillingUsageMapper;
import com.huake.erp.wh.dao.mapper.WhCallRecordMapper;
import com.huake.erp.wh.dao.mapper.WhLineBindMapper;
import com.huake.erp.wh.dao.mapper.WhLineEventMapper;
import com.huake.erp.wh.dao.mapper.WhLineGroupMapper;
import com.huake.erp.wh.dao.mapper.WhLineHealthMapper;
import com.huake.erp.wh.dao.mapper.WhLineMapper;
import com.huake.erp.wh.dao.mapper.WhLineNumberMapper;
import com.huake.erp.wh.dao.mapper.WhLineProbeMapper;
import com.huake.erp.wh.dao.mapper.WhLineRateMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAccountMapper;
import com.huake.erp.wh.entity.WhLine;
import com.huake.erp.wh.entity.WhLineBind;
import com.huake.erp.wh.entity.WhLineEvent;
import com.huake.erp.wh.entity.WhLineGroup;
import com.huake.erp.wh.entity.WhLineHealth;
import com.huake.erp.wh.entity.WhLineNumber;
import com.huake.erp.wh.entity.WhLineProbe;
import com.huake.erp.wh.entity.WhLineRate;
import com.huake.erp.wh.entity.WhPlatformAccount;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 线路档案、号码、主备组、拨测历史、健康总览与绑定的管理端服务。
 *
 * <p>平台运营端跨租户维护，租户条件一律由入参显式传入；wh_line* 表在
 * {@code WhTenantLineHandler} 中豁免自动租户过滤，避免平台管理员只能看到自己租户的数据。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Service
public class WhLineService {

    @Resource
    private WhLineMapper whLineMapper;

    @Resource
    private WhLineNumberMapper whLineNumberMapper;

    @Resource
    private WhLineGroupMapper whLineGroupMapper;

    @Resource
    private WhLineHealthMapper whLineHealthMapper;

    @Resource
    private WhLineProbeMapper whLineProbeMapper;

    @Resource
    private WhLineEventMapper whLineEventMapper;

    @Resource
    private WhLineRateMapper whLineRateMapper;

    @Resource
    private WhLineBindMapper whLineBindMapper;

    @Resource
    private WhPlatformAccountMapper whPlatformAccountMapper;

    @Resource
    private WhCallRecordMapper whCallRecordMapper;

    @Resource
    private WhBillingUsageMapper whBillingUsageMapper;

    @Resource
    private WhLineSwitchService whLineSwitchService;

    // ==================================================================
    // 线路档案
    // ==================================================================

    /**
     * 线路分页（含健康、号码、今日通话与今日成本）。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> page(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLine> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLine::getDeleteFlag, 0);
        if (hasText(safe.get("tenantId"))) {
            wrapper.eq(WhLine::getTenantId, toLong(safe.get("tenantId")));
        }
        if (hasText(safe.get("status"))) {
            wrapper.eq(WhLine::getStatus, toInt(safe.get("status"), 1));
        }
        if (hasText(safe.get("groupId"))) {
            wrapper.eq(WhLine::getGroupId, toLong(safe.get("groupId")));
        }
        if (hasText(safe.get("provider"))) {
            wrapper.eq(WhLine::getProvider, str(safe.get("provider")));
        }
        if (hasText(safe.get("ownerUserId"))) {
            wrapper.eq(WhLine::getOwnerUserId, toLong(safe.get("ownerUserId")));
        }
        if (hasText(safe.get("keyword"))) {
            String keyword = str(safe.get("keyword")).trim();
            wrapper.and(w -> w.like(WhLine::getLineCode, keyword).or().like(WhLine::getLineName, keyword));
        }
        if (hasText(safe.get("state"))) {
            List<Long> lineIds = lineIdsByState(str(safe.get("state")));
            if (lineIds.isEmpty()) {
                Map<String, Object> empty = new LinkedHashMap<>();
                empty.put("total", 0);
                empty.put("list", new ArrayList<>());
                return empty;
            }
            wrapper.in(WhLine::getId, lineIds);
        }
        wrapper.orderByDesc(WhLine::getId);
        Page<WhLine> result = whLineMapper.selectPage(page, wrapper);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", enrich(result.getRecords()));
        return data;
    }

    /**
     * 线路详情：基础信息 + 号码池 + 健康快照 + 最近拨测 + 事件时间线 + 费率 + 主备组。
     *
     * @param id 线路 id
     * @return 详情
     */
    public Map<String, Object> detail(Long id) {
        WhLine line = requireLine(id);
        Map<String, Object> data = new LinkedHashMap<>();
        Map<String, Object> base = enrich(Collections.singletonList(line)).get(0);
        data.putAll(base);
        data.put("protocol", maskProtocol(line.getProtocolJson()));

        LambdaQueryWrapper<WhLineNumber> numberWrapper = new LambdaQueryWrapper<>();
        numberWrapper.eq(WhLineNumber::getLineId, id).eq(WhLineNumber::getDeleteFlag, 0)
                .orderByDesc(WhLineNumber::getIsDefault).orderByAsc(WhLineNumber::getId);
        List<WhLineNumber> numbers = whLineNumberMapper.selectList(numberWrapper);
        List<Map<String, Object>> numberList = new ArrayList<>();
        for (WhLineNumber number : numbers) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(number.getId()));
            item.put("lineId", String.valueOf(number.getLineId()));
            item.put("phoneNo", number.getPhoneNo());
            item.put("numberType", number.getNumberType());
            item.put("areaCode", number.getAreaCode());
            item.put("isDefault", number.getIsDefault());
            item.put("bindSeatId", number.getBindSeatId() == null ? null : String.valueOf(number.getBindSeatId()));
            item.put("maxConcurrency", number.getMaxConcurrency());
            item.put("status", number.getStatus());
            item.put("remark", number.getRemark());
            item.put("createTime", number.getCreateTime());
            numberList.add(item);
        }
        data.put("numbers", numberList);

        LambdaQueryWrapper<WhLineRate> rateWrapper = new LambdaQueryWrapper<>();
        rateWrapper.eq(WhLineRate::getLineId, id).eq(WhLineRate::getDeleteFlag, 0)
                .orderByDesc(WhLineRate::getPriority).orderByDesc(WhLineRate::getId);
        data.put("rates", rateMaps(whLineRateMapper.selectList(rateWrapper)));

        LambdaQueryWrapper<WhLineProbe> probeWrapper = new LambdaQueryWrapper<>();
        probeWrapper.eq(WhLineProbe::getLineId, id).eq(WhLineProbe::getDeleteFlag, 0)
                .orderByDesc(WhLineProbe::getProbeTime).last("limit 20");
        data.put("recentProbes", probeMaps(whLineProbeMapper.selectList(probeWrapper)));

        LambdaQueryWrapper<WhLineEvent> eventWrapper = new LambdaQueryWrapper<>();
        eventWrapper.eq(WhLineEvent::getLineId, id).eq(WhLineEvent::getDeleteFlag, 0)
                .orderByDesc(WhLineEvent::getEventTime).last("limit 20");
        data.put("events", eventMaps(whLineEventMapper.selectList(eventWrapper)));

        if (line.getGroupId() != null) {
            data.put("group", groupMap(whLineGroupMapper.selectById(line.getGroupId())));
        }
        return data;
    }

    /**
     * 新增/修改线路。
     *
     * @param body 入参
     * @param update 是否修改
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> save(Map<String, Object> body, boolean update) {
        if (body == null) {
            throw new IllegalStateException("请求参数不能为空");
        }
        Long id = toLong(body.get("id"));
        WhLine line = update ? requireLine(id) : new WhLine();
        if (update && id == null) {
            throw new IllegalStateException("缺少线路 id");
        }
        String lineCode = required(body.get("lineCode"), "线路编码不能为空");
        String lineName = required(body.get("lineName"), "线路名称不能为空");
        String provider = required(body.get("provider"), "线路商不能为空");
        Long accountId = toLong(body.get("accountId"));
        if (accountId == null) {
            throw new IllegalStateException("请选择所属线路商账号");
        }
        WhPlatformAccount account = whPlatformAccountMapper.selectById(accountId);
        if (account == null) {
            throw new IllegalStateException("线路商账号不存在");
        }
        if (account.getProvider() != null && !account.getProvider().equalsIgnoreCase(provider)) {
            throw new IllegalStateException("线路商与账号不一致：账号为 " + account.getProvider());
        }
        LambdaQueryWrapper<WhLine> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhLine::getLineCode, lineCode).eq(WhLine::getDeleteFlag, 0);
        if (id != null) {
            existWrapper.ne(WhLine::getId, id);
        }
        existWrapper.last("limit 1");
        if (whLineMapper.selectOne(existWrapper) != null) {
            throw new IllegalStateException("线路编码已存在：" + lineCode);
        }

        Long tenantId = body.get("tenantId") == null ? 0L : toLong(body.get("tenantId"));
        Long groupId = toLong(body.get("groupId"));
        if (groupId != null) {
            WhLineGroup group = whLineGroupMapper.selectById(groupId);
            if (group == null) {
                throw new IllegalStateException("主备组不存在");
            }
            if (group.getTenantId() != null && group.getTenantId() != 0L
                    && tenantId != null && !group.getTenantId().equals(tenantId)) {
                throw new IllegalStateException("不允许跨租户挂载主备组");
            }
        }

        line.setLineCode(lineCode);
        line.setLineName(lineName);
        line.setLineType(defaultText(body.get("lineType"), "CLOUD_API"));
        line.setProvider(provider);
        line.setAccountId(accountId);
        line.setAppId(toLong(body.get("appId")));
        line.setGroupId(groupId);
        line.setGroupRole(defaultText(body.get("groupRole"), "PRIMARY"));
        line.setPriority(toInt(body.get("priority"), 100));
        line.setWeight(toInt(body.get("weight"), 1));
        String ownerType = defaultText(body.get("ownerType"), "PLATFORM");
        if ("TENANT".equalsIgnoreCase(ownerType) && (tenantId == null || tenantId == 0L)) {
            throw new IllegalStateException("租户专属线路必须指定归属租户");
        }
        line.setOwnerType(ownerType);
        line.setTenantId(tenantId == null ? 0L : tenantId);
        line.setOrgId(body.get("orgId") == null ? 0L : toLong(body.get("orgId")));
        line.setOrgName(str(body.get("orgName")));
        line.setOwnerUserId(toLong(body.get("ownerUserId")));
        line.setOwnerUserName(str(body.get("ownerUserName")));
        line.setConcurrencyLimit(toInt(body.get("concurrencyLimit"), 0));
        line.setQpsLimit(toInt(body.get("qpsLimit"), 0));
        line.setRegion(str(body.get("region")));
        line.setDirection(defaultText(body.get("direction"), "OUT"));
        Object protocol = body.get("protocolJson");
        if (protocol != null) {
            line.setProtocolJson(protocol instanceof String ? (String) protocol : JSON.toJSONString(protocol));
        }
        line.setStatus(toInt(body.get("status"), 1));
        line.setRemark(str(body.get("remark")));
        SecurityUserInfo user = currentUser();
        java.util.Date now = new java.util.Date();
        if (!update) {
            line.setCreateBy(user == null ? null : user.getUserId());
            line.setCreateName(user == null ? null : user.getRealName());
            line.setCreateTime(now);
            line.setDeleteFlag(0);
        }
        line.setUpdateBy(user == null ? null : user.getUserId());
        line.setUpdateTime(now);
        if (line.getId() == null) {
            whLineMapper.insert(line);
        } else {
            whLineMapper.updateById(line);
        }

        if (body.containsKey("numbers")) {
            replaceNumbers(line.getId(), body.get("numbers"));
        }
        writeEvent(line.getId(), line.getGroupId(), update ? "UPDATE" : "CREATE", "线路档案保存", user);
        return detail(line.getId());
    }

    /**
     * 启用/停用线路。
     *
     * @param id 线路 id
     * @param status 1启用 0停用
     * @return 详情
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> status(Long id, Integer status) {
        WhLine line = requireLine(id);
        int target = status == null ? 1 : status;
        if (target == 0 && line.getGroupId() != null) {
            WhLineGroup group = whLineGroupMapper.selectById(line.getGroupId());
            if (group != null && id.equals(group.getActiveLineId())) {
                throw new IllegalStateException("该线路是主备组当前主线路，请先切换主线路再停用");
            }
        }
        line.setStatus(target);
        line.setUpdateTime(new java.util.Date());
        whLineMapper.updateById(line);
        writeEvent(id, line.getGroupId(), target == 1 ? "ENABLE" : "DISABLE",
                target == 1 ? "启用线路" : "停用线路", currentUser());
        return detail(id);
    }

    /**
     * 逻辑删除线路：被绑定或挂在主备组时拒绝。
     *
     * @param id 线路 id
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        WhLine line = requireLine(id);
        if (line.getGroupId() != null) {
            throw new IllegalStateException("线路已挂载主备组，请先从组内移除");
        }
        LambdaQueryWrapper<WhLineBind> bindWrapper = new LambdaQueryWrapper<>();
        bindWrapper.eq(WhLineBind::getLineId, id).eq(WhLineBind::getDeleteFlag, 0);
        List<WhLineBind> binds = whLineBindMapper.selectList(bindWrapper);
        if (!binds.isEmpty()) {
            StringBuilder sb = new StringBuilder("线路仍被以下对象绑定：");
            for (WhLineBind bind : binds) {
                sb.append(bind.getBindType()).append("#").append(bind.getBindId()).append(" ");
            }
            throw new IllegalStateException(sb.toString().trim());
        }
        LambdaQueryWrapper<WhLineNumber> numberWrapper = new LambdaQueryWrapper<>();
        numberWrapper.eq(WhLineNumber::getLineId, id).eq(WhLineNumber::getDeleteFlag, 0);
        for (WhLineNumber number : whLineNumberMapper.selectList(numberWrapper)) {
            whLineNumberMapper.deleteById(number.getId());
        }
        whLineMapper.deleteById(id);
        writeEvent(id, null, "DISABLE", "逻辑删除线路", currentUser());
    }

    // ==================================================================
    // 号码池
    // ==================================================================

    /**
     * 号码分页。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> numberPage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLineNumber> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineNumber::getDeleteFlag, 0);
        if (hasText(safe.get("lineId"))) {
            wrapper.eq(WhLineNumber::getLineId, toLong(safe.get("lineId")));
        }
        if (hasText(safe.get("status"))) {
            wrapper.eq(WhLineNumber::getStatus, toInt(safe.get("status"), 1));
        }
        if (hasText(safe.get("keyword"))) {
            wrapper.like(WhLineNumber::getPhoneNo, str(safe.get("keyword")).trim());
        }
        wrapper.orderByDesc(WhLineNumber::getIsDefault).orderByDesc(WhLineNumber::getId);
        Page<WhLineNumber> result = whLineNumberMapper.selectPage(page, wrapper);
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineNumber number : result.getRecords()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(number.getId()));
            item.put("lineId", String.valueOf(number.getLineId()));
            item.put("phoneNo", number.getPhoneNo());
            item.put("numberType", number.getNumberType());
            item.put("areaCode", number.getAreaCode());
            item.put("isDefault", number.getIsDefault());
            item.put("bindSeatId", number.getBindSeatId() == null ? null : String.valueOf(number.getBindSeatId()));
            item.put("maxConcurrency", number.getMaxConcurrency());
            item.put("status", number.getStatus());
            item.put("remark", number.getRemark());
            item.put("createTime", number.getCreateTime());
            list.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", list);
        return data;
    }

    /**
     * 批量新增号码。
     *
     * @param body lineId + phoneNos/phoneNo
     * @return 新增条数
     */
    @Transactional(rollbackFor = Exception.class)
    public int saveNumbers(Map<String, Object> body) {
        Long lineId = toLong(body == null ? null : body.get("lineId"));
        requireLine(lineId);
        List<String> phoneNos = new ArrayList<>();
        Object rawList = body.get("phoneNos");
        if (rawList instanceof List) {
            for (Object item : (List<?>) rawList) {
                if (item != null && !item.toString().trim().isEmpty()) {
                    phoneNos.add(item.toString().trim());
                }
            }
        } else if (body.get("phoneNo") != null) {
            phoneNos.add(body.get("phoneNo").toString().trim());
        }
        if (phoneNos.isEmpty()) {
            throw new IllegalStateException("请填写至少一个号码");
        }
        int isDefault = toInt(body.get("isDefault"), 0);
        if (isDefault == 1 && phoneNos.size() > 1) {
            throw new IllegalStateException("默认外显只能设置一个号码");
        }
        if (isDefault == 1) {
            clearDefaultNumber(lineId);
        }
        int count = 0;
        for (String phoneNo : phoneNos) {
            LambdaQueryWrapper<WhLineNumber> existWrapper = new LambdaQueryWrapper<>();
            existWrapper.eq(WhLineNumber::getPhoneNo, phoneNo).eq(WhLineNumber::getDeleteFlag, 0).last("limit 1");
            if (whLineNumberMapper.selectOne(existWrapper) != null) {
                throw new IllegalStateException("号码已存在：" + phoneNo);
            }
            WhLineNumber number = new WhLineNumber();
            number.setLineId(lineId);
            number.setPhoneNo(phoneNo);
            number.setNumberType(defaultText(body.get("numberType"), inferNumberType(phoneNo)));
            number.setAreaCode(str(body.get("areaCode")));
            number.setIsDefault(isDefault);
            number.setBindSeatId(toLong(body.get("bindSeatId")));
            number.setMaxConcurrency(toInt(body.get("maxConcurrency"), 0));
            number.setStatus(toInt(body.get("status"), 1));
            number.setRemark(str(body.get("remark")));
            number.setCreateTime(new java.util.Date());
            number.setDeleteFlag(0);
            whLineNumberMapper.insert(number);
            count++;
        }
        return count;
    }

    /**
     * 删除号码：默认外显不允许直接删除。
     *
     * @param id 号码 id
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNumber(Long id) {
        WhLineNumber number = id == null ? null : whLineNumberMapper.selectById(id);
        if (number == null) {
            throw new IllegalStateException("号码不存在");
        }
        if (Integer.valueOf(1).equals(number.getIsDefault())) {
            throw new IllegalStateException("默认外显号码不允许删除，请先切换默认号码");
        }
        whLineNumberMapper.deleteById(id);
    }

    // ==================================================================
    // 主备组
    // ==================================================================

    /**
     * 主备组分页（含成员摘要）。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> groupPage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLineGroup> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLineGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineGroup::getDeleteFlag, 0);
        if (hasText(safe.get("tenantId"))) {
            wrapper.eq(WhLineGroup::getTenantId, toLong(safe.get("tenantId")));
        }
        if (hasText(safe.get("status"))) {
            wrapper.eq(WhLineGroup::getStatus, toInt(safe.get("status"), 1));
        }
        if (hasText(safe.get("keyword"))) {
            String keyword = str(safe.get("keyword")).trim();
            wrapper.and(w -> w.like(WhLineGroup::getGroupCode, keyword).or().like(WhLineGroup::getGroupName, keyword));
        }
        wrapper.orderByDesc(WhLineGroup::getId);
        Page<WhLineGroup> result = whLineGroupMapper.selectPage(page, wrapper);
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineGroup group : result.getRecords()) {
            list.add(groupMap(group));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", list);
        return data;
    }

    /**
     * 新增/修改主备组。
     *
     * @param body 入参
     * @return 组详情
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveGroup(Map<String, Object> body) {
        if (body == null) {
            throw new IllegalStateException("请求参数不能为空");
        }
        Long id = toLong(body.get("id"));
        WhLineGroup group = id == null ? new WhLineGroup() : whLineGroupMapper.selectById(id);
        if (group == null) {
            throw new IllegalStateException("主备组不存在");
        }
        String groupCode = required(body.get("groupCode"), "组编码不能为空");
        String groupName = required(body.get("groupName"), "组名称不能为空");
        LambdaQueryWrapper<WhLineGroup> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhLineGroup::getGroupCode, groupCode).eq(WhLineGroup::getDeleteFlag, 0);
        if (id != null) {
            existWrapper.ne(WhLineGroup::getId, id);
        }
        existWrapper.last("limit 1");
        if (whLineGroupMapper.selectOne(existWrapper) != null) {
            throw new IllegalStateException("组编码已存在：" + groupCode);
        }
        Long activeLineId = toLong(body.get("activeLineId"));
        if (activeLineId != null) {
            WhLine active = requireLine(activeLineId);
            // 新建组时线路尚未挂载，允许先指定；修改组时必须已属于该组
            if (id != null && !id.equals(active.getGroupId())) {
                throw new IllegalStateException("生效线路不属于该主备组");
            }
            if (id == null && active.getGroupId() != null) {
                throw new IllegalStateException("该线路已属于其它主备组");
            }
        }
        group.setGroupCode(groupCode);
        group.setGroupName(groupName);
        group.setTenantId(body.get("tenantId") == null ? 0L : toLong(body.get("tenantId")));
        group.setOrgId(body.get("orgId") == null ? 0L : toLong(body.get("orgId")));
        group.setActiveLineId(activeLineId);
        group.setSelectMode(defaultText(body.get("selectMode"), "PRIORITY"));
        group.setFailoverMode(defaultText(body.get("failoverMode"), "AUTO"));
        group.setFailbackMode(defaultText(body.get("failbackMode"), "MANUAL"));
        group.setFailThreshold(toInt(body.get("failThreshold"), 3));
        group.setRecoverThreshold(toInt(body.get("recoverThreshold"), 3));
        group.setRecoverStableSec(toInt(body.get("recoverStableSec"), 300));
        group.setSwitchCooldownSec(toInt(body.get("switchCooldownSec"), 60));
        group.setStatus(toInt(body.get("status"), 1));
        group.setRemark(str(body.get("remark")));
        SecurityUserInfo user = currentUser();
        java.util.Date now = new java.util.Date();
        if (group.getId() == null) {
            group.setCreateBy(user == null ? null : user.getUserId());
            group.setCreateTime(now);
            group.setDeleteFlag(0);
            whLineGroupMapper.insert(group);
            // 新建组时若指定了主线路，同步把该线路挂到组内，保证组成员与生效线路一致
            if (activeLineId != null) {
                WhLine active = whLineMapper.selectById(activeLineId);
                if (active != null) {
                    active.setGroupId(group.getId());
                    active.setGroupRole("PRIMARY");
                    active.setUpdateTime(now);
                    whLineMapper.updateById(active);
                }
            }
        } else {
            group.setUpdateBy(user == null ? null : user.getUserId());
            group.setUpdateTime(now);
            whLineGroupMapper.updateById(group);
        }
        writeEvent(activeLineId, group.getId(), "GROUP_SAVE", "主备组保存", user);
        return groupMap(group);
    }

    /**
     * 修改组策略（选路/切换/回切/阈值/冷却）。
     *
     * @param body groupId + 策略字段
     * @return 组详情
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateGroupMode(Map<String, Object> body) {
        Long id = toLong(body == null ? null : body.get("groupId"));
        WhLineGroup group = id == null ? null : whLineGroupMapper.selectById(id);
        if (group == null) {
            throw new IllegalStateException("主备组不存在");
        }
        if (hasText(body.get("selectMode"))) {
            group.setSelectMode(str(body.get("selectMode")));
        }
        if (hasText(body.get("failoverMode"))) {
            group.setFailoverMode(str(body.get("failoverMode")));
        }
        if (hasText(body.get("failbackMode"))) {
            group.setFailbackMode(str(body.get("failbackMode")));
        }
        group.setFailThreshold(toInt(body.get("failThreshold"), group.getFailThreshold()));
        group.setRecoverThreshold(toInt(body.get("recoverThreshold"), group.getRecoverThreshold()));
        group.setRecoverStableSec(toInt(body.get("recoverStableSec"), group.getRecoverStableSec()));
        group.setSwitchCooldownSec(toInt(body.get("switchCooldownSec"), group.getSwitchCooldownSec()));
        group.setUpdateTime(new java.util.Date());
        whLineGroupMapper.updateById(group);
        return groupMap(group);
    }

    /**
     * 删除主备组：组内仍有线路时拒绝。
     *
     * @param id 组 id
     */
    public void deleteGroup(Long id) {
        WhLineGroup group = id == null ? null : whLineGroupMapper.selectById(id);
        if (group == null) {
            throw new IllegalStateException("主备组不存在");
        }
        LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLine::getGroupId, id).eq(WhLine::getDeleteFlag, 0);
        Long count = whLineMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new IllegalStateException("组内仍有 " + count + " 条线路，请先移除后再删除");
        }
        whLineGroupMapper.deleteById(id);
    }

    // ==================================================================
    // 拨测历史与健康
    // ==================================================================

    /**
     * 拨测历史分页。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> probePage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLineProbe> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLineProbe> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineProbe::getDeleteFlag, 0);
        if (hasText(safe.get("lineId"))) {
            wrapper.eq(WhLineProbe::getLineId, toLong(safe.get("lineId")));
        }
        if (hasText(safe.get("result"))) {
            wrapper.eq(WhLineProbe::getResult, str(safe.get("result")));
        }
        if (hasText(safe.get("probeType"))) {
            wrapper.eq(WhLineProbe::getProbeType, str(safe.get("probeType")));
        }
        wrapper.orderByDesc(WhLineProbe::getProbeTime).orderByDesc(WhLineProbe::getId);
        Page<WhLineProbe> result = whLineProbeMapper.selectPage(page, wrapper);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", probeMaps(result.getRecords()));
        return data;
    }

    /**
     * 健康总览：汇总 + 线路状态灯。
     *
     * @param params 查询条件（tenantId/groupId/state/keyword）
     * @return summary + list
     */
    public Map<String, Object> healthPage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        LambdaQueryWrapper<WhLine> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLine::getDeleteFlag, 0);
        if (hasText(safe.get("tenantId"))) {
            wrapper.eq(WhLine::getTenantId, toLong(safe.get("tenantId")));
        }
        if (hasText(safe.get("groupId"))) {
            wrapper.eq(WhLine::getGroupId, toLong(safe.get("groupId")));
        }
        if (hasText(safe.get("keyword"))) {
            String keyword = str(safe.get("keyword")).trim();
            wrapper.and(w -> w.like(WhLine::getLineCode, keyword).or().like(WhLine::getLineName, keyword));
        }
        wrapper.orderByAsc(WhLine::getPriority).orderByAsc(WhLine::getId).last("limit 200");
        List<WhLine> lines = whLineMapper.selectList(wrapper);
        Map<Long, WhLineHealth> healthMap = healthMap(lineIds(lines));
        String stateFilter = hasText(safe.get("state")) ? str(safe.get("state")) : null;

        int total = 0;
        int healthy = 0;
        int degraded = 0;
        int offline = 0;
        int unknown = 0;
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLine line : lines) {
            WhLineHealth health = healthMap.get(line.getId());
            String state = health == null || health.getState() == null
                    ? WhLineHealthService.STATE_UNKNOWN : health.getState();
            total++;
            if (WhLineHealthService.STATE_HEALTHY.equals(state)) {
                healthy++;
            } else if (WhLineHealthService.STATE_DEGRADED.equals(state)) {
                degraded++;
            } else if (WhLineHealthService.STATE_OFFLINE.equals(state)) {
                offline++;
            } else {
                unknown++;
            }
            if (stateFilter != null && !stateFilter.equals(state)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("lineId", String.valueOf(line.getId()));
            item.put("lineCode", line.getLineCode());
            item.put("lineName", line.getLineName());
            item.put("state", state);
            item.put("failRate", health == null ? BigDecimal.ZERO : health.getFailRate());
            item.put("consecutiveFail", health == null ? 0 : health.getConsecutiveFail());
            item.put("consecutiveSuccess", health == null ? 0 : health.getConsecutiveSuccess());
            item.put("avgRttMs", health == null ? null : health.getAvgRttMs());
            item.put("lastProbeTime", health == null ? null : health.getLastProbeTime());
            item.put("lastErrorCode", health == null ? null : health.getLastErrorCode());
            item.put("lastErrorMsg", health == null ? null : health.getLastErrorMsg());
            item.put("concurrencyUsed", health == null ? 0 : health.getConcurrencyUsed());
            item.put("concurrencyLimit", line.getConcurrencyLimit());
            list.add(item);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("healthy", healthy);
        summary.put("degraded", degraded);
        summary.put("offline", offline);
        summary.put("unknown", unknown);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("summary", summary);
        data.put("list", list);
        return data;
    }

    /**
     * 单线路健康详情（快照 + 最近 20 条拨测 + 事件时间线）。
     *
     * @param lineId 线路 id
     * @return 健康详情
     */
    public Map<String, Object> healthDetail(Long lineId) {
        WhLine line = requireLine(lineId);
        WhLineHealth health = healthMap(Collections.singletonList(lineId)).get(lineId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("lineId", String.valueOf(line.getId()));
        data.put("lineCode", line.getLineCode());
        data.put("lineName", line.getLineName());
        data.put("state", health == null || health.getState() == null
                ? WhLineHealthService.STATE_UNKNOWN : health.getState());
        data.put("health", health);
        LambdaQueryWrapper<WhLineProbe> probeWrapper = new LambdaQueryWrapper<>();
        probeWrapper.eq(WhLineProbe::getLineId, lineId).eq(WhLineProbe::getDeleteFlag, 0)
                .orderByDesc(WhLineProbe::getProbeTime).last("limit 20");
        data.put("recentProbes", probeMaps(whLineProbeMapper.selectList(probeWrapper)));
        LambdaQueryWrapper<WhLineEvent> eventWrapper = new LambdaQueryWrapper<>();
        eventWrapper.eq(WhLineEvent::getLineId, lineId).eq(WhLineEvent::getDeleteFlag, 0)
                .orderByDesc(WhLineEvent::getEventTime).last("limit 20");
        data.put("events", eventMaps(whLineEventMapper.selectList(eventWrapper)));
        return data;
    }

    // ==================================================================
    // 绑定
    // ==================================================================

    /**
     * 绑定关系分页。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> bindPage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLineBind> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLineBind> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineBind::getDeleteFlag, 0);
        if (hasText(safe.get("lineId"))) {
            wrapper.eq(WhLineBind::getLineId, toLong(safe.get("lineId")));
        }
        if (hasText(safe.get("groupId"))) {
            wrapper.eq(WhLineBind::getGroupId, toLong(safe.get("groupId")));
        }
        if (hasText(safe.get("bindType"))) {
            wrapper.eq(WhLineBind::getBindType, str(safe.get("bindType")));
        }
        if (hasText(safe.get("tenantId"))) {
            wrapper.eq(WhLineBind::getTenantId, toLong(safe.get("tenantId")));
        }
        wrapper.orderByDesc(WhLineBind::getId);
        Page<WhLineBind> result = whLineBindMapper.selectPage(page, wrapper);
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineBind bind : result.getRecords()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(bind.getId()));
            item.put("bindType", bind.getBindType());
            item.put("bindId", String.valueOf(bind.getBindId()));
            item.put("lineId", bind.getLineId() == null ? null : String.valueOf(bind.getLineId()));
            item.put("groupId", bind.getGroupId() == null ? null : String.valueOf(bind.getGroupId()));
            item.put("isDefault", bind.getIsDefault());
            item.put("tenantId", bind.getTenantId() == null ? null : String.valueOf(bind.getTenantId()));
            item.put("orgId", bind.getOrgId() == null ? null : String.valueOf(bind.getOrgId()));
            item.put("createTime", bind.getCreateTime());
            if (bind.getLineId() != null) {
                WhLine line = whLineMapper.selectById(bind.getLineId());
                item.put("lineCode", line == null ? null : line.getLineCode());
            }
            if (bind.getGroupId() != null) {
                WhLineGroup group = whLineGroupMapper.selectById(bind.getGroupId());
                item.put("groupCode", group == null ? null : group.getGroupCode());
            }
            list.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", list);
        return data;
    }

    /**
     * 新增绑定。
     *
     * @param body 入参
     * @return 绑定结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveBind(Map<String, Object> body) {
        if (body == null) {
            throw new IllegalStateException("请求参数不能为空");
        }
        String bindType = required(body.get("bindType"), "绑定类型不能为空").toUpperCase();
        if (!"SEAT".equals(bindType) && !"TASK".equals(bindType) && !"ORG".equals(bindType)) {
            throw new IllegalStateException("绑定类型只支持 SEAT/TASK/ORG");
        }
        Long bindId = toLong(body.get("bindId"));
        if (bindId == null) {
            throw new IllegalStateException("绑定对象 id 不能为空");
        }
        Long lineId = toLong(body.get("lineId"));
        Long groupId = toLong(body.get("groupId"));
        if ((lineId == null) == (groupId == null)) {
            throw new IllegalStateException("lineId 与 groupId 必须二选一");
        }
        Long tenantId = body.get("tenantId") == null ? 0L : toLong(body.get("tenantId"));
        if (lineId != null) {
            WhLine line = requireLine(lineId);
            if (line.getTenantId() != null && line.getTenantId() != 0L && !line.getTenantId().equals(tenantId)) {
                throw new IllegalStateException("线路与绑定租户不一致");
            }
        }
        if (groupId != null) {
            WhLineGroup group = whLineGroupMapper.selectById(groupId);
            if (group == null) {
                throw new IllegalStateException("主备组不存在");
            }
            if (group.getTenantId() != null && group.getTenantId() != 0L && !group.getTenantId().equals(tenantId)) {
                throw new IllegalStateException("主备组与绑定租户不一致");
            }
        }
        WhLineBind bind = new WhLineBind();
        bind.setBindType(bindType);
        bind.setBindId(bindId);
        bind.setLineId(lineId);
        bind.setGroupId(groupId);
        bind.setIsDefault(toInt(body.get("isDefault"), 1));
        bind.setTenantId(tenantId);
        bind.setOrgId(body.get("orgId") == null ? 0L : toLong(body.get("orgId")));
        LambdaQueryWrapper<WhLineBind> existWrapper = new LambdaQueryWrapper<>();
        existWrapper.eq(WhLineBind::getBindType, bindType)
                .eq(WhLineBind::getBindId, bindId)
                .eq(WhLineBind::getTenantId, tenantId)
                .eq(WhLineBind::getDeleteFlag, 0);
        if (lineId != null) {
            existWrapper.eq(WhLineBind::getLineId, lineId);
        } else {
            existWrapper.isNull(WhLineBind::getLineId);
        }
        if (groupId != null) {
            existWrapper.eq(WhLineBind::getGroupId, groupId);
        } else {
            existWrapper.isNull(WhLineBind::getGroupId);
        }
        existWrapper.last("limit 1");
        if (whLineBindMapper.selectOne(existWrapper) != null) {
            throw new IllegalStateException("该对象已绑定相同线路/主备组");
        }
        SecurityUserInfo user = currentUser();
        bind.setCreateBy(user == null ? null : user.getUserId());
        bind.setCreateTime(new java.util.Date());
        bind.setDeleteFlag(0);
        try {
            whLineBindMapper.insert(bind);
        } catch (Exception e) {
            throw new IllegalStateException("该对象已绑定相同线路/主备组");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", String.valueOf(bind.getId()));
        return data;
    }

    /**
     * 解绑。
     *
     * @param id 绑定 id
     */
    public void deleteBind(Long id) {
        WhLineBind bind = id == null ? null : whLineBindMapper.selectById(id);
        if (bind == null) {
            throw new IllegalStateException("绑定关系不存在");
        }
        whLineBindMapper.deleteById(id);
    }

    // ==================================================================
    // 线路成本费率
    // ==================================================================

    /**
     * 线路费率分页。
     *
     * @param params 查询条件
     * @return total + list
     */
    public Map<String, Object> ratePage(Map<String, Object> params) {
        Map<String, Object> safe = params == null ? new HashMap<>() : params;
        Page<WhLineRate> page = new Page<>(pageNum(safe), pageSize(safe));
        LambdaQueryWrapper<WhLineRate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineRate::getDeleteFlag, 0);
        if (hasText(safe.get("lineId"))) {
            wrapper.eq(WhLineRate::getLineId, toLong(safe.get("lineId")));
        }
        if (hasText(safe.get("tenantId"))) {
            wrapper.eq(WhLineRate::getTenantId, toLong(safe.get("tenantId")));
        }
        if (hasText(safe.get("status"))) {
            wrapper.eq(WhLineRate::getStatus, toInt(safe.get("status"), 1));
        }
        wrapper.orderByDesc(WhLineRate::getPriority).orderByDesc(WhLineRate::getId);
        Page<WhLineRate> result = whLineRateMapper.selectPage(page, wrapper);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", result.getTotal());
        data.put("list", rateMaps(result.getRecords()));
        return data;
    }

    /**
     * 新增/修改线路费率（成本价，仅平台端可见）。
     *
     * @param body 入参
     * @return 费率
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveRate(Map<String, Object> body) {
        if (body == null) {
            throw new IllegalStateException("请求参数不能为空");
        }
        Long id = toLong(body.get("id"));
        Long lineId = toLong(body.get("lineId"));
        requireLine(lineId);
        WhLineRate rate = id == null ? new WhLineRate() : whLineRateMapper.selectById(id);
        if (rate == null) {
            throw new IllegalStateException("费率不存在");
        }
        rate.setLineId(lineId);
        rate.setTenantId(body.get("tenantId") == null ? 0L : toLong(body.get("tenantId")));
        rate.setDirection(defaultText(body.get("direction"), "OUT"));
        rate.setBillUnit(defaultText(body.get("billUnit"), "SLICE6"));
        // 一期固定 6 秒切片，禁止配置 60；回滚走全局开关 line.billing.step
        rate.setBillStep(6);
        rate.setUnitPrice(decimal(body.get("unitPrice")));
        rate.setMinBillSec(toInt(body.get("minBillSec"), 30));
        rate.setMinCharge(decimal(body.get("minCharge")));
        rate.setCrossPeriod(defaultText(body.get("crossPeriod"), "SPLIT"));
        rate.setTimeFrom(defaultText(body.get("timeFrom"), null));
        rate.setTimeTo(defaultText(body.get("timeTo"), null));
        rate.setEffectiveFrom(sqlDate(body.get("effectiveFrom")));
        rate.setEffectiveTo(sqlDate(body.get("effectiveTo")));
        rate.setPriority(toInt(body.get("priority"), 0));
        rate.setStatus(toInt(body.get("status"), 1));
        rate.setRemark(str(body.get("remark")));
        SecurityUserInfo user = currentUser();
        java.util.Date now = new java.util.Date();
        if (rate.getId() == null) {
            rate.setCreateBy(user == null ? null : user.getUserId());
            rate.setCreateTime(now);
            rate.setDeleteFlag(0);
            whLineRateMapper.insert(rate);
        } else {
            rate.setUpdateBy(user == null ? null : user.getUserId());
            rate.setUpdateTime(now);
            whLineRateMapper.updateById(rate);
        }
        writeEvent(lineId, null, "RATE_CHANGE", "线路费率保存", user);
        return rateMaps(Collections.singletonList(rate)).get(0);
    }

    /**
     * 删除线路费率。
     *
     * @param id 费率 id
     */
    public void deleteRate(Long id) {
        WhLineRate rate = id == null ? null : whLineRateMapper.selectById(id);
        if (rate == null) {
            throw new IllegalStateException("费率不存在");
        }
        whLineRateMapper.deleteById(id);
        writeEvent(rate.getLineId(), null, "RATE_CHANGE", "线路费率删除", currentUser());
    }

    // ==================================================================
    // 内部方法
    // ==================================================================

    private List<Map<String, Object>> enrich(List<WhLine> lines) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (lines == null || lines.isEmpty()) {
            return list;
        }
        List<Long> ids = lineIds(lines);
        Map<Long, WhLineHealth> healthMap = healthMap(ids);
        Map<Long, List<WhLineNumber>> numberMap = numberMap(ids);
        Map<Long, WhPlatformAccount> accountMap = accountMap(lines);
        Map<Long, Map<String, Object>> callStats = callStats(ids);
        Map<Long, Map<String, Object>> usageStats = usageStats(ids);
        for (WhLine line : lines) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(line.getId()));
            item.put("lineCode", line.getLineCode());
            item.put("lineName", line.getLineName());
            item.put("lineType", line.getLineType());
            item.put("provider", line.getProvider());
            item.put("accountId", line.getAccountId() == null ? null : String.valueOf(line.getAccountId()));
            WhPlatformAccount account = line.getAccountId() == null ? null : accountMap.get(line.getAccountId());
            item.put("accountName", account == null ? null : account.getAccountName());
            item.put("appId", line.getAppId() == null ? null : String.valueOf(line.getAppId()));
            item.put("groupId", line.getGroupId() == null ? null : String.valueOf(line.getGroupId()));
            item.put("groupRole", line.getGroupRole());
            item.put("priority", line.getPriority());
            item.put("weight", line.getWeight());
            item.put("ownerType", line.getOwnerType());
            item.put("tenantId", line.getTenantId() == null ? null : String.valueOf(line.getTenantId()));
            item.put("orgId", line.getOrgId() == null ? null : String.valueOf(line.getOrgId()));
            item.put("orgName", line.getOrgName());
            item.put("ownerUserId", line.getOwnerUserId() == null ? null : String.valueOf(line.getOwnerUserId()));
            item.put("ownerUserName", line.getOwnerUserName());
            item.put("concurrencyLimit", line.getConcurrencyLimit());
            item.put("qpsLimit", line.getQpsLimit());
            item.put("region", line.getRegion());
            item.put("direction", line.getDirection());
            item.put("status", line.getStatus());
            item.put("remark", line.getRemark());
            item.put("createTime", line.getCreateTime());
            item.put("updateTime", line.getUpdateTime());

            WhLineHealth health = healthMap.get(line.getId());
            item.put("state", health == null || health.getState() == null
                    ? WhLineHealthService.STATE_UNKNOWN : health.getState());
            item.put("failRate", health == null ? BigDecimal.ZERO : health.getFailRate());
            item.put("avgRttMs", health == null ? null : health.getAvgRttMs());
            item.put("lastProbeTime", health == null ? null : health.getLastProbeTime());
            item.put("lastErrorMsg", health == null ? null : health.getLastErrorMsg());
            int concurrencyUsed = health == null || health.getConcurrencyUsed() == null ? 0 : health.getConcurrencyUsed();
            item.put("concurrencyUsed", concurrencyUsed);
            int limit = line.getConcurrencyLimit() == null ? 0 : line.getConcurrencyLimit();
            item.put("concurrencyUsagePercent", limit <= 0 ? 0
                    : Math.min(100, Math.round(concurrencyUsed * 100f / limit)));

            List<WhLineNumber> numbers = numberMap.getOrDefault(line.getId(), new ArrayList<>());
            String defaultNumber = null;
            for (WhLineNumber number : numbers) {
                if (Integer.valueOf(1).equals(number.getIsDefault())) {
                    defaultNumber = number.getPhoneNo();
                    break;
                }
            }
            if (defaultNumber == null && !numbers.isEmpty()) {
                defaultNumber = numbers.get(0).getPhoneNo();
            }
            item.put("defaultNumber", defaultNumber);
            item.put("numberCount", numbers.size());

            Map<String, Object> calls = callStats.get(line.getId());
            long todayCalls = calls == null ? 0 : num(calls.get("total"));
            long todayConnected = calls == null ? 0 : num(calls.get("connected"));
            item.put("todayCallCount", todayCalls);
            item.put("todayConnectedRate", todayCalls == 0 ? BigDecimal.ZERO
                    : new BigDecimal(todayConnected * 100).divide(new BigDecimal(todayCalls), 1, RoundingMode.HALF_UP));
            Map<String, Object> usage = usageStats.get(line.getId());
            item.put("todayCost", usage == null ? BigDecimal.ZERO : decimal(usage.get("lineCost")));
            list.add(item);
        }
        return list;
    }

    private Map<Long, WhLineHealth> healthMap(List<Long> lineIds) {
        Map<Long, WhLineHealth> map = new HashMap<>();
        if (lineIds == null || lineIds.isEmpty()) {
            return map;
        }
        LambdaQueryWrapper<WhLineHealth> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WhLineHealth::getLineId, lineIds);
        for (WhLineHealth health : whLineHealthMapper.selectList(wrapper)) {
            map.put(health.getLineId(), health);
        }
        return map;
    }

    private Map<Long, List<WhLineNumber>> numberMap(List<Long> lineIds) {
        Map<Long, List<WhLineNumber>> map = new HashMap<>();
        if (lineIds == null || lineIds.isEmpty()) {
            return map;
        }
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WhLineNumber::getLineId, lineIds).eq(WhLineNumber::getDeleteFlag, 0)
                .orderByDesc(WhLineNumber::getIsDefault).orderByAsc(WhLineNumber::getId);
        for (WhLineNumber number : whLineNumberMapper.selectList(wrapper)) {
            map.computeIfAbsent(number.getLineId(), key -> new ArrayList<>()).add(number);
        }
        return map;
    }

    private Map<Long, WhPlatformAccount> accountMap(List<WhLine> lines) {
        Set<Long> accountIds = new LinkedHashSet<>();
        for (WhLine line : lines) {
            if (line.getAccountId() != null) {
                accountIds.add(line.getAccountId());
            }
        }
        Map<Long, WhPlatformAccount> map = new HashMap<>();
        if (accountIds.isEmpty()) {
            return map;
        }
        for (WhPlatformAccount account : whPlatformAccountMapper.selectBatchIds(accountIds)) {
            map.put(account.getId(), account);
        }
        return map;
    }

    private Map<Long, Map<String, Object>> callStats(List<Long> lineIds) {
        Map<Long, Map<String, Object>> map = new HashMap<>();
        java.util.Date start = java.sql.Timestamp.valueOf(LocalDate.now().atStartOfDay());
        for (Map<String, Object> row : whCallRecordMapper.statByLine(lineIds, start)) {
            Long lineId = toLong(mapValue(row, "lineId"));
            if (lineId != null) {
                map.put(lineId, row);
            }
        }
        return map;
    }

    private Map<Long, Map<String, Object>> usageStats(List<Long> lineIds) {
        Map<Long, Map<String, Object>> map = new HashMap<>();
        for (Map<String, Object> row : whBillingUsageMapper.statByLine(lineIds, Date.valueOf(LocalDate.now()))) {
            Long lineId = toLong(mapValue(row, "lineId"));
            if (lineId != null) {
                map.put(lineId, row);
            }
        }
        return map;
    }

    private List<Long> lineIdsByState(String state) {
        LambdaQueryWrapper<WhLineHealth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineHealth::getState, state);
        List<Long> ids = new ArrayList<>();
        for (WhLineHealth health : whLineHealthMapper.selectList(wrapper)) {
            ids.add(health.getLineId());
        }
        if (WhLineHealthService.STATE_UNKNOWN.equals(state)) {
            // 从未拨测过的线路没有 health 行，也需要归入“未探测”
            LambdaQueryWrapper<WhLine> lineWrapper = new LambdaQueryWrapper<>();
            lineWrapper.eq(WhLine::getDeleteFlag, 0).select(WhLine::getId);
            for (WhLine line : whLineMapper.selectList(lineWrapper)) {
                if (!ids.contains(line.getId())) {
                    ids.add(line.getId());
                }
            }
        }
        return ids;
    }

    private Map<String, Object> groupMap(WhLineGroup group) {
        Map<String, Object> item = new LinkedHashMap<>();
        if (group == null) {
            return null;
        }
        item.put("id", String.valueOf(group.getId()));
        item.put("groupId", String.valueOf(group.getId()));
        item.put("groupCode", group.getGroupCode());
        item.put("groupName", group.getGroupName());
        item.put("tenantId", group.getTenantId() == null ? null : String.valueOf(group.getTenantId()));
        item.put("orgId", group.getOrgId() == null ? null : String.valueOf(group.getOrgId()));
        item.put("activeLineId", group.getActiveLineId() == null ? null : String.valueOf(group.getActiveLineId()));
        item.put("selectMode", group.getSelectMode());
        item.put("failoverMode", group.getFailoverMode());
        item.put("failbackMode", group.getFailbackMode());
        item.put("failThreshold", group.getFailThreshold());
        item.put("recoverThreshold", group.getRecoverThreshold());
        item.put("recoverStableSec", group.getRecoverStableSec());
        item.put("switchCooldownSec", group.getSwitchCooldownSec());
        item.put("lastSwitchTime", group.getLastSwitchTime());
        item.put("status", group.getStatus());
        item.put("remark", group.getRemark());
        List<WhLine> members = whLineSwitchService.membersOf(group.getId());
        List<Map<String, Object>> memberList = new ArrayList<>();
        for (WhLine line : members) {
            Map<String, Object> member = new LinkedHashMap<>();
            member.put("lineId", String.valueOf(line.getId()));
            member.put("lineCode", line.getLineCode());
            member.put("lineName", line.getLineName());
            member.put("role", line.getGroupRole());
            member.put("priority", line.getPriority());
            member.put("status", line.getStatus());
            member.put("state", whLineSwitchService.stateOf(line.getId()));
            memberList.add(member);
        }
        item.put("members", memberList);
        if (group.getActiveLineId() != null) {
            WhLine active = whLineMapper.selectById(group.getActiveLineId());
            item.put("activeLineCode", active == null ? null : active.getLineCode());
            item.put("activeLineName", active == null ? null : active.getLineName());
        }
        return item;
    }

    private List<Map<String, Object>> rateMaps(List<WhLineRate> rates) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineRate rate : rates) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(rate.getId()));
            item.put("lineId", String.valueOf(rate.getLineId()));
            item.put("tenantId", rate.getTenantId() == null ? null : String.valueOf(rate.getTenantId()));
            item.put("direction", rate.getDirection());
            item.put("billUnit", rate.getBillUnit());
            item.put("billStep", rate.getBillStep());
            item.put("unitPrice", rate.getUnitPrice());
            item.put("minBillSec", rate.getMinBillSec());
            item.put("minCharge", rate.getMinCharge());
            item.put("crossPeriod", rate.getCrossPeriod());
            item.put("timeFrom", rate.getTimeFrom());
            item.put("timeTo", rate.getTimeTo());
            item.put("effectiveFrom", rate.getEffectiveFrom());
            item.put("effectiveTo", rate.getEffectiveTo());
            item.put("priority", rate.getPriority());
            item.put("status", rate.getStatus());
            item.put("remark", rate.getRemark());
            list.add(item);
        }
        return list;
    }

    private List<Map<String, Object>> probeMaps(List<WhLineProbe> probes) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineProbe probe : probes) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(probe.getId()));
            item.put("lineId", String.valueOf(probe.getLineId()));
            item.put("probeNo", probe.getProbeNo());
            item.put("probeType", probe.getProbeType());
            item.put("triggerType", probe.getTriggerType());
            item.put("target", probe.getTarget());
            item.put("result", probe.getResult());
            item.put("rttMs", probe.getRttMs());
            item.put("errorCode", probe.getErrorCode());
            item.put("errorMsg", probe.getErrorMsg());
            item.put("cost", probe.getCost());
            item.put("operatorName", probe.getOperatorName());
            item.put("probeTime", probe.getProbeTime());
            list.add(item);
        }
        return list;
    }

    private List<Map<String, Object>> eventMaps(List<WhLineEvent> events) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (WhLineEvent event : events) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", String.valueOf(event.getId()));
            item.put("lineId", String.valueOf(event.getLineId()));
            item.put("groupId", event.getGroupId() == null ? null : String.valueOf(event.getGroupId()));
            item.put("eventType", event.getEventType());
            item.put("fromState", event.getFromState());
            item.put("toState", event.getToState());
            item.put("fromLineId", event.getFromLineId() == null ? null : String.valueOf(event.getFromLineId()));
            item.put("toLineId", event.getToLineId() == null ? null : String.valueOf(event.getToLineId()));
            item.put("reason", event.getReason());
            item.put("source", event.getSource());
            item.put("operatorName", event.getOperatorName());
            item.put("eventTime", event.getEventTime());
            list.add(item);
        }
        return list;
    }

    private void replaceNumbers(Long lineId, Object rawNumbers) {
        if (!(rawNumbers instanceof List)) {
            return;
        }
        List<?> numbers = (List<?>) rawNumbers;
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineNumber::getLineId, lineId).eq(WhLineNumber::getDeleteFlag, 0);
        for (WhLineNumber number : whLineNumberMapper.selectList(wrapper)) {
            whLineNumberMapper.deleteById(number.getId());
        }
        int defaultCount = 0;
        for (Object raw : numbers) {
            if (!(raw instanceof Map)) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> item = (Map<String, Object>) raw;
            String phoneNo = str(item.get("phoneNo"));
            if (phoneNo == null || phoneNo.trim().isEmpty()) {
                continue;
            }
            int isDefault = toInt(item.get("isDefault"), 0);
            if (isDefault == 1) {
                defaultCount++;
            }
            WhLineNumber number = new WhLineNumber();
            number.setLineId(lineId);
            number.setPhoneNo(phoneNo.trim());
            number.setNumberType(defaultText(item.get("numberType"), inferNumberType(phoneNo)));
            number.setAreaCode(str(item.get("areaCode")));
            number.setIsDefault(isDefault);
            number.setBindSeatId(toLong(item.get("bindSeatId")));
            number.setMaxConcurrency(toInt(item.get("maxConcurrency"), 0));
            number.setStatus(toInt(item.get("status"), 1));
            number.setRemark(str(item.get("remark")));
            number.setCreateTime(new java.util.Date());
            number.setDeleteFlag(0);
            whLineNumberMapper.insert(number);
        }
        if (defaultCount > 1) {
            throw new IllegalStateException("默认外显只能设置一个号码");
        }
    }

    private void clearDefaultNumber(Long lineId) {
        LambdaQueryWrapper<WhLineNumber> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhLineNumber::getLineId, lineId)
                .eq(WhLineNumber::getIsDefault, 1)
                .eq(WhLineNumber::getDeleteFlag, 0);
        for (WhLineNumber number : whLineNumberMapper.selectList(wrapper)) {
            number.setIsDefault(0);
            whLineNumberMapper.updateById(number);
        }
    }

    private String inferNumberType(String phoneNo) {
        if (phoneNo == null) {
            return "DID";
        }
        if (phoneNo.matches("^1[3-9]\\d{9}$")) {
            return "MOBILE";
        }
        if (phoneNo.matches("^[48]00\\d{7}$")) {
            return "400";
        }
        return "DID";
    }

    private Object maskProtocol(String protocolJson) {
        if (protocolJson == null || protocolJson.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject json = JSON.parseObject(protocolJson);
            for (String key : new ArrayList<>(json.keySet())) {
                String lower = key.toLowerCase();
                if (lower.contains("secret") || lower.contains("password")
                        || lower.contains("token") || lower.contains("accesskey")) {
                    json.put(key, "******");
                }
            }
            return json;
        } catch (Exception e) {
            return "******";
        }
    }

    private WhLine requireLine(Long id) {
        WhLine line = id == null ? null : whLineMapper.selectById(id);
        if (line == null) {
            // 线路不存在属于「找不到」而非系统故障，返回 404 业务码
            throw new com.huake.erp.wh.support.WhBizException(404, "线路不存在");
        }
        return line;
    }

    private void writeEvent(Long lineId, Long groupId, String eventType, String reason, SecurityUserInfo user) {
        if (lineId == null) {
            return;
        }
        WhLine line = whLineMapper.selectById(lineId);
        WhLineEvent event = new WhLineEvent();
        event.setLineId(lineId);
        event.setGroupId(groupId);
        event.setEventType(eventType);
        event.setReason(reason);
        event.setSource("MANUAL");
        event.setOperatorId(user == null ? null : user.getUserId());
        event.setOperatorName(user == null ? null : user.getRealName());
        event.setEventTime(new java.util.Date());
        event.setTenantId(line == null || line.getTenantId() == null ? 0L : line.getTenantId());
        event.setDeleteFlag(0);
        whLineEventMapper.insert(event);
    }

    private List<Long> lineIds(List<WhLine> lines) {
        List<Long> ids = new ArrayList<>();
        for (WhLine line : lines) {
            if (line.getId() != null) {
                ids.add(line.getId());
            }
        }
        return ids;
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private long pageNum(Map<String, Object> params) {
        return Math.max(1, toInt(params.get("pageNum"), 1));
    }

    private long pageSize(Map<String, Object> params) {
        int size = toInt(params.get("pageSize"), 20);
        return Math.min(200, Math.max(1, size));
    }

    private boolean hasText(Object value) {
        return value != null && !value.toString().trim().isEmpty();
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    private Long toLong(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer toInt(Object value, Integer defaultValue) {
        if (value == null || value.toString().trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String defaultText(Object value, String defaultValue) {
        return value == null || value.toString().trim().isEmpty() ? defaultValue : value.toString().trim();
    }

    private String required(Object value, String message) {
        if (value == null || value.toString().trim().isEmpty()) {
            throw new IllegalStateException(message);
        }
        return value.toString().trim();
    }

    private java.sql.Date sqlDate(Object value) {
        if (value == null || value.toString().trim().isEmpty()) {
            return null;
        }
        String text = value.toString().trim();
        try {
            return java.sql.Date.valueOf(text.length() > 10 ? text.substring(0, 10) : text);
        } catch (Exception e) {
            return null;
        }
    }

    private Object mapValue(Map<String, Object> row, String key) {
        if (row == null) {
            return null;
        }
        Object value = row.get(key);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return row.get(key.replaceAll("([A-Z])", "_$1").toLowerCase());
    }

    private long num(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return value == null ? 0 : Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        try {
            return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
