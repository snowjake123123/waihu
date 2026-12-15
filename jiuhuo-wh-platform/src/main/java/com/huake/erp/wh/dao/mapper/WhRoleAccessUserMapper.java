package com.huake.erp.wh.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.huake.erp.wh.entity.WhRoleAccessUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 角色下可访问用户 Mapper
 * <p>
 * 除基础 CRUD 外，提供「某用户是否被角色授权」的判定 SQL，
 * 供登录信息、管理端/企业端拦截器使用。
 *
 * @author mcf
 * @since 2026-11-26
 */
@Mapper
public interface WhRoleAccessUserMapper extends BaseMapper<WhRoleAccessUser> {

    /**
     * 该用户是否被任一角色授权登录运营平台（角色开关与用户勾选同时为 1）
     */
    @Select("SELECT COUNT(1) FROM wh_role_access_user ua " +
            "INNER JOIN wh_role_access ra ON ra.role_id = ua.role_id AND ra.tenant_id = ua.tenant_id " +
            "WHERE ua.user_id = #{userId} AND ua.tenant_id = #{tenantId} " +
            "AND ua.delete_flag = 0 AND ra.delete_flag = 0 " +
            "AND ua.platform_flag = 1 AND ra.platform_flag = 1 " +
            "LIMIT 1")
    int countPlatformAccess(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    /**
     * 该用户是否被任一角色授权进入企业管理（角色开关与用户勾选同时为 1）
     */
    @Select("SELECT COUNT(1) FROM wh_role_access_user ua " +
            "INNER JOIN wh_role_access ra ON ra.role_id = ua.role_id AND ra.tenant_id = ua.tenant_id " +
            "WHERE ua.user_id = #{userId} AND ua.tenant_id = #{tenantId} " +
            "AND ua.delete_flag = 0 AND ra.delete_flag = 0 " +
            "AND ua.tenant_flag = 1 AND ra.tenant_flag = 1 " +
            "LIMIT 1")
    int countTenantAccess(@Param("userId") Long userId, @Param("tenantId") Long tenantId);
}
