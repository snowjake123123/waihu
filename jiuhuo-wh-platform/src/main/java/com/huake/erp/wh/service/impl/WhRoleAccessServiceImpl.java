package com.huake.erp.wh.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhRoleAccessMapper;
import com.huake.erp.wh.dao.mapper.WhRoleAccessUserMapper;
import com.huake.erp.wh.dao.mapper.WhRolePermissionMapper;
import com.huake.erp.wh.entity.WhRoleAccess;
import com.huake.erp.wh.entity.WhRoleAccessUser;
import com.huake.erp.wh.entity.WhRolePermission;
import com.huake.erp.wh.service.WhRoleAccessService;
import com.huake.erp.wh.support.WhErpSelectorClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色访问授权实现
 * <p>
 * 角色与角色成员来自 ERP（sys_role / sys_user_role），授权状态存在外呼平台自己的两账表里。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Slf4j
@Service
public class WhRoleAccessServiceImpl implements WhRoleAccessService {

    private static final String SCOPE_PLATFORM = "PLATFORM";

    @Resource
    private WhErpSelectorClient whErpSelectorClient;

    @Resource
    private WhRoleAccessMapper whRoleAccessMapper;

    @Resource
    private WhRoleAccessUserMapper whRoleAccessUserMapper;

    @Resource
    private WhRolePermissionMapper whRolePermissionMapper;

    @Override
    public List<Map<String, Object>> roles(String scope, String tenantId, String keyword) {
        boolean platform = SCOPE_PLATFORM.equals(scope);
        Long tid = parseLong(tenantId);
        List<Map<String, Object>> result = new ArrayList<>();
        if (tid == null) {
            return result;
        }
        List<Map<String, Object>> roleList = fetchErp("/wh/selector/roles", tid, keyword, null);
        Map<String, WhRoleAccess> accessMap = loadAccessMap(tid);
        Map<String, Integer> pickedCount = countPickedUsers(tid, platform);
        Map<String, Integer> permCount = countPermissions(tid, platform);

        for (Map<String, Object> role : roleList) {
            Map<String, Object> item = new LinkedHashMap<>();
            String roleId = str(role.get("roleId"));
            item.put("roleId", roleId);
            item.put("roleName", role.get("roleName"));
            item.put("roleCode", role.get("roleCode"));
            item.put("roleType", role.get("roleType"));
            item.put("orgId", role.get("orgId"));
            item.put("orgName", role.get("orgName"));
            WhRoleAccess access = accessMap.get(roleId);
            item.put("enabled", access != null && flagOf(access, platform) == 1);
            item.put("userCount", pickedCount.getOrDefault(roleId, 0));
            item.put("permCount", permCount.getOrDefault(roleId, 0));
            result.add(item);
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> roleUsers(String scope, String tenantId, String roleId) {
        boolean platform = SCOPE_PLATFORM.equals(scope);
        Long tid = parseLong(tenantId);
        Long rid = parseLong(roleId);
        List<Map<String, Object>> result = new ArrayList<>();
        if (tid == null || rid == null) {
            return result;
        }
        List<Map<String, Object>> roleUsers = fetchErp("/wh/selector/role-users", tid, null, String.valueOf(rid));
        Map<String, WhRoleAccessUser> userMap = loadUserMap(tid);

        // 同一用户可能挂在多个部门，按 userId 聚合，部门取第一条非空
        Map<String, Map<String, Object>> merged = new LinkedHashMap<>();
        for (Map<String, Object> row : roleUsers) {
            String userId = str(row.get("userId"));
            if (!StringUtils.hasText(userId)) {
                continue;
            }
            String rowRoleId = str(row.get("roleId"));
            if (StringUtils.hasText(rowRoleId) && !rowRoleId.equals(String.valueOf(rid))) {
                continue;
            }
            Map<String, Object> exist = merged.get(userId);
            if (exist == null) {
                Map<String, Object> user = new LinkedHashMap<>();
                user.put("userId", userId);
                user.put("userName", row.get("userName"));
                user.put("phone", row.get("phone"));
                user.put("deptName", row.get("deptName"));
                user.put("orgName", row.get("orgName"));
                WhRoleAccessUser flag = userMap.get(String.valueOf(rid) + "#" + userId);
                user.put("allowed", flag != null && flagOf(flag, platform) == 1);
                merged.put(userId, user);
            } else if (isBlank(exist.get("deptName")) && !isBlank(row.get("deptName"))) {
                exist.put("deptName", row.get("deptName"));
            }
        }
        result.addAll(merged.values());
        return result;
    }

    @Override
    public Map<String, Object> save(String scope, String tenantId, List<Map<String, Object>> items) {
        boolean platform = SCOPE_PLATFORM.equals(scope);
        Long tid = parseLong(tenantId);
        Map<String, Object> summary = new HashMap<>(4);
        summary.put("roleChanges", 0);
        summary.put("userChanges", 0);
        if (tid == null || items == null) {
            return summary;
        }
        Map<String, WhRoleAccess> accessMap = loadAccessMap(tid);
        Map<String, WhRoleAccessUser> userMap = loadUserMap(tid);
        int roleChanges = 0;
        int userChanges = 0;
        Set<String> submittedRoles = new HashSet<>();

        for (Map<String, Object> item : items) {
            Long roleId = parseLong(str(item.get("roleId")));
            if (roleId == null) {
                continue;
            }
            String roleKey = String.valueOf(roleId);
            submittedRoles.add(roleKey);
            boolean enabled = bool(item.get("enabled"));
            WhRoleAccess row = accessMap.get(roleKey);
            if (row == null) {
                if (enabled) {
                    row = new WhRoleAccess();
                    row.setTenantId(tid);
                    row.setRoleId(roleId);
                    row.setRoleCode(str(item.get("roleCode")));
                    row.setRoleName(str(item.get("roleName")));
                    row.setOrgId(parseLong(str(item.get("orgId"))));
                    row.setOrgName(str(item.get("orgName")));
                    row.setPlatformFlag(platform ? 1 : 0);
                    row.setTenantFlag(platform ? 0 : 1);
                    applyOperator(row);
                    whRoleAccessMapper.insert(row);
                    roleChanges++;
                }
            } else {
                int oldP = row.getPlatformFlag() == null ? 0 : row.getPlatformFlag();
                int oldT = row.getTenantFlag() == null ? 0 : row.getTenantFlag();
                int p = oldP;
                int t = oldT;
                if (platform) {
                    p = enabled ? 1 : 0;
                } else {
                    t = enabled ? 1 : 0;
                }
                if (p == 0 && t == 0) {
                    whRoleAccessMapper.deleteById(row.getId());
                    roleChanges++;
                } else if (p != oldP || t != oldT) {
                    row.setPlatformFlag(p);
                    row.setTenantFlag(t);
                    row.setUpdateTime(new Date());
                    applyOperator(row);
                    whRoleAccessMapper.updateById(row);
                    roleChanges++;
                }
            }

            Object rawUsers = item.get("users");
            if (rawUsers instanceof List) {
                for (Object rawUser : (List<?>) rawUsers) {
                    if (!(rawUser instanceof Map)) {
                        continue;
                    }
                    Map<?, ?> userItem = (Map<?, ?>) rawUser;
                    Long userId = parseLong(str(userItem.get("userId")));
                    if (userId == null) {
                        continue;
                    }
                    boolean allowed = bool(userItem.get("allowed"));
                    String key = roleKey + "#" + userId;
                    WhRoleAccessUser ur = userMap.get(key);
                    if (ur == null) {
                        if (allowed) {
                            ur = new WhRoleAccessUser();
                            ur.setTenantId(tid);
                            ur.setRoleId(roleId);
                            ur.setUserId(userId);
                            ur.setUserName(str(userItem.get("userName")));
                            ur.setPlatformFlag(platform ? 1 : 0);
                            ur.setTenantFlag(platform ? 0 : 1);
                            applyOperator(ur);
                            whRoleAccessUserMapper.insert(ur);
                            userChanges++;
                        }
                    } else {
                        int oldP = ur.getPlatformFlag() == null ? 0 : ur.getPlatformFlag();
                        int oldT = ur.getTenantFlag() == null ? 0 : ur.getTenantFlag();
                        int p = oldP;
                        int t = oldT;
                        if (platform) {
                            p = allowed ? 1 : 0;
                        } else {
                            t = allowed ? 1 : 0;
                        }
                        if (p == 0 && t == 0) {
                            whRoleAccessUserMapper.deleteById(ur.getId());
                            userChanges++;
                        } else if (p != oldP || t != oldT) {
                            ur.setPlatformFlag(p);
                            ur.setTenantFlag(t);
                            ur.setUpdateTime(new Date());
                            applyOperator(ur);
                            whRoleAccessUserMapper.updateById(ur);
                            userChanges++;
                        }
                    }
                }
            }
        }

        // 本次没有提交的角色（ERP 里已删除或不在分页范围）清掉历史授权，避免残留生效
        // 只建过权限配置（两个开关都是 0）但记了数据范围的角色保留，权限配置还要用
        for (Map.Entry<String, WhRoleAccess> entry : accessMap.entrySet()) {
            WhRoleAccess row = entry.getValue();
            boolean noFlag = flagOf(row, true) == 0 && flagOf(row, false) == 0;
            if (!submittedRoles.contains(entry.getKey()) && noFlag && !StringUtils.hasText(row.getDataScope())) {
                whRoleAccessMapper.deleteById(row.getId());
                roleChanges++;
            }
        }
        summary.put("roleChanges", roleChanges);
        summary.put("userChanges", userChanges);
        log.info("角色访问授权保存：scope={} tenantId={} 角色变更={} 用户变更={}", scope, tid, roleChanges, userChanges);
        return summary;
    }

    private List<Map<String, Object>> fetchErp(String path, Long tenantId, String keyword, String roleId) {
        if (!whErpSelectorClient.enabled()) {
            return new ArrayList<>();
        }
        Map<String, String> params = new HashMap<>(4);
        params.put("tenantId", String.valueOf(tenantId));
        params.put("keyword", keyword);
        params.put("roleId", roleId);
        try {
            return whErpSelectorClient.fetch(path, params);
        } catch (Exception e) {
            log.warn("ERP 角色接口调用失败 {}：{}", path, e.getMessage());
            return new ArrayList<>();
        }
    }

    private Map<String, WhRoleAccess> loadAccessMap(Long tenantId) {
        Map<String, WhRoleAccess> map = new HashMap<>();
        QueryWrapper<WhRoleAccess> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId);
        for (WhRoleAccess row : whRoleAccessMapper.selectList(wrapper)) {
            map.put(String.valueOf(row.getRoleId()), row);
        }
        return map;
    }

    private Map<String, WhRoleAccessUser> loadUserMap(Long tenantId) {
        Map<String, WhRoleAccessUser> map = new HashMap<>();
        QueryWrapper<WhRoleAccessUser> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId);
        for (WhRoleAccessUser row : whRoleAccessUserMapper.selectList(wrapper)) {
            map.put(String.valueOf(row.getRoleId()) + "#" + row.getUserId(), row);
        }
        return map;
    }

    /**
     * 每个角色下已勾选的人数（只统计当前 scope 的开关）
     */
    private Map<String, Integer> countPickedUsers(Long tenantId, boolean platform) {
        Map<String, Integer> counts = new HashMap<>();
        QueryWrapper<WhRoleAccessUser> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId);
        wrapper.eq(platform ? "platform_flag" : "tenant_flag", 1);
        for (WhRoleAccessUser row : whRoleAccessUserMapper.selectList(wrapper)) {
            String key = String.valueOf(row.getRoleId());
            counts.put(key, counts.getOrDefault(key, 0) + 1);
        }
        return counts;
    }

    /**
     * 每个角色已配置的菜单/按钮权限条数（只统计当前 scope）
     */
    private Map<String, Integer> countPermissions(Long tenantId, boolean platform) {
        Map<String, Integer> counts = new HashMap<>();
        QueryWrapper<WhRolePermission> wrapper = new QueryWrapper<>();
        wrapper.eq("tenant_id", tenantId).eq("scope", platform ? "PLATFORM" : "TENANT");
        for (WhRolePermission row : whRolePermissionMapper.selectList(wrapper)) {
            String key = String.valueOf(row.getRoleId());
            counts.put(key, counts.getOrDefault(key, 0) + 1);
        }
        return counts;
    }

    private static int flagOf(WhRoleAccess row, boolean platform) {
        Integer flag = platform ? row.getPlatformFlag() : row.getTenantFlag();
        return flag == null ? 0 : flag;
    }

    private static int flagOf(WhRoleAccessUser row, boolean platform) {
        Integer flag = platform ? row.getPlatformFlag() : row.getTenantFlag();
        return flag == null ? 0 : flag;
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

    private static void applyOperator(WhRoleAccessUser row) {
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

    private static boolean bool(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        String text = String.valueOf(value).trim();
        return "1".equals(text) || "true".equalsIgnoreCase(text);
    }

    private static boolean isBlank(Object value) {
        return value == null || String.valueOf(value).trim().isEmpty();
    }
}
