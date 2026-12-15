<template>
  <div class="wh-page">
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">需求池</div>
        <div class="wh-page-desc">来自通话分析、客户反馈的需求在此排期与跟进，状态一路向右推进</div>
      </div>
    </div>

    <!-- 状态维度筛选：点即切换，替代下拉，流转状态一眼可见 -->
    <div class="status-chips">
      <button
        v-for="chip in statusChips"
        :key="chip.value"
        :class="['chip', { active: queryParams.status === chip.value }]"
        @click="switchStatus(chip.value)"
      >
        {{ chip.label }}
      </button>
    </div>

    <div class="search-bar">
      <el-select v-model="queryParams.priority" placeholder="优先级" clearable style="width: 120px" @change="handleSearch">
        <el-option label="P0（紧急）" value="P0" />
        <el-option label="P1（高）" value="P1" />
        <el-option label="P2（一般）" value="P2" />
      </el-select>
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
      <span class="search-spacer"></span>
      <el-button type="primary" class="page-action" @click="handleAdd"><el-icon><Plus /></el-icon><span>新建需求</span></el-button>
    </div>

    <div class="card-wrap">
      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="reqNo" label="需求编号" width="136" />
        <el-table-column prop="title" label="需求标题" min-width="200" />
        <el-table-column prop="priority" label="优先级" width="72" align="center">
          <template #default="s">
            <span :class="['prio', 'prio-' + (s.row.priority || 'P2').toLowerCase()]">{{ priorityText(s.row.priority) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sourceType" label="来源" width="88" />
        <el-table-column prop="assigneeUserName" label="指派研发" width="96">
          <template #default="s">{{ assigneeText(s.row) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="当前节点" width="160">
          <template #default="s">
            <div class="flow-cell">
              <span :class="['dot', 'dot-' + (s.row.status || '').toLowerCase()]"></span>
              <span class="flow-text">{{ statusText(s.row.status) }}</span>
              <span v-if="progressOf(s.row.status)" class="flow-progress">{{ progressOf(s.row.status) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="136">
          <template #default="s">{{ formatDate(s.row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" align="center">
          <template #default="s">
            <el-button v-if="nextStatus(s.row.status)" type="primary" size="small" @click="handleAdvance(s.row)">
              {{ actionText(s.row.status) }}
            </el-button>
            <el-dropdown
              v-if="skipOptions(s.row.status).length"
              size="small"
              trigger="click"
              placement="bottom-end"
              popper-class="flow-drop-popper"
              class="more-drop"
              @command="cmd => handleStatusChange(s.row, cmd)"
            >
              <el-button size="small">变更<el-icon><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-for="opt in skipOptions(s.row.status)" :key="opt.value" :command="opt.value">
                    流转为 {{ opt.label }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <span v-if="!nextStatus(s.row.status)" class="closed-text">流程已结束</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-if="Number(total) > 0"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="Number(total) || 0"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <el-dialog title="新建需求" v-model="reqDialog" width="560px" append-to-body>
      <el-form ref="reqFormRef" :model="reqForm" :rules="reqRules" label-width="90px">
        <el-form-item label="需求标题" prop="title">
          <el-input v-model="reqForm.title" placeholder="请输入需求标题" />
        </el-form-item>
        <el-form-item label="优先级" prop="priority">
          <el-select v-model="reqForm.priority" placeholder="请选择">
            <el-option label="P0（紧急）" value="P0" />
            <el-option label="P1（高）" value="P1" />
            <el-option label="P2（一般）" value="P2" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-input v-model="reqForm.sourceType" placeholder="如 通话分析 / 客户反馈" />
        </el-form-item>
        <el-form-item label="指派研发">
          <el-select
            v-model="reqForm.assigneeUserId"
            filterable
            clearable
            :loading="userLoading"
            placeholder="请选择研发负责人（可按姓名/手机号搜索）"
            style="width: 100%"
            @change="handleAssigneeChange"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="u.userName + (u.deptName ? '（' + u.deptName + '）' : '')"
              :value="u.userId"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer><span>
        <el-button @click="reqDialog = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitRequirement">确定</el-button>
      </span></template>
    </el-dialog>
  </div>
</template>

<script>
import { getWhRequirementPageAPI, createWhRequirementAPI, updateWhRequirementStatusAPI, getWhSelectorUsersAPI } from '@/api/wh'

// 需求流转固定为单向五节点，不允许跳回，避免状态被来回改乱
const FLOW = [
  { value: 'PENDING', label: '待评估', action: '排期', progress: '1/5' },
  { value: 'SCHEDULED', label: '已排期', action: '开始研发', progress: '2/5' },
  { value: 'IN_PROGRESS', label: '进行中', action: '标记完成', progress: '3/5' },
  { value: 'DONE', label: '已完成', action: '关闭需求', progress: '4/5' },
  { value: 'CLOSED', label: '已关闭', action: '', progress: '5/5' }
]

export default {
  data() {
    return {
      loading: false,
      saving: false,
      tableData: [],
      total: 0,
      queryParams: { status: '', priority: '', pageNum: 1, pageSize: 10 },
      reqDialog: false,
      userOptions: [],
      userLoading: false,
      reqForm: { title: '', priority: 'P1', sourceType: '', assigneeUserId: null, assigneeUserName: '', assigneeOrgId: null },
      reqRules: {
        title: [{ required: true, message: '请输入需求标题', trigger: 'blur' }],
        priority: [{ required: true, message: '请选择优先级', trigger: 'change' }]
      },
      statusChips: [{ value: '', label: '全部' }, ...FLOW.map(i => ({ value: i.value, label: i.label }))]
    }
  },
  created() {
    this.getList()
    this.loadUsers()
  },
  methods: {
    formatDate(t) {
      if (!t) return '-'
      const d = new Date(t)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    flowItem(status) {
      return FLOW.find(i => i.value === status)
    },
    statusText(s) {
      return this.flowItem(s)?.label || s || '-'
    },
    progressOf(s) {
      return this.flowItem(s)?.progress || ''
    },
    actionText(s) {
      return this.flowItem(s)?.action || ''
    },
    nextStatus(s) {
      const idx = FLOW.findIndex(i => i.value === s)
      return idx >= 0 && idx < FLOW.length - 1 ? FLOW[idx + 1].value : ''
    },
    // 允许直接跳到后续任一节点，但不允许回退
    skipOptions(s) {
      const idx = FLOW.findIndex(i => i.value === s)
      if (idx < 0) return []
      return FLOW.filter((item, i) => i > idx)
    },
    switchStatus(value) {
      this.queryParams.status = value
      this.queryParams.pageNum = 1
      this.getList()
    },
    async getList() {
      this.loading = true
      try {
        const res = await getWhRequirementPageAPI(this.queryParams)
        if (res.code === 200) {
          this.tableData = res.data.records || []
          this.total = Number(res.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    handleSearch() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    handleReset() {
      this.queryParams = { status: '', priority: '', pageNum: 1, pageSize: this.queryParams.pageSize }
      this.getList()
    },
    handleSizeChange(size) {
      this.queryParams.pageSize = size
      this.queryParams.pageNum = 1
      this.getList()
    },
    handlePageChange(page) {
      this.queryParams.pageNum = page
      this.getList()
    },
    handleAdd() {
      this.reqForm = { title: '', priority: 'P1', sourceType: '', assigneeUserId: null, assigneeUserName: '', assigneeOrgId: null }
      this.reqDialog = true
    },
    loadUsers() {
      this.userLoading = true
      getWhSelectorUsersAPI()
        .then(res => {
          if (res.code === 200) this.userOptions = res.data || []
        })
        .finally(() => {
          this.userLoading = false
        })
    },
    handleAssigneeChange(userId) {
      const user = this.userOptions.find(u => String(u.userId) === String(userId))
      this.reqForm.assigneeUserName = user ? user.userName : ''
      this.reqForm.assigneeOrgId = user ? (user.orgId || null) : null
    },
    submitRequirement() {
      // 防重复提交：提交中直接忽略后续点击
      if (this.saving) return
      this.$refs.reqFormRef.validate(async valid => {
        if (!valid) return
        this.saving = true
        try {
          const res = await createWhRequirementAPI({ ...this.reqForm })
          if (res.code === 200) {
            this.$message.success('需求创建成功')
            this.reqDialog = false
            this.getList()
          } else {
            this.$message.error(res.msg || '创建失败')
          }
        } catch (e) {
          this.$message.error((e && (e.message || e.msg)) || '创建失败，请稍后重试')
        } finally {
          this.saving = false
        }
      })
    },
    assigneeText(row) {
      const name = String((row && row.assigneeUserName) || '').trim()
      return name && name !== '.' ? name : '—'
    },
    // 需求池内部编码 P0/P1/P2 与问题库录入的 HIGH/MEDIUM/LOW 统一渲染成中文
    priorityText(v) {
      const map = { P0: '紧急', P1: '高', P2: '一般', HIGH: '高', MEDIUM: '中', LOW: '低' }
      return map[v] || v || '-'
    },
    handleAdvance(row) {
      const target = this.nextStatus(row.status)
      if (!target) return
      this.handleStatusChange(row, target)
    },
    handleStatusChange(row, target) {
      const targetLabel = this.statusText(target)
      this.$confirm(`确认将「${row.title || row.reqNo}」流转为「${targetLabel}」？`, '状态流转', {
        confirmButtonText: '确认流转',
        cancelButtonText: '取消',
        type: 'warning'
      })
        .then(async () => {
          const res = await updateWhRequirementStatusAPI(row.id, { status: target })
          if (res.code === 200) {
            this.$message.success('已流转为「' + targetLabel + '」')
            this.getList()
          } else {
            this.$message.error(res.msg || '流转失败')
          }
        })
        .catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.status-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;

  .chip {
    min-height: 32px;
    padding: 6px 12px;
    border: 1px solid #e4e7ec;
    border-radius: 6px;
    background: #ffffff;
    color: #3d4351;
    font-size: 12px;
    line-height: 18px;
    cursor: pointer;

    &:hover { border-color: var(--el-color-primary-light-5); color: var(--wh-brand-dark); }
    &.active {
      border-color: var(--wh-brand);
      background: var(--wh-brand);
      color: #ffffff;
      font-weight: 600;
    }
  }
}
.search-spacer { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.prio {
  font-size: 12px;
  font-weight: 600;

  &.prio-p0 { color: #b42318; }
  &.prio-p1 { color: #875100; }
  &.prio-p2 { color: #4f5665; }
}
.flow-cell {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 6px;

  .dot {
    width: 8px;
    height: 8px;
    flex: 0 0 8px;
    border-radius: 50%;
    background: #a8b0bf;

    &.dot-pending { background: #667085; }
    &.dot-scheduled { background: var(--wh-brand); }
    &.dot-in_progress { background: #875100; }
    &.dot-done { background: #106b3a; }
    &.dot-closed { background: #a8b0bf; }
  }
  .flow-text { color: #3d4351; font-weight: 500; }
  .flow-progress { color: #667085; font-size: 12px; }
}
.more-drop { margin-left: 4px; vertical-align: middle; }
.closed-text { color: #667085; font-size: 12px; }
@media (max-width: 768px) {
  .search-spacer { display: none; }
}
@import "../wh-ui.scss";
</style>

<style lang="scss">
/* 流转变更菜单：避免贴右边缘被裁切 */
.flow-drop-popper .el-dropdown-menu__item {
  font-size: 12px;
  padding: 0 14px;
  line-height: 32px;
  white-space: nowrap;
}
</style>
