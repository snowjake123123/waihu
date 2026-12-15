<template>
  <div class="platform-page">
    <div class="page-head">
      <div>
        <h2>跨租户授权</h2>
        <p>平台代维场景：可给任意租户/组织的员工开通外呼坐席，启用即占用该租户/组织在「应用与坐席分配」中的配额</p>
      </div>
      <div class="quota-box">
        <template v-if="queryParams.tenantId">
          <div class="quota-line">
            配额：<b>{{ quotaText }}</b>
            <span class="sep">|</span>
            已授权 <b>{{ quota.authorized || 0 }}</b>
            <span class="sep">|</span>
            剩余 <b>{{ remainText }}</b>
          </div>
          <div class="bar"><div class="bar-fill" :style="{ width: (quota.usagePercent || 0) + '%' }"></div></div>
          <div class="quota-sub">{{ quota.appName ? '绑定应用：' + quota.appName : '该租户/组织未分配应用，配额不生效' }}</div>
        </template>
        <div v-else class="quota-empty">选择租户（和组织）后显示配额占用</div>
      </div>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="queryParams.tenantId" width="200px" placeholder="全部租户（默认当前租户）" @change="handleTenantChange" />
      <wh-org-select v-model="queryParams.orgId" :tenant-id="queryParams.tenantId" width="180px" @change="handleSearch" />
      <el-input v-model="queryParams.userName" placeholder="员工姓名" clearable style="width: 160px" @keyup.enter="handleSearch" />
      <el-select v-model="queryParams.authStatus" placeholder="授权状态" clearable style="width: 120px">
        <el-option label="启用" :value="1" />
        <el-option label="停用" :value="0" />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
      <div class="flex-1"></div>
      <el-button type="primary" v-perm="'btn.platform.auth.create'" @click="handleAdd">新增授权</el-button>
    </div>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column label="租户" min-width="120">
        <template #default="{ row }">{{ tenantLabel(row.tenantId) || row.tenantId }}</template>
      </el-table-column>
      <el-table-column label="组织" min-width="105">
        <template #default="{ row }">{{ row.orgName || '租户级' }}</template>
      </el-table-column>
      <el-table-column prop="userName" label="员工" min-width="75" />
      <el-table-column prop="deptName" label="部门" min-width="95">
        <template #default="{ row }">{{ row.deptName || '—' }}</template>
      </el-table-column>
      <el-table-column prop="displayPhone" label="外显号码" min-width="120" />
      <el-table-column prop="authStatus" label="状态" width="70" align="center">
        <template #default="{ row }">
          <el-switch v-model="row.authStatus" :active-value="1" :inactive-value="0" @change="handleToggleStatus(row)" />
        </template>
      </el-table-column>
      <el-table-column prop="authTime" label="授权时间" width="112">
        <template #default="{ row }">{{ formatDate(row.authTime) }}<div class="sub">{{ formatTime(row.authTime) }}</div></template>
      </el-table-column>
      <el-table-column label="本月通话/话费" width="108" align="center">
        <template #default="{ row }">
          <span class="usage-cell">{{ row.monthCallCount || 0 }} 次 · ¥{{ Number(row.monthFee || 0).toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center">
        <template #default="{ row }">
          <el-button type="text" size="small" v-perm="'btn.platform.auth.edit'" @click="handleEdit(row)">编辑</el-button>
          <el-button type="text" size="small" class="del-btn" v-perm="'btn.platform.auth.delete'" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-if="Number(total) > 0"
        background
        :current-page="queryParams.pageNum"
        :page-size="queryParams.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="86px">
        <el-form-item label="所属租户" prop="tenantId">
          <wh-tenant-select v-model="form.tenantId" width="100%" @change="handleFormTenantChange" />
        </el-form-item>
        <el-form-item label="所属组织">
          <wh-org-select v-model="form.orgId" :tenant-id="form.tenantId" width="100%" @change="handleFormOrgChange" />
        </el-form-item>
        <el-form-item label="员工" prop="userId">
          <el-select
            v-model="form.userId"
            filterable
            :loading="userLoading"
            placeholder="按姓名/手机号搜索"
            style="width: 100%"
            @change="handleUserChange"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="u.userName + (u.deptName ? '（' + u.deptName + '）' : '') + (u.phone ? ' ' + u.phone : '')"
              :value="u.userId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="部门">
          <el-input v-model="form.deptName" placeholder="选择员工后自动带出" />
        </el-form-item>
        <el-form-item label="外显号码" prop="displayPhone">
          <el-input v-model="form.displayPhone" placeholder="11 位手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="授权状态">
          <el-radio-group v-model="form.authStatus">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填，例如代维开通原因" />
        </el-form-item>
        <div class="dialog-tip">
          该租户/组织已授权 <b>{{ quota.authorized || 0 }}</b> / 上限 <b>{{ quotaText }}</b>，启用本坐席后占用 1 个名额
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getWhPhoneAuthPageAPI,
  saveWhPhoneAuthAPI,
  toggleWhPhoneAuthStatusAPI,
  deleteWhPhoneAuthAPI,
  getWhPhoneAuthQuotaAPI,
  getWhSelectorUsersAPI
} from '@/api/wh'
import { tenantLabel } from '@/utils/wh-dict'

export default {
  name: 'WhPlatformAuth',
  data() {
    return {
      loading: false,
      submitLoading: false,
      userLoading: false,
      tableData: [],
      total: 0,
      quota: {},
      userOptions: [],
      queryParams: { tenantId: '', orgId: '', userName: '', authStatus: null, pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      dialogTitle: '新增授权',
      form: { id: null, tenantId: '', orgId: '0', userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '' },
      rules: {
        tenantId: [{ required: true, message: '请选择租户', trigger: 'change' }],
        userId: [{ required: true, message: '请选择员工', trigger: 'change' }],
        displayPhone: [
          { required: true, message: '请填写外显号码', trigger: 'blur' },
          { pattern: /^1\d{10}$/, message: '请输入正确的 11 位手机号', trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    quotaText() {
      return this.quota.quota > 0 ? this.quota.quota + ' 个' : '不限'
    },
    remainText() {
      if (!this.quota.bound || this.quota.quota <= 0) return '不限'
      return (this.quota.remaining || 0) + ' 个'
    }
  },
  created() {
    this.loadData()
    this.loadQuota()
  },
  methods: {
    tenantLabel,
    async loadData() {
      this.loading = true
      try {
        const res = await getWhPhoneAuthPageAPI(this.queryParams)
        if (res.code === 200) {
          this.tableData = res.data.records || []
          this.total = res.data.total || 0
        }
      } finally {
        this.loading = false
      }
    },
    async loadQuota() {
      if (!this.queryParams.tenantId) {
        this.quota = {}
        return
      }
      const res = await getWhPhoneAuthQuotaAPI({ tenantId: this.queryParams.tenantId, orgId: this.queryParams.orgId || 0 })
      if (res.code === 200) {
        this.quota = res.data || {}
      }
    },
    handleTenantChange() {
      this.queryParams.orgId = ''
      this.handleSearch()
    },
    handleSearch() {
      this.queryParams.pageNum = 1
      this.loadData()
      this.loadQuota()
    },
    handleReset() {
      this.queryParams = { tenantId: '', orgId: '', userName: '', authStatus: null, pageNum: 1, pageSize: 10 }
      this.loadData()
      this.loadQuota()
    },
    handleSizeChange(size) {
      this.queryParams.pageSize = size
      this.queryParams.pageNum = 1
      this.loadData()
    },
    handlePageChange(page) {
      this.queryParams.pageNum = page
      this.loadData()
    },
    handleAdd() {
      this.dialogTitle = '新增授权'
      this.form = { id: null, tenantId: this.queryParams.tenantId || '', orgId: this.queryParams.orgId || '0', userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '' }
      this.loadUsers()
      this.dialogVisible = true
    },
    handleEdit(row) {
      this.dialogTitle = '编辑授权'
      this.form = Object.assign({}, row, { tenantId: String(row.tenantId || ''), orgId: String(row.orgId || 0) })
      this.loadUsers().then(() => {
        this.form.userId = row.userId ? String(row.userId) : null
      })
      this.dialogVisible = true
    },
    async loadUsers() {
      if (!this.form.tenantId) {
        this.userOptions = []
        return
      }
      this.userLoading = true
      try {
        const res = await getWhSelectorUsersAPI({ tenantId: this.form.tenantId, orgId: this.form.orgId || 0 })
        if (res.code === 200) {
          this.userOptions = res.data || []
        }
      } finally {
        this.userLoading = false
      }
    },
    handleFormTenantChange() {
      this.form.orgId = '0'
      this.form.userId = null
      this.loadUsers()
    },
    handleFormOrgChange() {
      this.form.userId = null
      this.loadUsers()
    },
    handleUserChange(userId) {
      const user = this.userOptions.find(u => String(u.userId) === String(userId))
      if (!user) return
      this.form.userName = user.userName
      if (user.deptId) {
        this.form.deptId = String(user.deptId)
        this.form.deptName = user.deptName || ''
      }
      if (!this.form.displayPhone && user.phone) {
        this.form.displayPhone = user.phone
      }
    },
    handleToggleStatus(row) {
      toggleWhPhoneAuthStatusAPI({ id: row.id, status: row.authStatus }).then(res => {
        if (res.code === 200) {
          this.$message.success('状态已更新')
          this.loadQuota()
        } else {
          row.authStatus = row.authStatus === 1 ? 0 : 1
          this.$message.error(res.message || '操作失败')
        }
      })
    },
    handleDelete(row) {
      this.$confirm(`确认删除「${row.userName}」的外呼授权？`, '提示', { type: 'warning' }).then(() => {
        deleteWhPhoneAuthAPI({ id: row.id }).then(res => {
          if (res.code === 200) {
            this.$message.success('已删除')
            this.loadData()
          }
        })
      }).catch(() => {})
    },
    handleSubmit() {
      this.$refs.formRef.validate(valid => {
        if (!valid) return
        this.submitLoading = true
        saveWhPhoneAuthAPI(this.form).then(res => {
          if (res.code === 200) {
            this.$message.success(this.form.id ? '编辑成功' : '新增成功')
            this.dialogVisible = false
            this.loadData()
            this.loadQuota()
          } else {
            this.$message.error(res.message || '保存失败')
          }
        }).finally(() => {
          this.submitLoading = false
        })
      })
    },
    resetForm() {
      this.form = { id: null, tenantId: '', orgId: '0', userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '' }
      this.$refs.formRef && this.$refs.formRef.clearValidate()
    },
    formatDate(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    },
    formatTime(v) {
      if (!v) return ''
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${p(d.getHours())}:${p(d.getMinutes())}`
    }
  }
}
</script>

<style scoped>
.platform-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.page-head { gap: 16px; }
.page-head p { max-width: 720px; }
.quota-box { min-width: 320px; padding: 8px 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.quota-line { color: #3d4351; font-size: 12px; line-height: 20px; }
.quota-line b { color: #1d2433; }
.sep { margin: 0 8px; color: #667085; }
.bar { height: 4px; margin-top: 8px; border-radius: 2px; background: #edf0f3; overflow: hidden; }
.bar-fill { height: 100%; background: var(--wh-brand); }
.quota-sub { margin-top: 4px; color: #667085; font-size: 12px; line-height: 18px; }
.quota-empty { padding: 4px 0; color: #667085; font-size: 12px; }
.usage-cell { color: #3d4351; font-size: 12px; }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.flex-1 { flex: 1; }
.platform-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.sub { color: #667085; font-size: 12px; line-height: 18px; }
.del-btn { color: #b42318; }
.dialog-tip { margin: 4px 0 0 86px; color: #667085; font-size: 12px; line-height: 18px; }
@media (max-width: 768px) {
  .quota-box { width: 100%; min-width: 0; }
  .dialog-tip { margin-left: 0; }
}
</style>
