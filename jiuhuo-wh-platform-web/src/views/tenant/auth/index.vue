<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>坐席与授权</h2>
        <p>为本企业员工开通外呼坐席，启用即占用坐席配额（停用不占用）</p>
      </div>
      <div class="quota-box">
        <div class="quota-title">坐席总览</div>
        <div class="app-quota-list">
          <div v-for="a in appQuotas" :key="a.appId || 'unbound'" class="app-quota" :class="{ full: !a.unlimited && a.used >= a.quota, unbound: a.unbound }">
            <div class="aq-head">
              <span class="aq-name" :title="a.appName">{{ a.appName }}</span>
              <span class="aq-num"><b>{{ a.used }}</b> / {{ a.unlimited ? '不限' : a.quota }}</span>
            </div>
            <div class="bar"><div class="bar-fill" :style="{ width: (a.usagePercent || 0) + '%' }"></div></div>
            <el-tooltip placement="bottom" :disabled="!a.orgs || !a.orgs.length">
              <template #content>
                <div v-for="o in a.orgs" :key="o.orgName">{{ o.orgName }}：{{ o.used }} 个</div>
              </template>
              <span class="aq-orgs">{{ a.unbound ? '编辑授权时指定应用即可归位' : (a.orgs && a.orgs.length ? a.orgs.length + ' 个组织在用' : '暂无占用') }}</span>
            </el-tooltip>
          </div>
          <div v-if="!appQuotas.length" class="aq-empty">平台尚未为本企业分配应用</div>
        </div>
      </div>
    </div>

    <div class="toolbar">
      <wh-org-select v-model="queryParams.orgId" :tenant-id="tenantId" width="200px" @change="handleSearch" />
      <el-select v-model="queryParams.appId" placeholder="全部应用" clearable style="width: 170px" @change="handleSearch">
        <el-option v-for="a in appQuotas.filter(x => x.appId)" :key="a.appId" :label="a.appName" :value="String(a.appId)" />
      </el-select>
      <el-input v-model="queryParams.userName" placeholder="员工姓名" clearable style="width: 160px" @keyup.enter="handleSearch" />
      <el-select v-model="queryParams.authStatus" placeholder="授权状态" clearable style="width: 120px">
        <el-option label="启用" :value="1" />
        <el-option label="停用" :value="0" />
      </el-select>
      <el-button type="primary" @click="handleSearch">查询</el-button>
      <el-button @click="handleReset">重置</el-button>
      <div class="flex-1"></div>
      <el-button type="primary" v-perm="'btn.tenant.auth.create'" @click="handleAdd">新增授权</el-button>
    </div>

    <el-table v-loading="loading" :data="tableData" border>
      <el-table-column prop="appName" label="应用" min-width="120">
        <template #default="{ row }">{{ row.appName || '未绑定' }}</template>
      </el-table-column>
      <el-table-column prop="orgName" label="组织" min-width="110">
        <template #default="{ row }">{{ row.orgName || '本企业（不限组织）' }}</template>
      </el-table-column>
      <el-table-column prop="deptName" label="部门" min-width="95">
        <template #default="{ row }">{{ row.deptName || '—' }}</template>
      </el-table-column>
      <el-table-column prop="userName" label="员工" min-width="80" />
      <el-table-column prop="displayPhone" label="外显号码" min-width="112" />
      <el-table-column prop="authStatus" label="授权状态" width="80" align="center">
        <template #default="{ row }">
          <el-switch v-model="row.authStatus" :active-value="1" :inactive-value="0" @change="handleToggleStatus(row)" />
        </template>
      </el-table-column>
      <el-table-column prop="authTime" label="授权时间" width="112">
        <template #default="{ row }">{{ formatDate(row.authTime) }}<div class="sub">{{ formatTime(row.authTime) }}</div></template>
      </el-table-column>
      <el-table-column label="本月通话" width="125" align="center">
        <template #default="{ row }">
          <span class="usage-cell">{{ row.monthCallCount || 0 }} 次 · ¥{{ Number(row.monthFee || 0).toFixed(2) }}<div class="sub">接通 {{ row.monthConnectedCount || 0 }} 次</div></span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="125" fixed="right">
        <template #default="{ row }">
          <el-button type="text" size="small" v-perm="'btn.tenant.auth.edit'" @click="handleEdit(row)">编辑</el-button>
          <el-button type="text" size="small" class="del-btn" v-perm="'btn.tenant.auth.delete'" @click="handleDelete(row)">删除</el-button>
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
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="所属应用" prop="appId">
          <el-select v-model="form.appId" placeholder="选择平台分配给本企业的应用" style="width: 100%" @change="handleAppChange">
            <el-option
              v-for="a in appQuotas.filter(x => x.appId)"
              :key="a.appId"
              :label="a.appName + '（已用 ' + a.used + ' / ' + (a.unlimited ? '不限' : a.quota) + '）'"
              :value="String(a.appId)"
              :disabled="!a.unlimited && a.used >= a.quota"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="所属组织">
          <wh-org-select v-model="form.orgId" :tenant-id="tenantId" width="100%" @change="handleFormOrgChange" />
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
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
        <div class="dialog-tip">
          <template v-if="selectedApp">
            「{{ selectedApp.appName }}」已用 <b>{{ selectedApp.used }}</b> / 上限 <b>{{ selectedApp.unlimited ? '不限' : selectedApp.quota }}</b>，启用本坐席后占用 1 个名额
          </template>
          <template v-else>请选择应用后查看该应用的坐席配额</template>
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
  getWhTenantAuthPageAPI,
  saveWhTenantAuthAPI,
  toggleWhTenantAuthStatusAPI,
  deleteWhTenantAuthAPI,
  getWhTenantAppQuotasAPI,
  getWhSelectorUsersAPI
} from '@/api/wh'
import request from '@/utils/request'

export default {
  name: 'WhTenantAuth',
  data() {
    return {
      tenantId: '',
      loading: false,
      submitLoading: false,
      userLoading: false,
      tableData: [],
      total: 0,
      appQuotas: [],
      userOptions: [],
      queryParams: { userName: '', orgId: '', appId: '', authStatus: null, pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      dialogTitle: '新增授权',
      form: { id: null, userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '', orgId: '', orgName: '', appId: '', appName: '' },
      rules: {
        appId: [{ required: true, message: '请选择所属应用', trigger: 'change' }],
        userId: [{ required: true, message: '请选择员工', trigger: 'change' }],
        displayPhone: [
          { required: true, message: '请填写外显号码', trigger: 'blur' },
          { pattern: /^1\d{10}$/, message: '请输入正确的 11 位手机号', trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    selectedApp() {
      if (!this.form.appId) return null
      return this.appQuotas.find(a => String(a.appId) === String(this.form.appId)) || null
    }
  },
  async created() {
    const res = await request.get('/wh/auth/userinfo')
    this.tenantId = (res.data && res.data.tenantId) || ''
    this.loadData()
    this.loadAppQuotas()
  },
  methods: {
    async loadData() {
      this.loading = true
      try {
        const res = await getWhTenantAuthPageAPI(this.queryParams)
        if (res.code === 200) {
          // 用量字段可能缺失（新授权行未回填），统一补 0 避免整列空白
          this.tableData = (res.data.records || []).map(r => ({
            monthCallCount: 0,
            monthConnectedCount: 0,
            monthFee: 0,
            ...r
          }))
          this.total = res.data.total || 0
        }
      } finally {
        this.loading = false
      }
    },
    async loadQuota() {
      await this.loadAppQuotas()
    },
    async loadAppQuotas() {
      const res = await getWhTenantAppQuotasAPI()
      if (res.code === 200) {
        this.appQuotas = res.data || []
      }
    },
    handleSearch() {
      this.queryParams.pageNum = 1
      this.loadData()
      this.loadAppQuotas()
    },
    handleReset() {
      this.queryParams = { userName: '', orgId: '', appId: '', authStatus: null, pageNum: 1, pageSize: 10 }
      this.loadData()
      this.loadAppQuotas()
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
      // 只有一个应用时直接选中，减少一次点击
      const only = this.appQuotas.length === 1 ? String(this.appQuotas[0].appId) : ''
      const onlyApp = this.appQuotas.length === 1 ? this.appQuotas[0].appName : ''
      this.form = {
        id: null, userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '',
        orgId: this.queryParams.orgId || '', orgName: '', appId: only, appName: onlyApp
      }
      this.loadUsers()
      this.dialogVisible = true
    },
    handleEdit(row) {
      this.dialogTitle = '编辑授权'
      this.form = Object.assign({}, row, { orgId: String(row.orgId || 0), appId: row.appId ? String(row.appId) : '' })
      if (row.userName && this.userOptions.length === 0) {
        this.loadUsers().then(() => {
          this.form.userId = row.userId ? String(row.userId) : null
        })
      } else {
        this.form.userId = row.userId ? String(row.userId) : null
      }
      this.dialogVisible = true
    },
    handleAppChange(val) {
      const app = this.appQuotas.find(a => String(a.appId) === String(val))
      this.form.appName = app ? app.appName : ''
    },
    async loadUsers() {
      this.userLoading = true
      try {
        const res = await getWhSelectorUsersAPI({ orgId: this.form.orgId || 0 })
        if (res.code === 200) {
          this.userOptions = res.data || []
        }
      } finally {
        this.userLoading = false
      }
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
      toggleWhTenantAuthStatusAPI({ id: row.id, status: row.authStatus }).then(res => {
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
        deleteWhTenantAuthAPI({ id: row.id }).then(res => {
          if (res.code === 200) {
            this.$message.success('已删除')
            this.loadData()
            this.loadQuota()
          }
        })
      }).catch(() => {})
    },
    handleSubmit() {
      this.$refs.formRef.validate(valid => {
        if (!valid) return
        this.submitLoading = true
        saveWhTenantAuthAPI(this.form).then(res => {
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
      this.form = { id: null, userId: null, userName: '', deptId: null, deptName: '', displayPhone: '', authStatus: 1, remark: '', orgId: '', orgName: '', appId: '', appName: '' }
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
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.page-head { gap: 16px; }
.quota-box { min-width: 360px; padding: 10px 12px; border: 1px solid #e4e7ec; border-radius: 10px; background: #fbfcfe; }
.quota-title { color: #667085; font-size: 12px; line-height: 18px; font-weight: 600; letter-spacing: .2px; }
.app-quota-list { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 6px; }
.app-quota { min-width: 148px; padding: 8px 10px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.app-quota.full { border-color: #f3c6c1; background: #fff8f7; }
.app-quota.unbound { border-style: dashed; background: #fbfbfd; }
.app-quota.unbound .aq-name { color: #875100; }
.aq-head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; }
.aq-name { max-width: 120px; overflow: hidden; color: #1d2433; font-size: 12px; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.aq-num { color: #667085; font-size: 12px; white-space: nowrap; }
.aq-num b { color: #1d2433; font-size: 14px; }
.aq-orgs { display: inline-block; margin-top: 4px; color: #667085; font-size: 11px; line-height: 16px; cursor: default; }
.aq-empty { color: #98a2b3; font-size: 12px; line-height: 20px; }
.bar { height: 4px; margin-top: 8px; border-radius: 2px; background: #edf0f3; overflow: hidden; }
.bar-fill { height: 100%; background: var(--wh-brand); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.flex-1 { flex: 1; }
.tenant-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.usage-cell { color: #3d4351; font-size: 12px; }
.sub { color: #667085; font-size: 12px; line-height: 18px; }
.del-btn { color: #b42318; }
.dialog-tip { margin: 4px 0 0 88px; color: #667085; font-size: 12px; line-height: 18px; }
@media (max-width: 768px) {
  .quota-box { width: 100%; min-width: 0; }
  .dialog-tip { margin-left: 0; }
}
</style>



