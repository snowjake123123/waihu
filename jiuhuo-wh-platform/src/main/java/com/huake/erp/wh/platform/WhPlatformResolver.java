package com.huake.erp.wh.platform;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.context.TenantIgnoreContext;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhConfigMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAccountMapper;
import com.huake.erp.wh.dao.mapper.WhPlatformAppMapper;
import com.huake.erp.wh.entity.WhConfig;
import com.huake.erp.wh.entity.WhPlatformAccount;
import com.huake.erp.wh.entity.WhPlatformApp;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 外呼平台配置解析器：按「租户 + 组织」解析出真正生效的线路配置。
 *
 * <p>解析顺序（逐级回退，保证升级后老数据仍可用）：</p>
 * <ol>
 *     <li>{@code wh_platform_app}：组织级应用（org_id 精确匹配）→ 租户级应用（org_id = 0）；</li>
 *     <li>{@code wh_config}：按 tenant_id 过滤的租户级 key-value（历史配置）；</li>
 *     <li>{@code wh_config}：不带租户条件的全局配置（兜底）；</li>
 *     <li>调用方给出的默认值。</li>
 * </ol>
 *
 * <p>租户/组织上下文优先取 {@link #bind(Long, Long)} 设置的线程变量（异步/回调场景），
 * 未设置时取当前登录用户。</p>
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
public class WhPlatformResolver {

    private static final ThreadLocal<Long[]> CONTEXT = new ThreadLocal<>();

    private static final String PROVIDER_TENCENT = "TENCENT_TCCC";

    private static final String PROVIDER_ALI = "ALI_CCC";

    private static final String PROVIDER_GENERIC = "GENERIC_HTTP";

    @Resource
    private WhConfigMapper whConfigMapper;

    @Resource
    private WhPlatformAppMapper whPlatformAppMapper;

    @Resource
    private WhPlatformAccountMapper whPlatformAccountMapper;

    /**
     * 绑定当前线程的租户与组织（供异步任务、平台回调使用）。
     *
     * @param tenantId 租户
     * @param orgId 组织，可为空
     */
    public static void bind(Long tenantId, Long orgId) {
        CONTEXT.set(new Long[]{tenantId, orgId == null ? 0L : orgId});
    }

    /**
     * 当前线程显式绑定的租户，未绑定返回 null。
     * 供租户插件判断：回调/定时任务这类无登录态入口绑定后必须按租户过滤。
     */
    public static Long boundTenantId() {
        Long[] ctx = CONTEXT.get();
        return ctx == null ? null : ctx[0];
    }

    /**
     * 清理线程变量，避免线程池复用污染。
     */
    public static void clear() {
        CONTEXT.remove();
    }

    /**
     * 当前租户：线程变量优先，其次当前登录用户。
     *
     * @return 租户 id，取不到返回 null
     */
    public Long currentTenantId() {
        Long[] ctx = CONTEXT.get();
        if (ctx != null && ctx[0] != null) {
            return ctx[0];
        }
        SecurityUserInfo user = currentUser();
        return user == null ? null : user.getTenantId();
    }

    /**
     * 当前组织：线程变量优先，其次当前登录用户。
     *
     * @return 组织 id，取不到返回 0
     */
    public Long currentOrgId() {
        Long[] ctx = CONTEXT.get();
        if (ctx != null && ctx[1] != null) {
            return ctx[1];
        }
        SecurityUserInfo user = currentUser();
        if (user == null || user.getOrgId() == null) {
            return 0L;
        }
        return user.getOrgId();
    }

    /**
     * 当前租户/组织绑定的外呼应用：组织级优先，未命中再取租户级。
     *
     * @return 应用信息，未配置返回 null
     */
    public WhPlatformApp currentApp() {
        Long tenantId = currentTenantId();
        if (tenantId == null || tenantId <= 0) {
            return null;
        }
        Long orgId = currentOrgId();
        if (orgId != null && orgId > 0) {
            WhPlatformApp orgApp = selectApp(tenantId, orgId);
            if (orgApp != null) {
                return orgApp;
            }
        }
        return selectApp(tenantId, 0L);
    }

    /**
     * 应用所属云账号。
     *
     * @param app 应用
     * @return 云账号，未配置返回 null
     */
    public WhPlatformAccount accountOf(WhPlatformApp app) {
        if (app == null || app.getAccountId() == null) {
            return null;
        }
        return whPlatformAccountMapper.selectById(app.getAccountId());
    }

    /**
     * 当前生效的线路商类型。
     *
     * @return MOCK / ALI_CCC / TENCENT_TCCC / GENERIC_HTTP
     */
    public String provider() {
        WhPlatformApp app = currentApp();
        if (app != null && app.getProvider() != null && !app.getProvider().trim().isEmpty()) {
            return normalizeProvider(app.getProvider());
        }
        return normalizeProvider(rawConfig("platform.type", currentTenantId(), "MOCK"));
    }

    /**
     * 解析一个线路配置项。
     *
     * @param key 配置键，如 platform.tencent.sdkAppId
     * @param defaultValue 默认值
     * @return 解析后的配置值
     */
    public String config(String key, String defaultValue) {
        WhPlatformApp app = currentApp();
        if (app != null) {
            String fromApp = fromApp(app, key);
            if (hasText(fromApp)) {
                return fromApp.trim();
            }
        }
        String fromConfig = rawConfig(key, currentTenantId(), null);
        if (hasText(fromConfig)) {
            return fromConfig.trim();
        }
        return defaultValue;
    }

    /**
     * 指定租户读取配置：登录态/回调等没有绑定租户上下文的场景使用
     *
     * @param tenantId     租户 id，为空时只取全局配置
     * @param key          配置键
     * @param defaultValue 缺省值
     * @return 配置值
     */
    public String config(Long tenantId, String key, String defaultValue) {
        String fromConfig = rawConfig(key, tenantId, null);
        if (hasText(fromConfig)) {
            return fromConfig.trim();
        }
        return defaultValue;
    }

    /**
     * 当前线路绑定关系摘要，供前端展示。
     *
     * @return 摘要
     */
    public Map<String, Object> describe() {
        Map<String, Object> result = new LinkedHashMap<>();
        Long tenantId = currentTenantId();
        Long orgId = currentOrgId();
        WhPlatformApp app = currentApp();
        WhPlatformAccount account = accountOf(app);
        result.put("tenantId", tenantId);
        result.put("orgId", orgId);
        result.put("provider", provider());
        result.put("bound", app != null);
        if (app != null) {
            result.put("appId", app.getAppId());
            result.put("appName", app.getAppName());
            result.put("appOrgId", app.getOrgId());
            result.put("seatQuota", app.getSeatQuota());
            result.put("seatUsed", app.getSeatUsed());
        }
        if (account != null) {
            result.put("accountName", account.getAccountName());
            result.put("accountProvider", account.getProvider());
        }
        return result;
    }

    private WhPlatformApp selectApp(Long tenantId, Long orgId) {
        LambdaQueryWrapper<WhPlatformApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WhPlatformApp::getTenantId, tenantId)
                .eq(WhPlatformApp::getOrgId, orgId)
                .eq(WhPlatformApp::getStatus, 1)
                .eq(WhPlatformApp::getDeleteFlag, 0)
                .orderByAsc(WhPlatformApp::getId)
                .last("limit 1");
        return whPlatformAppMapper.selectOne(wrapper);
    }

    /**
     * 应用/账号字段到配置键的映射。
     */
    private String fromApp(WhPlatformApp app, String key) {
        boolean tencent = PROVIDER_TENCENT.equals(app.getProvider());
        boolean ali = PROVIDER_ALI.equals(app.getProvider());
        boolean generic = PROVIDER_GENERIC.equals(app.getProvider());
        WhPlatformAccount account = null;
        switch (key) {
            case "platform.type":
                return app.getProvider();
            case "platform.tencent.sdkAppId":
                return tencent ? app.getAppId() : null;
            case "platform.tencent.staffId":
                return tencent ? app.getStaffId() : null;
            case "platform.tencent.staffMobile":
                return tencent ? app.getStaffMobile() : null;
            case "platform.tencent.caller":
                return tencent ? app.getCaller() : null;
            case "platform.tencent.action":
                return tencent ? app.getApiAction() : null;
            case "platform.tencent.version":
                return tencent ? app.getApiVersion() : null;
            case "platform.tencent.forceUseMobile":
                return tencent ? String.valueOf(app.getForceUseMobile() == null || app.getForceUseMobile() == 1) : null;
            case "platform.tencent.secretId":
                account = accountOf(app);
                return tencent && account != null ? account.getAccessKey() : null;
            case "platform.tencent.secretKey":
                account = accountOf(app);
                return tencent && account != null ? account.getAccessSecret() : null;
            case "platform.tencent.region":
                account = accountOf(app);
                return tencent && account != null ? account.getRegion() : null;
            case "platform.tencent.endpoint":
                account = accountOf(app);
                return tencent && account != null ? account.getEndpoint() : null;
            case "platform.ali.instanceId":
                return ali ? app.getAppId() : null;
            case "platform.ali.userId":
                return ali ? app.getStaffId() : null;
            case "platform.ali.skillGroupId":
                return ali ? app.getExtraJson() : null;
            case "platform.ali.caller":
                return ali ? app.getCaller() : null;
            case "platform.accessKeyId":
                account = accountOf(app);
                return ali && account != null ? account.getAccessKey() : null;
            case "platform.accessKeySecret":
                account = accountOf(app);
                return ali && account != null ? account.getAccessSecret() : null;
            case "platform.regionId":
                account = accountOf(app);
                return ali && account != null ? account.getRegion() : null;
            case "platform.generic.url":
                return generic ? app.getAppId() : null;
            default:
                return null;
        }
    }

    /**
     * 只读全局配置（tenant_id = 0）。
     *
     * <p>用于回调签名密钥等「平台级、不可被租户覆盖」的配置，避免租户把全局密钥改成自己的值，
     * 进而伪造其它租户的回调。</p>
     *
     * @param key 配置键
     * @param defaultValue 默认值
     * @return 全局配置值
     */
    public String globalConfig(String key, String defaultValue) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            LambdaQueryWrapper<WhConfig> globalWrapper = new LambdaQueryWrapper<>();
            globalWrapper.eq(WhConfig::getConfigKey, key)
                    .eq(WhConfig::getTenantId, 0L)
                    .last("limit 1");
            WhConfig globalConfig = whConfigMapper.selectOne(globalWrapper);
            if (globalConfig != null && hasText(globalConfig.getConfigValue())) {
                return globalConfig.getConfigValue();
            }
            return defaultValue;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    /**
     * 查 wh_config：先按租户过滤，查不到再查全局（兼容历史数据）。
     *
     * <p>wh_config 仍是受租户拦截器保护的表（其它模块依赖该保护），这里用
     * {@link TenantIgnoreContext} 临时忽略，再由本方法显式按 tenantId 过滤。</p>
     */
    private String rawConfig(String key, Long tenantId, String defaultValue) {
        boolean ignoredBefore = TenantIgnoreContext.isIgnored();
        try {
            TenantIgnoreContext.setIgnore(true);
            if (tenantId != null && tenantId > 0) {
                LambdaQueryWrapper<WhConfig> tenantWrapper = new LambdaQueryWrapper<>();
                tenantWrapper.eq(WhConfig::getConfigKey, key)
                        .eq(WhConfig::getTenantId, tenantId)
                        .last("limit 1");
                WhConfig tenantConfig = whConfigMapper.selectOne(tenantWrapper);
                if (tenantConfig != null && hasText(tenantConfig.getConfigValue())) {
                    return tenantConfig.getConfigValue();
                }
            }
            // 全局兜底必须限定 tenant_id = 0，否则可能命中任意租户的同名配置
            LambdaQueryWrapper<WhConfig> globalWrapper = new LambdaQueryWrapper<>();
            globalWrapper.eq(WhConfig::getConfigKey, key)
                    .eq(WhConfig::getTenantId, 0L)
                    .last("limit 1");
            WhConfig globalConfig = whConfigMapper.selectOne(globalWrapper);
            if (globalConfig != null && hasText(globalConfig.getConfigValue())) {
                return globalConfig.getConfigValue();
            }
            return defaultValue;
        } finally {
            TenantIgnoreContext.setIgnore(ignoredBefore);
        }
    }

    private String normalizeProvider(String type) {
        if (type == null) {
            return "MOCK";
        }
        String upper = type.trim().toUpperCase();
        if (PROVIDER_ALI.equals(upper) || PROVIDER_TENCENT.equals(upper) || PROVIDER_GENERIC.equals(upper)) {
            return upper;
        }
        return "MOCK";
    }

    private SecurityUserInfo currentUser() {
        try {
            return SecurityUtil.getUser();
        } catch (Exception e) {
            return null;
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
