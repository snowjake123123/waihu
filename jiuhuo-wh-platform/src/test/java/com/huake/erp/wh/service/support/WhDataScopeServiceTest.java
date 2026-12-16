package com.huake.erp.wh.service.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.huake.erp.common.tools.util.SecurityUtil;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.user.vo.resp.CurrUserRoleRespVo;
import com.huake.erp.wh.dao.mapper.WhRoleAccessMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhRoleAccess;
import com.huake.erp.wh.entity.WhSeat;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * 数据权限 SELF / DEPT / ALL 口径与 fail-close
 *
 * @author mcf
 */
@ExtendWith(MockitoExtension.class)
class WhDataScopeServiceTest {

    @Mock
    private WhRoleAccessMapper whRoleAccessMapper;

    @InjectMocks
    private WhDataScopeService service;

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, WhCallRecord.class);
        TableInfoHelper.initTableInfo(assistant, WhCallTask.class);
        TableInfoHelper.initTableInfo(assistant, WhSeat.class);
        TableInfoHelper.initTableInfo(assistant, WhBillingInvoice.class);
    }

    @AfterEach
    void clearUser() {
        SecurityUtil.clear();
    }

    @Test
    @DisplayName("租户超管：恒为 ALL，不查角色数据范围")
    void tenantSuperIsAll() {
        login(7L, 100L, role(1L, "租户超管", 1));

        assertEquals("ALL", service.scope());
    }

    @Test
    @DisplayName("角色名含主管且未配置范围：回落 DEPT")
    void deptManagerFallback() {
        login(7L, 100L, role(2L, "销售主管", null));

        assertEquals("DEPT", service.scope());
    }

    @Test
    @DisplayName("角色上显式配置 SELF：优先于角色名启发式（可收窄）")
    void configuredScopeOverridesHeuristic() {
        login(7L, 100L, role(2L, "销售主管", null));
        when(whRoleAccessMapper.selectList(any())).thenReturn(Collections.singletonList(access(2L, "SELF")));

        assertEquals("SELF", service.scope());
    }

    @Test
    @DisplayName("历史配置值 ORG 归一为 DEPT；多角色取最宽")
    void orgAliasAndWidestWins() {
        login(7L, 100L, role(2L, "普通坐席", null), role(3L, "运营", null));
        when(whRoleAccessMapper.selectList(any())).thenReturn(Arrays.asList(access(2L, "ORG"), access(3L, "SELF")));

        assertEquals("DEPT", service.scope());
    }

    @Test
    @DisplayName("无角色账号：SELF，且列表查询按本人收敛")
    void noRoleIsSelf() {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(7L);
        user.setOrgId(100L);
        SecurityUtil.setUser(user);
        lenient().when(whRoleAccessMapper.selectList(any())).thenReturn(new ArrayList<>());

        assertEquals("SELF", service.scope());

        LambdaQueryWrapper<WhCallRecord> wrapper = new LambdaQueryWrapper<>();
        service.applyCallRecordScope(wrapper);
        assertTrue(wrapper.getSqlSegment().contains("caller_user_id"), wrapper.getSqlSegment());
    }

    @Test
    @DisplayName("未登录：fail-close，列表条件收敛为空集")
    void anonymousIsDenyAll() {
        assertEquals("SELF", service.scope());

        LambdaQueryWrapper<WhCallRecord> recordWrapper = new LambdaQueryWrapper<>();
        service.applyCallRecordScope(recordWrapper);
        assertTrue(recordWrapper.getSqlSegment().contains("1 = 0"), recordWrapper.getSqlSegment());

        LambdaQueryWrapper<WhCallTask> taskWrapper = new LambdaQueryWrapper<>();
        service.applyTaskScope(taskWrapper);
        assertTrue(taskWrapper.getSqlSegment().contains("1 = 0"), taskWrapper.getSqlSegment());

        LambdaQueryWrapper<WhSeat> seatWrapper = new LambdaQueryWrapper<>();
        service.applySeatScope(seatWrapper);
        assertTrue(seatWrapper.getSqlSegment().contains("1 = 0"), seatWrapper.getSqlSegment());

        LambdaQueryWrapper<WhBillingInvoice> invoiceWrapper = new LambdaQueryWrapper<>();
        service.applyInvoiceScope(invoiceWrapper);
        assertTrue(invoiceWrapper.getSqlSegment().contains("1 = 0"), invoiceWrapper.getSqlSegment());
    }

    @Test
    @DisplayName("DEPT：记录/任务/坐席按组织过滤，跨组织不可见")
    void deptScopeFiltersByOrg() {
        login(7L, 100L, role(2L, "销售主管", null));
        lenient().when(whRoleAccessMapper.selectList(any())).thenReturn(new ArrayList<>());

        WhCallRecord own = new WhCallRecord();
        own.setCallerOrgId(100L);
        WhCallRecord other = new WhCallRecord();
        other.setCallerOrgId(200L);
        assertTrue(service.canViewCallRecord(own));
        assertFalse(service.canViewCallRecord(other));

        WhCallTask task = new WhCallTask();
        task.setOwnerOrgId(100L);
        assertTrue(service.canViewTask(task));

        WhSeat seat = new WhSeat();
        seat.setOrgId(200L);
        assertFalse(service.canViewSeat(seat));
    }

    @Test
    @DisplayName("SELF：账单没有本人维度，一律不可见")
    void selfCannotViewInvoice() {
        login(7L, 100L, role(2L, "普通坐席", null));
        lenient().when(whRoleAccessMapper.selectList(any())).thenReturn(new ArrayList<>());

        WhBillingInvoice invoice = new WhBillingInvoice();
        invoice.setOrgId(100L);
        assertFalse(service.canViewInvoice(invoice));
    }

    @Test
    @DisplayName("ALL：账单按租户全量可见")
    void allCanViewInvoice() {
        login(7L, 100L, role(1L, "总经理", 2));

        WhBillingInvoice invoice = new WhBillingInvoice();
        invoice.setOrgId(200L);
        assertTrue(service.canViewInvoice(invoice));
    }

    private void login(Long userId, Long orgId, CurrUserRoleRespVo... roles) {
        SecurityUserInfo user = new SecurityUserInfo();
        user.setUserId(userId);
        user.setOrgId(orgId);
        user.setTenantId(88L);
        List<CurrUserRoleRespVo> roleList = new ArrayList<>(Arrays.asList(roles));
        user.setRoleList(roleList);
        SecurityUtil.setUser(user);
    }

    private CurrUserRoleRespVo role(Long roleId, String roleName, Integer roleType) {
        CurrUserRoleRespVo role = new CurrUserRoleRespVo();
        role.setRoleId(roleId);
        role.setRoleName(roleName);
        role.setRoleType(roleType);
        return role;
    }

    private WhRoleAccess access(Long roleId, String dataScope) {
        WhRoleAccess access = new WhRoleAccess();
        access.setRoleId(roleId);
        access.setDataScope(dataScope);
        return access;
    }
}
