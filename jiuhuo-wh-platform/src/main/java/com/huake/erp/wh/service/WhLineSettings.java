package com.huake.erp.wh.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.entity.WhConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 线路能力开关与参数。
 *
 * <p>所有配置都落在 {@code wh_config}：租户级优先，取不到再取全局（tenant_id=0）。
 * 线路能力默认全部关闭/保守，升级后不改变存量拨号与计费行为。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
@Slf4j
public class WhLineSettings {

    /** 选路总开关，默认关闭 */
    public static final String KEY_ROUTING_ENABLED = "line.routing.enabled";

    /** 计费切片步长（6/60），默认 6 */
    public static final String KEY_BILLING_STEP = "line.billing.step";

    /** 巡检开关，默认开启（没有线路时是空转） */
    public static final String KEY_PROBE_ENABLED = "line.probe.enabled";

    /** 巡检间隔（秒），最小 60 */
    public static final String KEY_PROBE_INTERVAL = "line.probe.interval.sec";

    /** 试呼拨测开关，默认关闭 */
    public static final String KEY_TEST_CALL_ENABLED = "line.probe.testCall.enabled";

    @Resource
    private WhConfigMapper whConfigMapper;

    /**
     * 选路总开关：默认 false，按租户灰度打开。
     *
     * @param tenantId 租户，可为空
     * @return 是否启用线路选路
     */
    public boolean routingEnabled(Long tenantId) {
        return "true".equalsIgnoreCase(value(KEY_ROUTING_ENABLED, tenantId, "false"));
    }

    /**
     * 计费切片步长：只允许 6 或 60，默认 6。
     *
     * <p>60 是回滚开关，用于把新话单退回旧的「不足一分钟按一分钟」口径；
     * 历史话单不重算。</p>
     *
     * @return 6 或 60
     */
    public int billingStep() {
        String raw = value(KEY_BILLING_STEP, null, "6");
        try {
            int step = Integer.parseInt(raw.trim());
            if (step == 60) {
                // 显式配置 60 表示运营主动回退旧分钟口径
                return 60;
            }
            if (step != 6) {
                log.warn("配置 {}={} 非法，已纠正为 6 秒（生效值 6）", KEY_BILLING_STEP, raw);
                return 6;
            }
            return 6;
        } catch (NumberFormatException e) {
            log.warn("配置 {}={} 不是数字，已纠正为 6 秒（生效值 6）", KEY_BILLING_STEP, raw);
            return 6;
        }
    }

    /**
     * 是否启用定时巡检。
     */
    public boolean probeEnabled() {
        return "true".equalsIgnoreCase(value(KEY_PROBE_ENABLED, null, "true"));
    }

    /**
     * 巡检间隔（秒），最小 60，默认 300。
     */
    public int probeIntervalSec() {
        String raw = value(KEY_PROBE_INTERVAL, null, "300");
        try {
            int sec = Integer.parseInt(raw.trim());
            return Math.max(60, sec);
        } catch (NumberFormatException e) {
            return 300;
        }
    }

    /**
     * 是否允许试呼拨测（会产生真实通话费用）。
     */
    public boolean testCallEnabled() {
        return "true".equalsIgnoreCase(value(KEY_TEST_CALL_ENABLED, null, "false"));
    }

    /**
     * 读取配置：租户级优先，其次全局。
     *
     * @param key 配置键
     * @param tenantId 租户，可为空
     * @param defaultValue 默认值
     * @return 配置值
     */
    public String value(String key, Long tenantId, String defaultValue) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            if (tenantId != null && tenantId > 0) {
                WhConfig tenantConfig = select(key, tenantId);
                if (tenantConfig != null && hasText(tenantConfig.getConfigValue())) {
                    return tenantConfig.getConfigValue().trim();
                }
            }
            WhConfig globalConfig = select(key, 0L);
            if (globalConfig != null && hasText(globalConfig.getConfigValue())) {
                return globalConfig.getConfigValue().trim();
            }
            return defaultValue;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private WhConfig select(String key, Long tenantId) {
        LambdaQueryWrapper<WhConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhConfig::getConfigKey, key)
                .eq(WhConfig::getTenantId, tenantId)
                .last("limit 1");
        return whConfigMapper.selectOne(wrapper);
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
