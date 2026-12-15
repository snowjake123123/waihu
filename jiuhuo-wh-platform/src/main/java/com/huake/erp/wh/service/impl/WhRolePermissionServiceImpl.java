package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhRoleAccessMapper;
import com.huake.erp.wh.dao.mapper.WhRolePermissionMapper;
import com.huake.erp.wh.entity.WhRoleAccess;
import com.huake.erp.wh.entity.WhRolePermission;
import com.huake.erp.wh.service.WhRolePermissionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色菜单与按钮权限实现
 *
 * @author mcf
 * @since 2026-11-26
 */
@Slf4j
@Service
public class WhRolePermissionServiceImpl implements WhRolePermissionService {

    private static final String MENU_PREFIX = "menu.";
    private static final String BUTTON_PREFIX = "btn.";
    private static final String TYPE_MENU = "MENU";
    private static final String TYPE_BUTTON = "BUTTON";

    @Resource
    private WhRolePermissionMapper whRolePermissionMapper;

    @Resource
    private WhRoleAccessMapper whRoleAccessMapper;

    @Override
    public Map<String, Object> rolePerms(String scope, String tenantId, String roleId) {
        Map<String, Object> result = new HashMap<>(4);
        Long tid = parseLong(tenantId);
        Long rid = parseLong(roleId);
        result.put("roleId", roleId);
        result.put("keys", new ArrayList<String>());
        result.put("dataScope", "");
        if (tid == null || rid == null) {
            return result;
        }
        List<String> keys = new ArrayList<>();
        for (WhRolePermission row : listByRoles(scope, tid, java.util.Collections.singletonList(rid))) {
            if (StringUtils.hasText(row.getPermKey())) {
                keys.add(row.getPermKey());
            }
        }
        result.put("keys", keys);
        WhRoleAccess access = findAccess(tid, rid);
        if (access != null && StringUtils.hasText(access.getDataScope())) {
            result.put("dataScope", access.getDataScope());
        }
        return result;
    }

    @Override
    public Map<String, Object> savePerms(String scope, String tenantId, Map<String, Object> body) {
        Map<String, Object> summary = new HashMap<>(4);
        summary.put("roleChanges", 0);
        summary.put("keyCount", 0);
        Long tid = parseLong(tenantId);
        Long rid = body == null ? null : parseLong(str(body.get("roleId")));
        if (tid == null || rid == null) {
            return summary;
        }

        // 1) 覆盖式重建该角色在该端的权限集合
        QueryWrapper<WhRolePermission> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tid).eq("scope", scope).eq("role_id", rid);
        whRolePermissionMapper.delete(wrapper);

        Set<String> keys = new LinkedHashSet<>();
        Object rawKeys = body.get("keys");
        if (rawKeys instanceof List) {
            for (Object raw : (List<?>) rawKeys) {
                String key = str(raw);
                if (StringUtils.hasText(key) && (key.startsWith(MENU_PREFIX) || key.startsWith(BUTTON_PREFIX))) {
                    keys.add(key);
                }
            }
        }
        for (String key : keys) {
            WhRolePermission row = new WhRolePermission();
            row.setTenantId(tid);
            row.setScope(scope);
            row.setRoleId(rid);
            row.setPermKey(key);
            row.setPermType(key.startsWith(MENU_PREFIX) ? TYPE_MENU : TYPE_BUTTON);
            applyOperator(row);
            whRolePermissionMapper.insert(row);
        }
        summary.put("keyCount", keys.size());

        // 2) 角色数据范围落到角色授权行上（角色尚未开通时先建一行，仅记数据范围）
        String dataScope = body == null ? null : str(body.get("dataScope"));
        WhRoleAccess access = findAccess(tid, rid);
        if (access == null) {
            access = new WhRoleAccess();
            access.setTenantId(tid);
            access.setRoleId(rid);
            access.setRoleCode(body == null ? null : str(body.get("roleCode")));
            access.setRoleName(body == null ? null : str(body.get("roleName")));
            access.setOrgId(body == null ? null : parseLong(str(body.get("orgId"))));
            access.setOrgName(body == null ? null : str(body.get("orgName")));
            access.setPlatformFlag(0);
            access.setTenantFlag(0);
            access.setDataScope(dataScope);
            applyOperator(access);
            whRoleAccessMapper.insert(access);
            summary.put("roleChanges", 1);
        } else if (!sameText(access.getDataScope(), dataScope)) {
            access.setDataScope(dataScope);
            access.setUpdateTime(new Date());
            applyOperator(access);
            whRoleAccessMapper.updateById(access);
            summary.put("roleChanges", 1);
        }
        log.info("角色权限保存：scope={} tenantId={} roleId={} keys={} dataScope={}", scope, tid, rid, keys.size(), dataScope);
        return summary;
    }

    @Override
    public Map<String, Object> userPerms(String scope, String tenantId, List<Long> roleIds) {
        Long tid = parseLong(tenantId);
        if (tid == null || roleIds == null || roleIds.isEmpty()) {
            return null;
        }
        List<WhRolePermission> rows = listByRoles(scope, tid, roleIds);
        if (rows.isEmpty()) {
            // 该端还没有任何角色做过权限配置，按不限制处理，避免上线即把所有人挡在门外
            return null;
        }
        Set<String> menus = new LinkedHashSet<>();
        Set<String> buttons = new LinkedHashSet<>();
        for (WhRolePermission row : rows) {
            String key = row.getPermKey();
            if (!StringUtils.hasText(key)) {
                continue;
            }
            if (key.startsWith(MENU_PREFIX)) {
                menus.add(key);
            } else if (key.startsWith(BUTTON_PREFIX)) {
                buttons.add(key);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("menus", new ArrayList<>(menus));
        result.put("buttons", new ArrayList<>(buttons));
        return result;
    }

    private List<WhRolePermission> listByRoles(String scope, Long tenantId, List<Long> roleIds) {
        QueryWrapper<WhRolePermission> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId).eq("scope", scope).in("role_id", roleIds);
        return whRolePermissionMapper.selectList(wrapper);
    }

    private WhRoleAccess findAccess(Long tenantId, Long roleId) {
        QueryWrapper<WhRoleAccess> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId).eq("role_id", roleId);
        List<WhRoleAccess> rows = whRoleAccessMapper.selectList(wrapper);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private static void applyOperator(WhRolePermission row) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return;
        }
        row.setUpdateBy(user.getUserId());
        if (row.getCreateBy() == null) {
            row.setCreateBy(user.getUserId());
            row.setCreateName(user.getRealName());
        }
    }

    private static void applyOperator(WhRoleAccess row) {
        SecurityUserInfo user = SecurityUtil.getUser();
        if (user == null) {
            return;
        }
        row.setUpdateBy(user.getUserId());
        if (row.getCreateBy() == null) {
            row.setCreateBy(user.getUserId());
            row.setCreateName(user.getRealName());
        }
    }

    private static boolean sameText(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static String str(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Long parseLong(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
