package com.huake.erp.wh.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhPlatformAdminMapper;
import com.huake.erp.wh.dao.mapper.WhRoleAccessUserMapper;
import com.huake.erp.wh.entity.WhPlatformAdmin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 管理端权限判定
 * <p>
 * 管理端（云账号、应用与坐席、计费账单、电话授权、系统配置）只对平台运营方开放。
 * 采用白名单表 wh_platform_admin 显式登记，避免"凡是登录用户都能看到全平台数据"。
 *
 * @author mcf
 * @since 2026-11-24
 */
@Component
public class WhAdminGuard {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhAdminGuard.class);

    /** 未删除 */
    private static final int NOT_DELETED = 0;

    @Resource
    private WhPlatformAdminMapper whPlatformAdminMapper;

    @Resource
    private WhRoleAccessUserMapper whRoleAccessUserMapper;

    /**
     * 当前登录人是否平台管理员
     */
    public boolean isPlatformAdmin() {
        return isPlatformAdmin(SecurityUtil.getUser());
    }

    /**
     * 指定用户是否平台管理员
     * <p>
     * 两条通道取或：wh_platform_admin 白名单（历史内置运营账号），
     * 或「角色管理」里给角色打开「允许登录运营平台」并在角色下勾选了该用户。
     */
    public boolean isPlatformAdmin(SecurityUserInfo user) {
        if (user == null || user.getUserId() == null) {
            return false;
        }
        try {
            LambdaQueryWrapper<WhPlatformAdmin> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WhPlatformAdmin::getUserId, user.getUserId())
                    .eq(WhPlatformAdmin::getDeleteFlag, NOT_DELETED)
                    .last("limit 1");
            if (whPlatformAdminMapper.selectOne(wrapper) != null) {
                return true;
            }
        } catch (Exception e) {
            // 白名单表缺失或查询异常时不直接拒绝，继续看角色授权
            LOGGER.warn("管理端白名单校验失败：{}", e.getMessage());
        }
        if (user.getTenantId() == null) {
            return false;
        }
        try {
            return whRoleAccessUserMapper.countPlatformAccess(user.getUserId(), user.getTenantId()) > 0;
        } catch (Exception e) {
            // 角色授权表缺失或查询异常时按无权限处理，避免误放开管理端
            LOGGER.warn("管理端角色授权校验失败，按无权限处理：{}", e.getMessage());
            return false;
        }
    }

    /**
     * 要求当前登录人具备管理端权限，否则抛无权限异常
     */
    public void require() {
        if (!isPlatformAdmin()) {
            throw new WhAdminRequiredException();
        }
    }
}
