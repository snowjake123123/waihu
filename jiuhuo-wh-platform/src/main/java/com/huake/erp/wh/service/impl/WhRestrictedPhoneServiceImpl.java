package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.model.base.response.BaseResult;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhOperationAuditMapper;
import com.huake.erp.wh.dao.mapper.WhRestrictedPhoneMapper;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.entity.WhOperationAudit;
import com.huake.erp.wh.entity.WhRestrictedPhone;
import com.huake.erp.wh.platform.WhPlatformResolver;
import com.huake.erp.wh.service.WhRestrictedPhoneService;
import com.huake.erp.wh.support.WhPhoneUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 受限电话 Service 实现
 *
 * @author mcf
 * @since 2026-12-10
 */
@Service
@Slf4j
public class WhRestrictedPhoneServiceImpl implements WhRestrictedPhoneService {

    /** 拨号策略配置键：WARN 提醒后可强制拨 / BLOCK 直接拦截 */
    public static final String CONFIG_KEY_STRATEGY = "wh.restricted.dial.strategy";

    /** 默认策略：提醒后可强制拨 */
    private static final String STRATEGY_WARN = "WARN";

    private static final String STRATEGY_BLOCK = "BLOCK";

    private static final String STATUS_ACTIVE = "ACTIVE";

    private static final String STATUS_RELEASED = "RELEASED";

    @Resource
    private WhRestrictedPhoneMapper whRestrictedPhoneMapper;

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhOperationAuditMapper whOperationAuditMapper;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    @Override
    public BaseResult<Page<WhRestrictedPhone>> page(Map<String, Object> params) {
        int pageNum = params.get("pageNum") != null ? Integer.parseInt(params.get("pageNum").toString()) : 1;
        int pageSize = params.get("pageSize") != null ? Integer.parseInt(params.get("pageSize").toString()) : 10;
        LambdaQueryWrapper<WhRestrictedPhone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhRestrictedPhone::getDeleteFlag, 0);
        if (hasText(params.get("status"))) {
            wrapper.eq(WhRestrictedPhone::getStatus, params.get("status").toString());
        }
        if (hasText(params.get("keyword"))) {
            String kw = params.get("keyword").toString().trim();
            String digits = kw.replaceAll("[^0-9]", "");
            wrapper.and(w -> {
                if (digits.length() >= 4) {
                    // 号码按后 8 位模糊匹配：页面只展示脱敏号码，用户仍能凭尾号搜到
                    w.like(WhRestrictedPhone::getPhoneSuffix, WhPhoneUtil.suffix(digits));
                }
                w.or().like(WhRestrictedPhone::getCompanyName, kw)
                        .or().like(WhRestrictedPhone::getContactName, kw)
                        .or().like(WhRestrictedPhone::getRestrictReason, kw);
            });
        }
        wrapper.orderByDesc(WhRestrictedPhone::getEffectiveTime).orderByDesc(WhRestrictedPhone::getCreateTime);
        Page<WhRestrictedPhone> page = whRestrictedPhoneMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        // 明文号码不出接口：列表统一改为脱敏展示
        for (WhRestrictedPhone row : page.getRecords()) {
            row.setPhone(WhPhoneUtil.mask(row.getPhone()));
            row.setPhoneSuffix(null);
        }
        return BaseResult.ofSuccess(page);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<WhRestrictedPhone> save(WhRestrictedPhone req) {
        if (req == null || !StringUtils.hasText(req.getPhone())) {
            return BaseResult.ofFail(4600, "请输入受限号码");
        }
        String phone = WhPhoneUtil.normalize(req.getPhone());
        if (phone == null) {
            return BaseResult.ofFail(4600, "号码格式不正确，请输入 11 位手机号或带区号的固话/400 号码");
        }
        SecurityUserInfo user = currentUser();
        String operatorName = user == null ? "系统" : user.getRealName();

        if (req.getId() == null) {
            // 同租户内同号码只保留一条生效中的记录，重复添加直接提示，避免台账被灌重
            LambdaQueryWrapper<WhRestrictedPhone> existWrapper = new LambdaQueryWrapper<>();
            existWrapper.eq(WhRestrictedPhone::getPhone, phone)
                    .eq(WhRestrictedPhone::getStatus, STATUS_ACTIVE)
                    .eq(WhRestrictedPhone::getDeleteFlag, 0)
                    .last("limit 1");
            WhRestrictedPhone exist = whRestrictedPhoneMapper.selectOne(existWrapper);
            if (exist != null) {
                return BaseResult.ofFail(4601, "该号码已在受限电话名单中（" + WhPhoneUtil.mask(phone) + "）");
            }
            WhRestrictedPhone entity = new WhRestrictedPhone();
            entity.setPhone(phone);
            entity.setPhoneSuffix(WhPhoneUtil.suffix(phone));
            entity.setCompanyName(trim(req.getCompanyName()));
            entity.setContactName(trim(req.getContactName()));
            entity.setRestrictReason(trim(req.getRestrictReason()));
            entity.setSource(StringUtils.hasText(req.getSource()) ? req.getSource() : "MANUAL");
            entity.setOperatorId(user == null ? null : user.getUserId());
            entity.setOperatorName(operatorName);
            entity.setEffectiveTime(req.getEffectiveTime() == null ? new Date() : req.getEffectiveTime());
            entity.setStatus(STATUS_ACTIVE);
            whRestrictedPhoneMapper.insert(entity);
            writeAudit("RESTRICTED_ADD", entity.getId(), "新增受限号码 " + WhPhoneUtil.mask(phone)
                    + "，原因：" + (entity.getRestrictReason() == null ? "-" : entity.getRestrictReason()));
            return BaseResult.ofSuccess(maskCopy(entity));
        }

        WhRestrictedPhone current = whRestrictedPhoneMapper.selectById(req.getId());
        if (current == null) {
            return BaseResult.ofFail(4602, "受限记录不存在或已删除");
        }
        if (STATUS_RELEASED.equals(current.getStatus())) {
            return BaseResult.ofFail(4603, "该号码已解除受限，如需重新限制请新增一条记录");
        }
        WhRestrictedPhone patch = new WhRestrictedPhone();
        patch.setId(current.getId());
        patch.setCompanyName(trim(req.getCompanyName()));
        patch.setContactName(trim(req.getContactName()));
        patch.setRestrictReason(trim(req.getRestrictReason()));
        if (StringUtils.hasText(req.getPhone()) && !phone.equals(current.getPhone())) {
            patch.setPhone(phone);
            patch.setPhoneSuffix(WhPhoneUtil.suffix(phone));
        }
        whRestrictedPhoneMapper.updateById(patch);
        writeAudit("RESTRICTED_EDIT", current.getId(), "编辑受限号码 " + WhPhoneUtil.mask(phone));
        return BaseResult.ofSuccess(maskCopy(whRestrictedPhoneMapper.selectById(current.getId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Integer> release(Long id, String remark) {
        WhRestrictedPhone current = id == null ? null : whRestrictedPhoneMapper.selectById(id);
        if (current == null) {
            return BaseResult.ofFail(4602, "受限记录不存在或已删除");
        }
        if (STATUS_RELEASED.equals(current.getStatus())) {
            return BaseResult.ofFail(4603, "该号码已解除受限");
        }
        SecurityUserInfo user = currentUser();
        WhRestrictedPhone patch = new WhRestrictedPhone();
        patch.setId(current.getId());
        patch.setStatus(STATUS_RELEASED);
        patch.setReleaseTime(new Date());
        patch.setReleaseBy(user == null ? null : user.getUserId());
        patch.setReleaseByName(user == null ? "系统" : user.getRealName());
        patch.setReleaseRemark(trim(remark));
        whRestrictedPhoneMapper.updateById(patch);
        // 解除必须留痕：谁解除、什么时候、为什么
        writeAudit("RESTRICTED_RELEASE", current.getId(),
                "解除受限号码 " + WhPhoneUtil.mask(current.getPhone()) + "，说明：" + (remark == null || remark.trim().isEmpty() ? "-" : remark));
        return BaseResult.ofSuccess(1);
    }

    @Override
    public Map<String, Object> strategyInfo() {
        String strategy = currentStrategy();
        Map<String, Object> info = new LinkedHashMap<>(4);
        info.put("strategy", strategy);
        info.put("label", STRATEGY_BLOCK.equals(strategy) ? "直接拦截" : "提醒后可强制拨");
        info.put("desc", STRATEGY_BLOCK.equals(strategy)
                ? "命中受限电话的号码将无法发起外呼，需先解除限制"
                : "命中受限电话时先提示坐席，确认后可继续强制拨打");
        return info;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BaseResult<Map<String, Object>> saveStrategy(String strategy) {
        String value = StringUtils.hasText(strategy) ? strategy.trim().toUpperCase() : "";
        if (!STRATEGY_WARN.equals(value) && !STRATEGY_BLOCK.equals(value)) {
            return BaseResult.ofFail(4600, "策略只能是 WARN（提醒后可强制拨）或 BLOCK（直接拦截）");
        }
        Long tenantId = whPlatformResolver.currentTenantId();
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhConfig::getConfigKey, CONFIG_KEY_STRATEGY);
        if (tenantId != null) {
            wrapper.eq(WhConfig::getTenantId, tenantId);
        }
        wrapper.last("limit 1");
        WhConfig exist = whConfigMapper.selectOne(wrapper);
        WhConfig config = new WhConfig();
        if (exist != null) {
            config.setId(exist.getId());
        } else {
            config.setConfigKey(CONFIG_KEY_STRATEGY);
            config.setTenantId(tenantId);
        }
        config.setConfigValue(value);
        config.setUpdatedTime(new Date());
        if (exist == null) {
            whConfigMapper.insert(config);
        } else {
            whConfigMapper.updateById(config);
        }
        writeAudit("RESTRICTED_STRATEGY", null, "受限电话策略调整为 " + value);
        return BaseResult.ofSuccess(strategyInfo());
    }

    @Override
    public WhRestrictedPhone findActiveByPhone(String phone) {
        String normalized = WhPhoneUtil.normalize(phone);
        if (normalized == null) {
            return null;
        }
        LambdaQueryWrapper<WhRestrictedPhone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhRestrictedPhone::getPhone, normalized)
                .eq(WhRestrictedPhone::getStatus, STATUS_ACTIVE)
                .eq(WhRestrictedPhone::getDeleteFlag, 0)
                .last("limit 1");
        return whRestrictedPhoneMapper.selectOne(wrapper);
    }

    @Override
    public Map<String, WhRestrictedPhone> activeBySuffix() {
        LambdaQueryWrapper<WhRestrictedPhone> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhRestrictedPhone::getStatus, STATUS_ACTIVE)
                .eq(WhRestrictedPhone::getDeleteFlag, 0);
        List<WhRestrictedPhone> list = whRestrictedPhoneMapper.selectList(wrapper);
        Map<String, WhRestrictedPhone> map = new HashMap<>(Math.max(16, list.size() * 2));
        for (WhRestrictedPhone row : list) {
            map.put(WhPhoneUtil.suffix(row.getPhone()), row);
        }
        return map;
    }

    /**
     * 当前策略：租户配置 → 全局默认 → WARN
     */
    private String currentStrategy() {
        String value = whPlatformResolver.config(CONFIG_KEY_STRATEGY, STRATEGY_WARN);
        if (value == null) {
            return STRATEGY_WARN;
        }
        String v = value.trim().toUpperCase();
        return STRATEGY_BLOCK.equals(v) ? STRATEGY_BLOCK : STRATEGY_WARN;
    }

    private void writeAudit(String bizType, Long bizId, String detail) {
        try {
            SecurityUserInfo user = currentUser();
            WhOperationAudit audit = new WhOperationAudit();
            audit.setBizType(bizType);
            audit.setBizId(bizId);
            audit.setOperatorId(user == null ? null : user.getUserId());
            audit.setOperatorName(user == null ? "系统" : user.getRealName());
            audit.setActionDetail(detail);
            audit.setOperateTime(new Date());
            whOperationAuditMapper.insert(audit);
        } catch (Exception e) {
            // 审计失败不影响主流程，但要留日志便于补录
            log.warn("受限电话审计写入失败: {}", e.getMessage());
        }
    }

    private WhRestrictedPhone maskCopy(WhRestrictedPhone source) {
        if (source == null) {
            return null;
        }
        WhRestrictedPhone copy = new WhRestrictedPhone();
        copy.setId(source.getId());
        copy.setPhone(WhPhoneUtil.mask(source.getPhone()));
        copy.setCompanyName(source.getCompanyName());
        copy.setContactName(source.getContactName());
        copy.setRestrictReason(source.getRestrictReason());
        copy.setSource(source.getSource());
        copy.setOperatorName(source.getOperatorName());
        copy.setEffectiveTime(source.getEffectiveTime());
        copy.setStatus(source.getStatus());
        return copy;
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasText(Object value) {
        return value != null && StringUtils.hasText(value.toString());
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
