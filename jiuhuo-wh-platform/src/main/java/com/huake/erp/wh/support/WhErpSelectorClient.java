package com.huake.erp.wh.support;

import com.huake.erp.model.base.response.BaseResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * ERP 主数据访问客户端
 * <p>
 * 外呼平台数据库独立后，客户、供应商、物流、部门、员工、组织、角色等主数据仍属于 ERP。
 * 按架构约束，外呼平台<b>不直连 ERP 数据库</b>，统一通过 ERP 开放的只读接口
 * /wh/selector/* 获取，并透传当前登录令牌由 ERP 侧校验登录态与租户。
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
public class WhErpSelectorClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhErpSelectorClient.class);

    /**
     * ERP 接口根地址，例如 http://localhost:9999/api
     */
    @Value("${wh.erp.base-url:}")
    private String erpBaseUrl;

    @Resource
    @Qualifier("whRestTemplate")
    private RestTemplate whRestTemplate;

    /**
     * 是否启用 ERP 主数据取数：必须配置 ERP 接口地址
     */
    public boolean enabled() {
        return StringUtils.hasText(erpBaseUrl);
    }

    /**
     * 调用 ERP 下拉数据接口
     *
     * @param path   ERP 侧路径，例如 /wh/selector/users
     * @param params 查询参数
     * @return 下拉数据列表；未配置地址或调用失败时返回空列表，不影响外呼自有功能
     */
    public List<Map<String, Object>> fetch(String path, Map<String, String> params) {
        if (!enabled()) {
            return Collections.emptyList();
        }
        try {
            return fetchRemote(path, params);
        } catch (Exception e) {
            LOGGER.warn("ERP 主数据接口调用失败 path={} msg={}", path, e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 远程调用 ERP 下拉接口
     */
    private List<Map<String, Object>> fetchRemote(String path, Map<String, String> params) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(trimTail(erpBaseUrl) + path);
        if (params != null) {
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (StringUtils.hasText(entry.getValue())) {
                    builder.queryParam(entry.getKey(), entry.getValue());
                }
            }
        }
        String url = builder.build().encode().toUriString();

        HttpHeaders headers = new HttpHeaders();
        String authorization = currentAuthorization();
        if (StringUtils.hasText(authorization)) {
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
        }
        ResponseEntity<BaseResult<List<Map<String, Object>>>> response = whRestTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                new ParameterizedTypeReference<BaseResult<List<Map<String, Object>>>>() {
                });
        BaseResult<List<Map<String, Object>>> body = response.getBody();
        if (body == null) {
            LOGGER.warn("ERP 主数据接口无响应：{}", url);
            return Collections.emptyList();
        }
        if (body.getCode() != 200) {
            throw new IllegalStateException("ERP 主数据接口返回失败：" + body.getMsg());
        }
        return body.getData() == null ? Collections.emptyList() : body.getData();
    }

    /**
     * 透传当前请求的令牌，ERP 侧据此校验登录态与租户
     */
    private String currentAuthorization() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        return request.getHeader(HttpHeaders.AUTHORIZATION);
    }

    private static String trimTail(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
