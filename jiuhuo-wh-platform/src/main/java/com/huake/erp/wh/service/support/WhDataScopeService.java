package com.huake.erp.wh.service.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huake.erp.security.model.SecurityUserInfo;
import com.huake.erp.wh.dao.mapper.WhRoleAccessMapper;
import com.huake.erp.wh.entity.WhBillingInvoice;
import com.huake.erp.wh.entity.WhCallRecord;
import com.huake.erp.wh.entity.WhCallTask;
import com.huake.erp.wh.entity.WhRoleAccess;
import com.huake.erp.wh.entity.WhSeat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 外呼数据权限（SELF / DEPT / ALL）统一取数与过滤。
 *
 * <p>口径统一在 {@link WhDataScopeHelper}：内置管理员（租户超管 / 总经理）恒为 ALL；
 * 其余账号优先取「访问设置」里配在角色上的数据范围（多角色取最宽），
 * 未配置时回落到角色名启发式（主管/经理/总监=DEPT，其他=SELF）。
 * 历史配置值 ORG 与 DEPT 等价。</p>
 *
 * <p>越权兜底为 fail-close：无登录态或缺少用户/组织标识时，SELF 直接过滤为空，
 * 不返回全量数据。DEPT 的组织口径为本组织；外呼库按组织归集数据（组织下各部门的数据
 * 都在本组织内），因此「本组织及下级」等价于按组织过滤。</p>
 *
 * @author mcf
 * @since 2026-12-16
 */
@Component
public class WhDataScopeService {

    private static final Logger LOGGER = LoggerFactory.getLogger(WhDataScopeService.class);

    private static final String ALL = WhDataScopeHelper.SCOPE_ALL;

    private static final String DEPT = WhDataScopeHelper.SCOPE_DEPT;

    private static final String SELF = WhDataScopeHelper.SCOPE_SELF;

    /** 不可能命中的条件，用于 fail-close 时把结果集收敛为空 */
    private static final String DENY_ALL = "1 = 0";

    @Resource
    private WhRoleAccessMapper whRoleAccessMapper;

    /**
     * 当前账号生效的数据范围
     */
    public String scope() {
        SecurityUserInfo user = WhDataScopeHelper.currentUser();
        if (user == null) {
            return SELF;
        }
        String builtin = WhDataScopeHelper.currentScope();
        if (ALL.equals(builtin)) {
            return ALL;
        }
        String configured = configuredScope();
        return configured == null ? builtin : configured;
    }

    /**
     * 角色上显式配置的数据范围（多角色取最宽）；没有配置返回 null
     */
    private String configuredScope() {
        List<Long> roleIds = WhDataScopeHelper.currentRoleIds();
        if (roleIds.isEmpty()) {
            return null;
        }
        try {
            LambdaQueryWrapper<WhRoleAccess> wrapper = new LambdaQueryWrapper<>();
            wrapper.in(WhRoleAccess::getRoleId, roleIds);
            List<WhRoleAccess> rows = whRoleAccessMapper.selectList(wrapper);
            List<String> scopes = new ArrayList<>();
            for (WhRoleAccess row : rows) {
                scopes.add(row.getDataScope());
            }
            return WhDataScopeHelper.widestScope(scopes);
        } catch (Exception e) {
            // 角色授权表不可用时按角色名启发式收敛，不影响查询主流程
            LOGGER.warn("读取角色数据范围失败，按内置口径回落：{}", e.getMessage());
            return null;
        }
    }

    public Long userId() {
        return WhDataScopeHelper.currentUserId();
    }

    public Long orgId() {
        return WhDataScopeHelper.currentOrgId();
    }

    // ------------------------------------------------------------------
    // 列表/分页/导出：按数据范围收敛查询条件
    // ------------------------------------------------------------------

    /**
     * 通话记录：SELF 按主叫坐席，DEPT 按主叫组织
     */
    public void applyCallRecordScope(LambdaQueryWrapper<WhCallRecord> wrapper) {
        String scope = scope();
        if (ALL.equals(scope)) {
            return;
        }
        if (DEPT.equals(scope)) {
            Long orgId = orgId();
            if (orgId == null) {
                wrapper.apply(DENY_ALL);
                return;
            }
            wrapper.eq(WhCallRecord::getCallerOrgId, orgId);
            return;
        }
        Long userId = userId();
        if (userId == null) {
            wrapper.apply(DENY_ALL);
            return;
        }
        wrapper.eq(WhCallRecord::getCallerUserId, userId);
    }

    /**
     * 外呼任务：SELF 按任务负责人，DEPT 按负责人组织
     */
    public void applyTaskScope(LambdaQueryWrapper<WhCallTask> wrapper) {
        String scope = scope();
        if (ALL.equals(scope)) {
            return;
        }
        if (DEPT.equals(scope)) {
            Long orgId = orgId();
            if (orgId == null) {
                wrapper.apply(DENY_ALL);
                return;
            }
            wrapper.eq(WhCallTask::getOwnerOrgId, orgId);
            return;
        }
        Long userId = userId();
        if (userId == null) {
            wrapper.apply(DENY_ALL);
            return;
        }
        wrapper.eq(WhCallTask::getOwnerUserId, userId);
    }

    /**
     * 坐席：SELF 按关联员工，DEPT 按坐席组织
     */
    public void applySeatScope(LambdaQueryWrapper<WhSeat> wrapper) {
        String scope = scope();
        if (ALL.equals(scope)) {
            return;
        }
        if (DEPT.equals(scope)) {
            Long orgId = orgId();
            if (orgId == null) {
                wrapper.apply(DENY_ALL);
                return;
            }
            wrapper.eq(WhSeat::getOrgId, orgId);
            return;
        }
        Long userId = userId();
        if (userId == null) {
            wrapper.apply(DENY_ALL);
            return;
        }
        wrapper.eq(WhSeat::getUserId, userId);
    }

    /**
     * 账单：账单按组织归集；DEPT 只看本组织账单，SELF 没有账单维度数据
     */
    public void applyInvoiceScope(LambdaQueryWrapper<WhBillingInvoice> wrapper) {
        String scope = scope();
        if (ALL.equals(scope)) {
            return;
        }
        if (DEPT.equals(scope)) {
            Long orgId = orgId();
            if (orgId == null) {
                wrapper.apply(DENY_ALL);
                return;
            }
            wrapper.eq(WhBillingInvoice::getOrgId, orgId);
            return;
        }
        // 账单是租户/组织级单据，没有「本人账单」，SELF 一律不可见
        wrapper.apply(DENY_ALL);
    }

    // ------------------------------------------------------------------
    // 详情/单条操作：可见性判断（越权按不存在或无权处理）
    // ------------------------------------------------------------------

    public boolean canViewCallRecord(WhCallRecord record) {
        if (record == null) {
            return false;
        }
        String scope = scope();
        if (ALL.equals(scope)) {
            return true;
        }
        if (DEPT.equals(scope)) {
            return orgId() != null && orgId().equals(record.getCallerOrgId());
        }
        return userId() != null && userId().equals(record.getCallerUserId());
    }

    public boolean canViewTask(WhCallTask task) {
        if (task == null) {
            return false;
        }
        String scope = scope();
        if (ALL.equals(scope)) {
            return true;
        }
        if (DEPT.equals(scope)) {
            return orgId() != null && orgId().equals(task.getOwnerOrgId());
        }
        return userId() != null && userId().equals(task.getOwnerUserId());
    }

    public boolean canViewSeat(WhSeat seat) {
        if (seat == null) {
            return false;
        }
        String scope = scope();
        if (ALL.equals(scope)) {
            return true;
        }
        if (DEPT.equals(scope)) {
            return orgId() != null && orgId().equals(seat.getOrgId());
        }
        return userId() != null && userId().equals(seat.getUserId());
    }

    public boolean canViewInvoice(WhBillingInvoice invoice) {
        if (invoice == null) {
            return false;
        }
        String scope = scope();
        if (ALL.equals(scope)) {
            return true;
        }
        if (DEPT.equals(scope)) {
            return orgId() != null && Objects.equals(orgId(), invoice.getOrgId());
        }
        return false;
    }

    /**
     * 仅保留当前账号可见的任务 id（批量进度、批量操作入口用）
     */
    public List<Long> visibleTaskIds(List<Long> taskIds, List<WhCallTask> tasks) {
        List<Long> visible = new ArrayList<>();
        if (taskIds == null || tasks == null) {
            return visible;
        }
        for (WhCallTask task : tasks) {
            if (taskIds.contains(task.getId()) && canViewTask(task)) {
                visible.add(task.getId());
            }
        }
        return visible;
    }
}
