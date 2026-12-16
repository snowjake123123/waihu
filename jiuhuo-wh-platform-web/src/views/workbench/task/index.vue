<template>
  <div class="wh-page">
    <!-- 页面标题 -->
    <div class="wh-page-header">
      <div class="wh-page-title">外呼任务</div>
    </div>

    <div class="search-bar">
      <el-input v-model="queryParams.taskName" placeholder="任务名称" clearable style="width: 200px" @keyup.enter="handleSearch" />
      <el-select v-model="queryParams.status" placeholder="状态" clearable style="width: 120px">
        <el-option label="待拨" value="PENDING" /><el-option label="拨打中" value="DIALING" />
        <el-option label="已暂停" value="PAUSED" />
        <el-option label="已完成" value="DONE" /><el-option label="已关闭" value="CLOSED" />
      </el-select>
      <el-date-picker
        v-model="queryParams.taskDate"
        type="date"
        value-format="YYYY-MM-DD"
        placeholder="任务日期"
        clearable
        style="width: 150px"
      />
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="handleReset"><el-icon><Refresh /></el-icon><span>重置</span></el-button>
      <span class="search-spacer"></span>
      <el-button type="primary" class="page-action" @click="handleAdd"><el-icon><Plus /></el-icon><span>新建任务</span></el-button>
    </div>

    <div class="card-wrap">
      <el-table
        v-loading="loading"
        :data="tableData"
        border
        stripe
        style="width: 100%; min-width: 1400px"
        @filter-change="handleFilterChange"
        @sort-change="handleSortChange"
        :row-class-name="rowClass"
      >
        <el-table-column prop="taskNo" label="任务编号" width="126" />
        <el-table-column prop="taskName" label="任务名称" min-width="190" show-overflow-tooltip />
        <el-table-column prop="planTime" label="任务日期" width="104" sortable="custom">
          <template #default="s">{{ formatDay(s.row.planTime) }}</template>
        </el-table-column>
        <el-table-column
          prop="sourceType"
          label="档案归属"
          width="96"
          column-key="sourceType"
          :filters="sourceTypeFilters"
          :filter-multiple="false"
          :filter-method="keepRow"
        >
          <template #default="s">{{ sourceTypeText(s.row.sourceType) }}</template>
        </el-table-column>
        <el-table-column
          prop="ownerUserName"
          label="归属坐席"
          width="96"
          column-key="ownerUserId"
          :filters="seatFilters"
          :filter-multiple="false"
          :filter-method="keepRow"
          show-overflow-tooltip
        />
        <el-table-column prop="totalCount" label="名单数" width="72" align="center" sortable="custom" />
        <el-table-column prop="calledCount" label="已拨" width="64" align="center" sortable="custom" />
        <el-table-column prop="connectedCount" label="接通" width="64" align="center" sortable="custom" />
        <el-table-column label="进度" width="132">
          <template #default="s">
            <div class="task-progress-cell" :title="progressTitle(s.row)">
              <el-progress :percentage="progressOf(s.row).callRate" :stroke-width="6" :show-text="false" />
              <span class="task-progress-text">{{ progressOf(s.row).called }}/{{ progressOf(s.row).total }} · {{ progressOf(s.row).connectRate }}%</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="待重试" width="72" align="center">
          <template #default="s">
            <span :class="{ 'retry-count': progressOf(s.row).retryPending > 0 }">{{ progressOf(s.row).retryPending }}</span>
          </template>
        </el-table-column>
        <el-table-column
          prop="status"
          label="状态"
          width="88"
          align="center"
          column-key="status"
          :filters="statusFilters"
          :filter-multiple="false"
          :filter-method="keepRow"
        >
          <template #default="s"><el-tag :type="statusTag(s.row.status)" size="small" :title="s.row.pauseReason || ''">{{ statusText(s.row.status) }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="148" show-overflow-tooltip sortable="custom">
          <template #default="s">{{ formatDate(s.row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="248" fixed="right" align="center">
          <template #default="s">
            <el-button type="text" size="small" @click="handleView(s.row)">查看名单</el-button>
            <el-button type="text" size="small" @click="handleEdit(s.row)">编辑</el-button>
            <el-button type="text" size="small" @click="openProgress(s.row)">进度</el-button>
            <el-dropdown trigger="click" @command="cmd => handleCommand(cmd, s.row)">
              <el-button type="text" size="small">更多<el-icon><ArrowDown /></el-icon></el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="s.row.status === 'PAUSED'" command="resume">继续任务</el-dropdown-item>
                  <el-dropdown-item v-else-if="s.row.status !== 'CLOSED' && s.row.status !== 'DONE'" command="pause">暂停任务</el-dropdown-item>
                  <el-dropdown-item command="assign">分配名单</el-dropdown-item>
                  <el-dropdown-item command="retry">重试设置</el-dropdown-item>
                  <el-dropdown-item v-if="s.row.status !== 'CLOSED'" command="close" divided>关闭任务</el-dropdown-item>
                  <el-dropdown-item v-else command="reopen">重开任务</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <el-pagination
          background
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePage"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <!-- 新建 / 编辑任务弹窗 -->
    <el-dialog
      :title="editingId ? '编辑外呼任务' : '新建外呼任务'"
      v-model="dialogVisible"
      width="640px"
      destroy-on-close
      @closed="clearStuckOverlay"
    >
      <el-form ref="formRef" :model="form" label-width="90px">
        <el-form-item label="任务名称"><el-input v-model="form.taskName" placeholder="请输入任务名称" /></el-form-item>
        <el-form-item label="任务日期">
          <el-date-picker v-model="form.planTime" type="date" value-format="YYYY-MM-DD" placeholder="选择任务所属日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="档案归属">
          <el-select v-model="form.sourceType" style="width: 100%">
            <el-option v-for="t in archiveTypes" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="归属坐席">
          <el-select
            v-model="form.ownerUserId"
            filterable
            clearable
            :loading="userLoading"
            placeholder="仅可选已授权坐席（可按姓名/部门/外显号码搜索）"
            style="width: 100%"
            @change="handleSeatChange"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="u.userName + (u.deptName ? '（' + u.deptName + '）' : '') + (u.phone ? ' ' + u.phone : '')"
              :value="u.userId"
            />
          </el-select>
          <div class="seat-tip">
            <span v-if="!userLoading && !userOptions.length">当前没有启用中的坐席授权，请先到「坐席与授权」新增</span>
            <span v-else>仅列出「坐席与授权」中启用中的坐席，共 {{ userOptions.length }} 人</span>
          </div>
        </el-form-item>
        <el-form-item label="指定联系人">
          <div class="task-contact-row">
            <el-button plain type="primary" size="small" @click="openTaskContact">
              <el-icon><User /></el-icon><span>选择联系人</span>
            </el-button>
            <el-button size="small" @click="openImport">
              <el-icon><Upload /></el-icon><span>批量导入</span>
            </el-button>
            <span class="task-contact-tip">任务名单可从「选择联系人」勾选，也可上传号码名单批量导入</span>
          </div>
          <div v-if="extraContacts.length" class="task-contact-tags">
            <el-tag
              v-for="(c, i) in extraContacts"
              :key="c.phone + i"
              closable
              size="small"
              class="task-contact-tag"
              @close="removeExtraContact(i)"
            >{{ c.contactName || c.customerName || c.phone }} · {{ c.phone }}</el-tag>
          </div>
        </el-form-item>
        <el-form-item label="名单处理">
          <div class="policy-box">
            <div class="policy-row">
              <el-checkbox v-model="form.removeRestricted">自动剔除命中「受限电话」的号码</el-checkbox>
              <el-checkbox v-model="form.dedupeByPhone">按号码去重，保留最新联系人</el-checkbox>
            </div>
            <div class="policy-tip">任务级策略，对后续每次「批量导入」生效；已并入的名单不受影响</div>
          </div>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" /></el-form-item>
      </el-form>
      <template #footer><div>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </div></template>
    </el-dialog>

    <!-- 名单明细弹窗 -->
    <el-dialog title="任务名单明细" v-model="customerVisible" width="760px" destroy-on-close @closed="clearStuckOverlay">
      <el-table :data="customerList" border size="small">
        <el-table-column prop="customerName" label="客户名称" min-width="160" />
        <el-table-column prop="contactName" label="联系人" width="100" />
        <el-table-column prop="phone" label="电话" width="130" />
        <el-table-column prop="dialStatus" label="拨打状态" width="100">
          <template #default="s"><el-tag size="small">{{ dialStatusText(s.row.dialStatus) }}</el-tag></template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 选择联系人：按任务「档案归属」锁定可选范围，保证列表归属与名单一致 -->
    <ContactPicker v-model="taskContactVisible" :default-type="form.sourceType" :lock-type="form.sourceType" multiple @confirm="handleTaskContactsPicked" />

    <!-- 批量导入号码名单 -->
    <el-dialog title="批量导入号码名单" v-model="importVisible" width="720px" destroy-on-close @closed="clearStuckOverlay">
      <div class="import-steps">
        <div class="import-tip">
          支持 Excel（.xlsx / .xls）与 CSV / TXT。模板列：<b>号码（必填）、联系人、公司名称</b>，表头可保留也可去掉。
        </div>
        <div class="import-toolbar">
          <el-button size="small" @click="downloadTemplate">
            <el-icon><Download /></el-icon><span>下载模板</span>
          </el-button>
          <el-upload
            class="import-uploader"
            :auto-upload="false"
            :show-file-list="false"
            accept=".xlsx,.xls,.csv,.txt"
            :on-change="handleImportFileChange"
          >
            <el-button size="small" type="primary" plain>
              <el-icon><FolderOpened /></el-icon><span>选择文件</span>
            </el-button>
          </el-upload>
          <span v-if="importFileName" class="import-file">{{ importFileName }}</span>
          <span v-else class="import-file muted">未选择文件</span>
        </div>
        <div class="import-policy">
          <span class="policy-label">按任务策略解析</span>
          <span class="policy-chip" :class="{ on: form.removeRestricted }">
            {{ form.removeRestricted ? '自动剔除受限号码' : '保留受限号码' }}
          </span>
          <span class="policy-chip" :class="{ on: form.dedupeByPhone }">
            {{ form.dedupeByPhone ? '按号码去重（保留最新联系人）' : '不去重' }}
          </span>
          <span class="policy-hint">需要调整请关闭本窗口，在任务弹窗「名单处理」里改</span>
        </div>
        <div class="import-parse-row">
          <el-button type="primary" size="small" :loading="importLoading" :disabled="!importFile" @click="parseImport">解析并预览</el-button>
          <span class="import-hint">解析只做校验，不会写入任务；确认后才会并入名单</span>
        </div>

        <template v-if="importResult">
          <div class="import-summary">
            <span class="sum-item">文件行数 <b>{{ importResult.total }}</b></span>
            <span class="sum-item ok">可导入 <b>{{ importResult.valid }}</b></span>
            <span class="sum-item danger">格式错误 <b>{{ (importResult.invalid || []).length }}</b></span>
            <span class="sum-item warn">命中受限 <b>{{ (importResult.restricted || []).length }}</b></span>
            <span class="sum-item">去重覆盖 <b>{{ (importResult.duplicated || []).length }}</b></span>
          </div>

          <div v-if="importIssues.length" class="import-issues">
            <div class="issues-title">需要关注的行（最多展示 8 条）</div>
            <div v-for="(item, i) in importIssues" :key="i" class="issue-row">
              <span class="issue-tag">{{ item.tag }}</span>
              <span class="issue-row-no">{{ item.rowLabel || ('第 ' + item.row + ' 行') }}</span>
              <span class="issue-phone">{{ item.phone || '—' }}</span>
              <span class="issue-reason">{{ item.reason }}</span>
            </div>
          </div>

          <div v-if="(importResult.list || []).length" class="import-preview">
            <div class="preview-title">待并入名单（前 8 条，去重后共 {{ importResult.list.length }} 条）</div>
            <div class="preview-rows">
              <div v-for="(row, i) in importResult.list.slice(0, 8)" :key="i" class="preview-row">
                <span class="preview-phone">{{ row.phone }}</span>
                <span class="preview-contact">{{ row.contactName || '—' }}</span>
                <span class="preview-company">{{ row.customerName || '—' }}</span>
              </div>
            </div>
          </div>
          <div v-else class="empty-tip small">没有可导入的号码，请检查文件内容，或在任务弹窗「名单处理」里关闭自动剔除后重试</div>
        </template>
      </div>
      <template #footer>
        <div>
          <el-button @click="importVisible = false">取消</el-button>
          <el-button type="primary" :loading="importConfirming" :disabled="!importResult || !(importResult.list || []).length" @click="confirmImport">
            并入名单
          </el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 任务执行闭环：进度 / 分配 / 重试 -->
    <TaskProgressDrawer v-model="progressVisible" :task="activeTask" />
    <TaskAssignDrawer v-model="assignVisible" :task="activeTask" @success="handleLoopChanged" />
    <TaskRetryDrawer v-model="retryVisible" :task="activeTask" @success="handleLoopChanged" />
  </div>
</template>
<script>
import {
  getWhTaskPageAPI, createWhTaskAPI, updateWhTaskAPI, getWhTaskCustomersAPI,
  closeWhTaskAPI, reopenWhTaskAPI, getWhSelectorSeatsAPI,
  previewWhTaskImportAPI, downloadWhTaskTemplateAPI
} from '@/api/wh'
import { getWhTaskProgressBatchAPI, pauseWhTaskAPI, resumeWhTaskAPI } from '@/api/wh/task'
import ContactPicker from '../home/components/ContactPicker.vue'
import TaskProgressDrawer from './components/TaskProgressDrawer.vue'
import TaskAssignDrawer from './components/TaskAssignDrawer.vue'
import TaskRetryDrawer from './components/TaskRetryDrawer.vue'

export default {
  components: { ContactPicker, TaskProgressDrawer, TaskAssignDrawer, TaskRetryDrawer },
  data() {
    return {
      loading: false,
      submitLoading: false,
      tableData: [],
      total: 0,
      progressMap: {},
      progressVisible: false,
      assignVisible: false,
      retryVisible: false,
      activeTask: null,
      queryParams: {
        taskName: '', status: '', taskDate: '', sortField: '', sortOrder: '',
        pageNum: 1, pageSize: 10
      },
      dialogVisible: false,
      editingId: null,
      customerVisible: false,
      customerList: [],
      userOptions: [],
      userLoading: false,
      archiveTypes: [
        { label: '客户', value: 'CUSTOMER' },
        { label: '供货商', value: 'SUPPLIER' },
        { label: '承运商', value: 'CARRIER' },
        { label: '服务商', value: 'DEALINGS' },
        { label: '单位同事', value: 'OTHER' }
      ],
      statusFilters: [
        { text: '待拨', value: 'PENDING' },
        { text: '拨打中', value: 'DIALING' },
        { text: '已暂停', value: 'PAUSED' },
        { text: '已完成', value: 'DONE' },
        { text: '已关闭', value: 'CLOSED' }
      ],
      sourceTypeFilters: [
        { text: '客户', value: 'CUSTOMER' },
        { text: '供货商', value: 'SUPPLIER' },
        { text: '承运商', value: 'CARRIER' },
        { text: '服务商', value: 'DEALINGS' },
        { text: '单位同事', value: 'OTHER' }
      ],
      taskContactVisible: false,
      extraContacts: [],
      // 批量导入
      importVisible: false,
      importFile: null,
      importFileName: '',
      importLoading: false,
      importConfirming: false,
      importResult: null,
      form: this.emptyForm()
    }
  },
  computed: {
    seatFilters() {
      // 筛选项 = 已授权坐席 + 当前列表里出现过的坐席（历史任务可能归属已停用授权的人）
      const map = new Map()
      this.userOptions.forEach(u => map.set(String(u.userId), u.userName || String(u.userId)))
      this.tableData.forEach(r => {
        if (r.ownerUserId) map.set(String(r.ownerUserId), r.ownerUserName || String(r.ownerUserId))
      })
      return Array.from(map, ([value, text]) => ({ text, value }))
    },
    /**
     * 导入问题汇总：格式错误 / 命中受限 / 去重覆盖，统一按行展示
     */
    importIssues() {
      const r = this.importResult
      if (!r) return []
      const list = []
      ;(r.invalid || []).forEach(i => list.push({ tag: '格式', row: i.row, phone: i.phone, reason: i.reason }))
      ;(r.restricted || []).forEach(i => list.push({ tag: '受限', row: i.row, phone: i.phone, reason: i.reason || '命中受限电话名单' }))
      ;(r.duplicated || []).forEach(i => list.push({ tag: '去重', rowLabel: '多行重复', phone: i.phone, reason: `同号码重复 ${i.dropped} 次，已保留最新联系人` }))
      return list.slice(0, 8)
    }
  },
  created() {
    this.getList()
    this.loadUsers()
  },
  methods: {
    emptyForm() {
      return {
        taskName: '', sourceType: 'CUSTOMER', ownerUserId: null, ownerUserName: '',
        ownerOrgId: null, planTime: this.today(), remark: '',
        // 任务级名单处理策略：对后续每次批量导入生效
        removeRestricted: true, dedupeByPhone: true
      }
    },
    today() {
      const d = new Date()
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    },
    formatDate(t) {
      if (!t) return '-'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    dateInput(t) {
      if (!t) return ''
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 10)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    },
    formatDay(t) { return this.dateInput(t) || '-' },
    sourceTypeText(t) { return {CUSTOMER:'客户',SUPPLIER:'供货商',CARRIER:'承运商',DEALINGS:'服务商',LOGISTICS:'承运商',OTHER:'单位同事',CLUE:'营销线索',MANUAL:'手工名单'}[t]||t },
    statusText(s) { return {PENDING:'待拨',DIALING:'拨打中',PAUSED:'已暂停',DONE:'已完成',CLOSED:'已关闭'}[s]||s },
    statusTag(s) { return {PENDING:'info',DIALING:'warning',PAUSED:'warning',DONE:'success',CLOSED:'danger'}[s]||'' },
    dialStatusText(s) { return {PENDING:'待拨',DIALING:'回拨中',CONNECTED:'接通',UNREACHED:'未接通'}[s]||s },
    rowClass({ row }) { return row.status === 'PAUSED' ? 'paused-row' : '' },
    emptyProgress() { return { total: 0, called: 0, pending: 0, retryPending: 0, connectRate: 0, callRate: 0 } },
    progressOf(row) {
      return this.progressMap[String(row.id)] || this.emptyProgress()
    },
    progressTitle(row) {
      const p = this.progressOf(row)
      return `总 ${p.total} · 待拨 ${p.pending} · 待重试 ${p.retryPending} · 拨打中 ${p.dialing || 0} · 接通 ${p.connected || 0} · 未接 ${p.unreached || 0}`
    },
    async getList() {
      this.loading = true
      try {
        const r = await getWhTaskPageAPI(this.queryParams)
        if (r.code === 200) {
          this.tableData = r.data.records || []
          this.total = Number(r.data.total) || 0
          this.loadProgress()
        }
      } finally {
        this.loading = false
      }
    },
    async loadProgress() {
      const ids = this.tableData.map(r => r.id).filter(Boolean)
      if (!ids.length) { this.progressMap = {}; return }
      try {
        const r = await getWhTaskProgressBatchAPI(ids)
        if (r.code === 200) {
          const map = {}
          Object.keys(r.data || {}).forEach(key => {
            const p = r.data[key] || {}
            const total = Number(p.total) || 0
            const called = Math.max(total - Number(p.pending || 0) - Number(p.retryPending || 0), 0)
            map[key] = {
              ...p,
              called,
              callRate: total ? Math.min(Math.round(called * 1000 / total) / 10, 100) : 0,
              connectRate: Number(p.connectRate) || 0
            }
          })
          this.progressMap = map
        }
      } catch (e) {
        // 进度是辅助信息，失败时保持列表可用
      }
    },
    openProgress(row) { this.activeTask = row; this.progressVisible = true },
    openAssign(row) { this.activeTask = row; this.assignVisible = true },
    openRetry(row) { this.activeTask = row; this.retryVisible = true },
    handleLoopChanged() {
      this.getList()
    },
    handleCommand(cmd, row) {
      if (cmd === 'pause') this.handlePause(row)
      else if (cmd === 'resume') this.handleResume(row)
      else if (cmd === 'assign') this.openAssign(row)
      else if (cmd === 'retry') this.openRetry(row)
      else if (cmd === 'close') this.handleClose(row)
      else if (cmd === 'reopen') this.handleReopen(row)
    },
    handlePause(row) {
      this.$prompt(`暂停任务「${row.taskName}」后停止派单，已领取的名单不受影响`, '暂停任务', {
        inputPlaceholder: '暂停原因（选填）',
        confirmButtonText: '暂停',
        cancelButtonText: '取消'
      }).then(({ value }) => pauseWhTaskAPI(row.id, { reason: value || '' }))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('任务已暂停')
            this.getList()
          }
        })
        .catch(() => {})
    },
    handleResume(row) {
      this.$confirm('恢复后将立即允许坐席领取名单，确认继续？', '继续任务', { type: 'warning' })
        .then(() => resumeWhTaskAPI(row.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('任务已恢复')
            this.getList()
          }
        })
        .catch(() => {})
    },
    handleSearch() { this.queryParams.pageNum = 1; this.getList() },
    handleReset() {
      this.queryParams = {
        taskName: '', status: '', taskDate: '', sortField: '', sortOrder: '',
        pageNum: 1, pageSize: 10
      }
      this.getList()
    },
    handlePage(p) { this.queryParams.pageNum = p; this.getList() },
    handleSizeChange(size) { this.queryParams.pageSize = size; this.queryParams.pageNum = 1; this.getList() },
    // 表头漏斗：交给后端筛选，禁用本地过滤
    keepRow() { return true },
    handleFilterChange(filters) {
      Object.keys(filters || {}).forEach(key => {
        const values = filters[key] || []
        this.queryParams[key] = values.length ? values[0] : ''
      })
      this.queryParams.pageNum = 1
      this.getList()
    },
    handleSortChange({ prop, order }) {
      if (!order) {
        this.queryParams.sortField = ''
        this.queryParams.sortOrder = ''
      } else {
        this.queryParams.sortField = prop
        this.queryParams.sortOrder = order === 'ascending' ? 'asc' : 'desc'
      }
      this.getList()
    },
    handleAdd() {
      this.editingId = null
      this.form = this.emptyForm()
      this.extraContacts = []
      this.dialogVisible = true
    },
    async handleEdit(row) {
      this.editingId = row.id
      this.form = {
        taskName: row.taskName || '',
        sourceType: row.sourceType || 'CUSTOMER',
        ownerUserId: row.ownerUserId,
        ownerUserName: row.ownerUserName || '',
        ownerOrgId: row.ownerOrgId,
        planTime: this.dateInput(row.planTime),
        remark: row.remark || '',
        removeRestricted: row.removeRestricted !== 0,
        dedupeByPhone: row.dedupeByPhone !== 0
      }
      this.extraContacts = []
      this.dialogVisible = true
      try {
        const r = await getWhTaskCustomersAPI(row.id)
        if (r.code === 200) {
          this.extraContacts = (r.data || []).map(c => ({
            sourceType: c.sourceType || 'MANUAL',
            sourceId: c.sourceId || null,
            customerName: c.customerName || '',
            contactName: c.contactName || '',
            phone: c.phone || ''
          }))
        }
      } catch (e) {
        this.$message.warning('名单加载失败，可直接重新选择联系人')
      }
    },
    openTaskContact() { this.taskContactVisible = true },
    /* ---------------- 批量导入 ---------------- */
    openImport() {
      this.importFile = null
      this.importFileName = ''
      this.importResult = null
      this.importVisible = true
    },
    handleImportFileChange(file) {
      this.importFile = file && file.raw ? file.raw : null
      this.importFileName = file && file.name ? file.name : ''
      this.importResult = null
      // 选完文件直接解析，少点一次按钮
      this.parseImport()
    },
    async parseImport() {
      if (!this.importFile) {
        this.$message.warning('请先选择文件')
        return
      }
      const formData = new FormData()
      formData.append('file', this.importFile)
      // 名单处理策略取自任务，不由导入弹窗单独选择
      formData.append('removeRestricted', String(!!this.form.removeRestricted))
      formData.append('dedupeByPhone', String(!!this.form.dedupeByPhone))
      this.importLoading = true
      try {
        const r = await previewWhTaskImportAPI(formData)
        if (r.code === 200) {
          this.importResult = r.data || null
          if (!this.importResult || !(this.importResult.list || []).length) {
            this.$message.warning('没有解析到可导入的号码，请检查文件内容')
          }
        }
      } finally {
        this.importLoading = false
      }
    },
    // 开关已上移到任务弹窗；任务里改了策略后重开导入即可按新策略解析
    downloadTemplate() {
      downloadWhTaskTemplateAPI().then(blob => {
        const url = window.URL.createObjectURL(new Blob([blob]))
        const a = document.createElement('a')
        a.href = url
        a.download = '外呼任务名单导入模板.xlsx'
        document.body.appendChild(a)
        a.click()
        document.body.removeChild(a)
        window.URL.revokeObjectURL(url)
      })
    },
    confirmImport() {
      const list = (this.importResult && this.importResult.list) || []
      if (!list.length) return
      this.handleTaskContactsPicked({
        list: list.map(row => ({
          type: this.form.sourceType,
          phone: row.phone,
          contactName: row.contactName,
          __archiveName: row.customerName,
          archiveName: row.customerName
        }))
      })
      this.importVisible = false
    },
    /**
     * 选择联系人结果（可一次多个档案的多个联系人）批量追加到任务名单
     */
    handleTaskContactsPicked(payload) {
      const list = (payload && payload.list) || []
      if (!list.length) { return }
      const skipped = []
      let added = 0
      list.forEach(item => {
        if (!item || !item.phone) { return }
        if (this.extraContacts.some(c => c.phone === item.phone)) {
          skipped.push(item.phone)
          return
        }
        this.extraContacts.push({
          sourceType: item.type || this.form.sourceType || 'MANUAL',
          sourceId: item.__archiveId || item.archiveId || null,
          customerName: item.__archiveName || item.archiveName || '',
          contactName: item.contactName || '',
          phone: item.phone
        })
        added++
      })
      if (added) {
        const msg = skipped.length ? `已加入 ${added} 个联系人，${skipped.length} 个号码已在名单里` : `已加入 ${added} 个联系人`
        this.$message.success(msg)
      } else if (skipped.length) {
        this.$message.warning('这些号码都已在名单里：' + skipped.join('、'))
      }
    },
    removeExtraContact(index) {
      this.extraContacts.splice(index, 1)
    },
    buildCustomers() {
      return (this.extraContacts || []).map(c => ({
        sourceType: c.sourceType || this.form.sourceType,
        sourceId: c.sourceId || null,
        customerName: c.customerName || '',
        contactName: c.contactName || '',
        phone: c.phone
      }))
    },
    /**
     * 归属坐席只列「坐席与授权」里启用中的授权人员，避免任务派给没有外呼权限的人
     */
    loadUsers() {
      this.userLoading = true
      getWhSelectorSeatsAPI().then(r => {
        if (r.code === 200) {
          this.userOptions = r.data || []
        }
      }).finally(() => { this.userLoading = false })
    },
    /**
     * 关闭动画竞态兜底：Element Plus 偶发把 overlay 卡在 *-from 态，
     * 残留遮罩层 z-index 高于页面，导致整页点击失效。
     */
    clearStuckOverlay() {
      setTimeout(() => {
        document.querySelectorAll('.el-overlay.dialog-fade-leave-from, .el-overlay.dialog-fade-enter-from').forEach(el => {
          if (el.style.display !== 'none') el.style.display = 'none'
        })
      }, 120)
    },
    handleSeatChange(userId) {
      const user = this.userOptions.find(u => String(u.userId) === String(userId))
      if (!user) { this.form.ownerUserName = ''; this.form.ownerOrgId = null; return }
      this.form.ownerUserName = user.userName
      this.form.ownerOrgId = user.orgId || null
    },
    handleSubmit() {
      if (!this.form.taskName) { this.$message.warning('请输入任务名称'); return }
      if (!this.form.ownerUserId) { this.$message.warning('请选择归属坐席'); return }
      if (!this.form.planTime) { this.$message.warning('请选择任务日期'); return }
      if (!this.extraContacts.length) { this.$message.warning('请通过「指定联系人」添加至少一个号码'); return }
      const payload = {
        taskName: this.form.taskName,
        sourceType: this.form.sourceType,
        ownerUserId: this.form.ownerUserId,
        ownerUserName: this.form.ownerUserName,
        ownerOrgId: this.form.ownerOrgId,
        planTime: this.form.planTime,
        remark: this.form.remark,
        removeRestricted: !!this.form.removeRestricted,
        dedupeByPhone: !!this.form.dedupeByPhone,
        customers: this.buildCustomers()
      }
      this.submitLoading = true
      const done = r => {
        this.submitLoading = false
        if (r.code === 200) {
          this.$message.success(this.editingId ? '已保存' : '创建成功')
          this.dialogVisible = false
          this.getList()
        }
      }
      if (this.editingId) {
        payload.id = this.editingId
        updateWhTaskAPI(payload).then(done).catch(() => { this.submitLoading = false })
      } else {
        createWhTaskAPI(payload).then(done).catch(() => { this.submitLoading = false })
      }
    },
    handleView(row) {
      getWhTaskCustomersAPI(row.id).then(r => {
        if (r.code === 200) {
          this.customerList = r.data || []
          this.customerVisible = true
        }
      })
    },
    handleClose(row) {
      this.$confirm(
        `确认关闭任务「${row.taskName}」？关闭后名单停止拨打，后续可重新开启。`,
        '关闭外呼任务',
        { type: 'warning', confirmButtonText: '关闭任务', cancelButtonText: '再想想' }
      ).then(() => closeWhTaskAPI(row.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已关闭')
            this.getList()
          }
        })
        .catch(() => {})
    },
    handleReopen(row) { reopenWhTaskAPI(row.id).then(r => { if (r.code === 200) { this.$message.success('已重开'); this.getList() } }) }
  }
}
</script>
<style lang="scss" scoped>
.search-spacer { flex: 1; }
/* 窄屏（1366 及以下）表格按列宽总和横向滚动，避免右侧「创建时间」「操作」被裁掉；
   wh-ui.scss 里 .card-wrap 统一设了 overflow:hidden，这里必须提高优先级覆盖 */
.card-wrap { overflow-x: auto !important; overflow-y: hidden !important; }
.task-contact-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.task-contact-tip { color: #667085; font-size: 12px; line-height: 18px; }
.seat-tip { margin-top: 4px; color: #667085; font-size: 12px; line-height: 18px; }
.task-contact-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 8px; }
.task-contact-tag { max-width: 100%; }

/* ---------------- 批量导入 ---------------- */
.import-steps { display: flex; flex-direction: column; gap: 12px; }
.import-tip { padding: 10px 12px; border-radius: var(--wh-radius-sm); background: var(--wh-surface-subtle); color: var(--wh-text-secondary); font-size: 12px; line-height: 20px; b { color: var(--wh-text-regular); font-weight: 600; } }
.import-toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; }
.import-uploader { display: inline-block; }
.import-file { color: var(--wh-text-regular); font-size: 12px; }
.import-file.muted { color: var(--wh-text-tertiary); }
.import-policy {
  display: flex; align-items: center; flex-wrap: wrap; gap: 8px;
  padding: 8px 12px;
  border: 1px dashed var(--wh-border-light);
  border-radius: var(--wh-radius-sm);
  background: var(--wh-surface-subtle);
  font-size: 12px;
}
.policy-label { color: var(--wh-text-tertiary); }
.policy-chip {
  padding: 1px 8px;
  border-radius: 10px;
  background: #fff;
  border: 1px solid var(--wh-border-light);
  color: var(--wh-text-secondary);
  line-height: 18px;
}
.policy-chip.on { background: var(--wh-primary-soft, #eef4ff); border-color: var(--wh-primary-border, #c7d8ff); color: var(--wh-primary, #2563eb); }
.policy-hint { color: var(--wh-text-tertiary); margin-left: auto; }
/* 任务弹窗里的名单处理策略 */
.policy-box { width: 100%; }
.policy-row { display: flex; flex-wrap: wrap; gap: 4px 20px; }
.policy-tip { color: var(--wh-text-tertiary); font-size: 12px; line-height: 18px; margin-top: 2px; }
.import-parse-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.import-hint { color: var(--wh-text-tertiary); font-size: 12px; }
.import-summary {
  display: flex; flex-wrap: wrap; gap: 6px 18px;
  padding: 10px 12px;
  border: 1px solid var(--wh-border-light);
  border-radius: var(--wh-radius-sm);
  background: #fcfdff;
  color: var(--wh-text-secondary);
  font-size: 12px;
  b { margin-left: 2px; color: var(--wh-text); font-weight: 650; font-variant-numeric: tabular-nums; }
  .ok b { color: var(--wh-success); }
  .danger b { color: var(--wh-danger); }
  .warn b { color: var(--wh-warning); }
}
.import-issues { display: flex; flex-direction: column; gap: 4px; }
.issues-title { color: var(--wh-text-secondary); font-size: 12px; font-weight: 600; }
.issue-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; color: var(--wh-text-regular); font-size: 12px; line-height: 20px; }
.issue-tag {
  padding: 0 6px; border-radius: 4px;
  background: var(--wh-warning-soft); color: var(--wh-warning);
  font-size: 11px;
}
.issue-row-no, .issue-phone { color: var(--wh-text-secondary); font-variant-numeric: tabular-nums; }
.issue-reason { color: var(--wh-text-tertiary); }
.import-preview { display: flex; flex-direction: column; gap: 6px; }
.preview-title { color: var(--wh-text-secondary); font-size: 12px; font-weight: 600; }
.preview-rows { display: flex; flex-direction: column; border: 1px solid var(--wh-border-light); border-radius: var(--wh-radius-sm); overflow: hidden; }
.preview-row {
  display: grid;
  grid-template-columns: 132px 110px 1fr;
  gap: 8px;
  padding: 6px 12px;
  font-size: 12px;
  color: var(--wh-text-regular);
  & + & { border-top: 1px solid var(--wh-border-light); }
  &:nth-child(even) { background: #fcfdff; }
  .preview-phone { font-variant-numeric: tabular-nums; }
  .preview-contact, .preview-company { color: var(--wh-text-secondary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
}
.table-footer { display: flex; justify-content: flex-end; padding-top: 12px; }
.task-progress-cell { display: flex; flex-direction: column; gap: 2px; }
.task-progress-text { color: #667085; font-size: 11px; line-height: 14px; font-variant-numeric: tabular-nums; }
.retry-count { color: #b54708; font-weight: 600; font-variant-numeric: tabular-nums; }
:deep(.paused-row) { background: #fbfaf6; }
@media (max-width: 768px) {
  .search-spacer { display: none; }
  .page-action { margin-left: 0 !important; }
  .table-footer { justify-content: flex-start; }
}
@import "../wh-ui.scss";
</style>
