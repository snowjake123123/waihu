package com.huake.erp.security.model;

import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 当前登录用户信息（外呼平台独立服务精简版）
 * 数据来源为 ERP 登录后写入共享 Redis 的会话对象，只保留外呼业务需要的字段
 *
 * @author mcf
 * @since 2026-11-20
 */
@Getter
@Setter
@ToString
@ApiModel(value = "SecurityUserInfo", description = "当前登录用户")
public class SecurityUserInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @ApiModelProperty("租户id")
    private Long tenantId;

    @ApiModelProperty("组织id")
    private Long orgId;

    @ApiModelProperty("用户id")
    private Long userId;

    @ApiModelProperty("用户姓名")
    private String realName;

    @ApiModelProperty("管理端展示名")
    private String adminName;

    @ApiModelProperty("手机号")
    private String phoneNumber;

    @ApiModelProperty("租户名称")
    private String tenantName;

    @ApiModelProperty("账号id")
    private Long accountId;

    @ApiModelProperty("当前访问令牌")
    private String accessToken;

    @ApiModelProperty("角色列表")
    private List<CurrUserRoleRespVo> roleList;

    /**
     * 获取角色列表，空时返回空集合避免调用方判空
     */
    public List<CurrUserRoleRespVo> getRoleList() {
        return roleList == null ? new ArrayList<>() : roleList;
    }

    /**
     * 是否拥有组织总经理角色
     */
    public boolean isOrgGeneralManager() {
        return getRoleList().stream()
                .filter(r -> Objects.equals(r.getOrgId(), this.orgId))
                .anyMatch(r -> Objects.equals(2, r.getRoleType()));
    }

    /**
     * 构造仅含租户、组织、用户标识的会话对象
     */
    public static SecurityUserInfo build(Long tenantId, Long orgId, Long userId) {
        SecurityUserInfo userInfo = new SecurityUserInfo();
        userInfo.setTenantId(tenantId);
        userInfo.setOrgId(orgId);
        userInfo.setUserId(userId);
        return userInfo;
    }
}
