package com.huake.erp.wh.auth;

import cn.hutool.core.text.CharSequenceUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * ERP 登录会话解析器
 * 外呼平台不维护独立账号体系，直接读取 ERP 登录后写入共享 Redis 的会话对象，
 * 从而实现两个服务共用同一套用户、租户、组织与角色
 *
 * @author mcf
 * @since 2026-11-20
 */
@Component
@Slf4j
public class WhTokenUserResolver {

    /**
     * ERP 会话缓存键前缀
     */
    @Value("${wh.auth.redis-key-prefix:jh_erp:ten:access_user:}")
    private String redisKeyPrefix;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 根据令牌解析当前登录用户，令牌失效或数据异常时返回 null
     *
     * @param token 访问令牌
     */
    public SecurityUserInfo resolve(String token) {
        if (CharSequenceUtil.isBlank(token)) {
            return null;
        }
        try {
            String raw = stringRedisTemplate.opsForValue().get(redisKeyPrefix + token);
            if (CharSequenceUtil.isBlank(raw)) {
                return null;
            }
            JSONArray wrapper = JSON.parseArray(raw);
            JSONObject userJson = unwrapObject(wrapper);
            if (userJson == null) {
                return null;
            }
            SecurityUserInfo user = new SecurityUserInfo();
            user.setTenantId(userJson.getLong("tenantId"));
            user.setOrgId(userJson.getLong("orgId"));
            user.setUserId(userJson.getLong("userId"));
            user.setRealName(userJson.getString("realName"));
            user.setAdminName(userJson.getString("adminName"));
            user.setPhoneNumber(userJson.getString("phoneNumber"));
            user.setTenantName(userJson.getString("tenantName"));
            user.setAccountId(userJson.getLong("accountId"));
            user.setAccessToken(token);
            user.setRoleList(parseRoleList(userJson.get("roleList")));
            return user;
        } catch (Exception e) {
            log.warn("解析 ERP 登录会话失败, token={}", token, e);
            return null;
        }
    }

    /**
     * 拆掉 fastjson2 的类型包装，拿到真正的业务对象
     * ERP 会话使用 WriteClassName 序列化，结构形如 ["类名", {...}]
     */
    private JSONObject unwrapObject(Object node) {
        if (node instanceof JSONObject object) {
            return object;
        }
        if (node instanceof JSONArray array && array.size() >= 2) {
            Object second = array.get(1);
            if (second instanceof JSONObject object) {
                return object;
            }
        }
        return null;
    }

    /**
     * 解析角色列表，兼容带类型包装与普通数组两种结构
     */
    private List<CurrUserRoleRespVo> parseRoleList(Object node) {
        List<CurrUserRoleRespVo> roles = new ArrayList<>();
        JSONArray array = asArray(node);
        if (array == null) {
            return roles;
        }
        for (int i = 0; i < array.size(); i++) {
            JSONObject roleJson = unwrapObject(array.get(i));
            if (roleJson == null) {
                continue;
            }
            CurrUserRoleRespVo role = new CurrUserRoleRespVo();
            role.setRoleId(roleJson.getLong("roleId"));
            role.setRoleName(roleJson.getString("roleName"));
            role.setRoleCode(roleJson.getString("roleCode"));
            role.setRoleType(roleJson.getInteger("roleType"));
            role.setOrgId(roleJson.getLong("orgId"));
            roles.add(role);
        }
        return roles;
    }

    /**
     * 取数组节点，带类型包装时取包装里的数组
     */
    private JSONArray asArray(Object node) {
        if (node instanceof JSONArray array) {
            if (array.size() >= 2 && array.get(0) instanceof String && array.get(1) instanceof JSONArray inner) {
                return inner;
            }
            return array;
        }
        return null;
    }
}
