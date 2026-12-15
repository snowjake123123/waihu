package com.huake.erp.wh.platform;

import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 外呼平台选择器：按「租户/组织」解析出的线路商返回对应实现。
 *
 * <p>线路商来源优先级：wh_platform_app（租户/组织绑定的应用）→ wh_config 的 platform.type → MOCK。</p>
 *
 * @author mcf
 * @since 2026-11-15
 */
@Component
public class WhPlatformFactory {

    @Resource
    private MockCallPlatform mockCallPlatform;

    @Resource
    private AliCccCallPlatform aliCccCallPlatform;

    @Resource
    private GenericHttpCallPlatform genericHttpCallPlatform;

    @Resource
    private TencentCloudCallPlatform tencentCloudCallPlatform;

    @Resource
    private WhPlatformResolver whPlatformResolver;

    /**
     * 当前生效的平台。
     *
     * @return 平台实现
     */
    public WhCallPlatform current() {
        String type = configuredType();
        if ("ALI_CCC".equals(type)) {
            return aliCccCallPlatform;
        }
        if ("TENCENT_TCCC".equals(type)) {
            return tencentCloudCallPlatform;
        }
        if ("GENERIC_HTTP".equals(type)) {
            return genericHttpCallPlatform;
        }
        return mockCallPlatform;
    }

    /**
     * 配置的平台类型。
     *
     * @return MOCK / ALI_CCC / TENCENT_TCCC / GENERIC_HTTP
     */
    public String configuredType() {
        return whPlatformResolver.provider();
    }

    /**
     * 平台状态，供前端展示当前是联调还是真实线路、以及当前租户/组织绑定的应用。
     *
     * @return 状态信息
     */
    public Map<String, Object> status() {
        WhCallPlatform platform = current();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("type", platform.type());
        result.put("configured", platform.configured());
        result.put("describe", platform.describe());
        result.put("realCall", platform.configured() && !"MOCK".equals(platform.type()));
        result.putAll(whPlatformResolver.describe());
        List<Map<String, Object>> options = new ArrayList<>();
        options.add(option("MOCK", "本地联调（不真实拨号）"));
        options.add(option("ALI_CCC", "阿里云云呼叫中心（MakeCall）"));
        options.add(option("TENCENT_TCCC", "腾讯云联络中心（TCCC 坐席外呼）"));
        options.add(option("GENERIC_HTTP", "通用 HTTP 线路网关"));
        result.put("options", options);
        return result;
    }

    private Map<String, Object> option(String value, String label) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("value", value);
        item.put("label", label);
        return item;
    }
}
