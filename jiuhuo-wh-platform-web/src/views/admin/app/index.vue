<template>
  <div v-loading="loading" class="app-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">应用与坐席</h2>
      <el-button type="primary" v-perm="'btn.platform.app.create'" @click="openCreate"><el-icon><Plus /></el-icon><span>分配应用</span></el-button>
    </div>

    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="应用名称" clearable style="width: 180px" @keyup.enter="search" />
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="210px" @change="search" />
      <el-select v-model="query.accountId" placeholder="全部云账号" clearable style="width: 200px" @change="search">
        <el-option v-for="a in accounts" :key="a.id" :label="a.accountName" :value="a.id" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column label="应用名称" min-width="135">
        <template #default="{ row }">
          {{ row.appName }}<div class="sub">标识 {{ row.appId || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="分配租户" min-width="125">
        <template #default="{ row }">{{ tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="坐席配额" width="140" align="center">
        <template #default="{ row }">
          <el-tooltip content="已用坐席取「电话授权」中绑定了该应用且启用中的人数，实时统计" placement="top">
            <span :class="{ 'seat-full': row.seatQuota > 0 && row.seatUsed >= row.seatQuota }">已用 {{ row.seatUsed || 0 }} / {{ row.seatQuota > 0 ? row.seatQuota : '不限' }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="75" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="线路 / 云账号" min-width="120">
        <template #default="{ row }">
          <el-tag effect="light" :type="row.provider === 'TENCENT_TCCC' ? 'success' : 'primary'">{{ providerLabel(row.provider) }}</el-tag>
          <div class="sub">{{ accountName(row.accountId) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="座席账号" min-width="125">
        <template #default="{ row }">{{ row.staffId || '-' }}<div class="sub">{{ row.staffMobile || '' }}</div></template>
      </el-table-column>
      <el-table-column label="操作" width="120" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-perm="'btn.platform.app.edit'" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-perm="'btn.platform.app.delete'" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无应用</div></template>
    </el-table>

    <div class="pager">
      <el-pagination background
        v-if="Number(total) > 0"
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑应用' : '分配应用'" width="660px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="136px">
        <el-form-item label="所属云账号" prop="accountId">
          <el-select v-model="form.accountId" style="width: 100%" :disabled="!!form.id" @change="onAccountChange">
            <el-option v-for="a in accounts" :key="a.id" :label="a.accountName + '（' + providerLabel(a.provider) + '）'" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item :label="appIdLabel" prop="appId">
          <el-input v-model="form.appId" :placeholder="appIdPlaceholder" />
        </el-form-item>
        <el-form-item label="应用名称" prop="appName">
          <el-input v-model="form.appName" placeholder="如：A 公司外呼应用" />
        </el-form-item>
        <el-form-item label="分配租户" prop="tenantId">
          <wh-tenant-select v-model="form.tenantId" width="100%" @change="onTenantChange" />
        </el-form-item>
        <el-form-item label="坐席配额">
          <div class="seat-editor">
            <el-input-number v-model="form.seatQuota" :min="0" :step="1" :precision="0" controls-position="right" style="width: 132px" />
            <span class="seat-unit">个坐席</span>
            <span class="seat-note">给该租户开通多少个坐席，0 表示不限</span>
          </div>
          <div class="seat-live">
            该租户当前已用 <b>{{ seatInfo.authorized || 0 }}</b> 个坐席（全租户合计）
            <span class="seat-src">具体哪个组织的哪个员工占用，由企业在「坐席与授权」中分配</span>
          </div>
        </el-form-item>
        <el-form-item label="默认外显号码">
          <el-input v-model="form.caller" placeholder="为空取坐席授权号码" style="width: 300px" />
        </el-form-item>
        <el-form-item :label="staffIdLabel">
          <el-input v-model="form.staffId" :placeholder="staffIdPlaceholder" style="width: 300px" />
        </el-form-item>
        <el-form-item v-if="form.provider === 'TENCENT_TCCC'" label="座席手机号">
          <el-input v-model="form.staffMobile" placeholder="如 13572541181" style="width: 300px" />
        </el-form-item>
        <el-form-item v-if="form.provider === 'TENCENT_TCCC'" label="强制手机外呼">
          <el-switch v-model="form.forceUseMobile" :active-value="1" :inactive-value="0" active-text="开启" inactive-text="关闭" />
        </el-form-item>
        <el-form-item v-if="form.provider === 'TENCENT_TCCC'" label="接口动作 / 版本">
          <el-input v-model="form.apiAction" placeholder="CreateCallOutSession" style="width: 200px" />
          <el-input v-model="form.apiVersion" placeholder="2020-02-10" style="width: 160px; margin-left: 8px" />
        </el-form-item>
        <el-form-item v-if="form.provider === 'ALI_CCC'" label="技能组 ID（可选）">
          <el-input v-model="form.extraJson" placeholder="阿里云技能组 ID" style="width: 300px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformAppPageAPI,
  savePlatformAppAPI,
  deletePlatformAppAPI,
  getPlatformAccountPageAPI,
  getPlatformOptionsAPI
} from '@/api/wh/platform'
import { getWhTenantAppQuotasAPI } from '@/api/wh'
import { tenantLabel } from '@/utils/wh-dict'

export default {
  name: 'PlatformAppPanel',
  data() {
    return {
      loading: false,
      saving: false,
      list: [],
      total: 0,
      accounts: [],
      providers: [],
      // 弹窗内实时坐席占用（取自电话授权）
      seatInfo: { authorized: 0, remaining: -1, bound: false, appName: '' },
      query: { keyword: '', tenantId: '', accountId: '', pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      form: {},
      rules: {
        accountId: [{ required: true, message: '请选择云账号', trigger: 'change' }],
        appId: [{ required: true, message: '请输入应用标识', trigger: 'blur' }],
        appName: [{ required: true, message: '请输入应用名称', trigger: 'blur' }],
        tenantId: [{ required: true, message: '请选择分配租户', trigger: 'change' }]
      }
    }
  },
  computed: {
    appIdLabel() {
      if (this.form.provider === 'ALI_CCC') return '呼叫中心实例 ID'
      if (this.form.provider === 'GENERIC_HTTP') return '网关地址'
      return '应用 SdkAppId'
    },
    appIdPlaceholder() {
      if (this.form.provider === 'ALI_CCC') return '阿里云云呼叫中心实例 ID'
      if (this.form.provider === 'GENERIC_HTTP') return 'http(s)://网关/dial'
      return '腾讯云联络中心应用 SdkAppId'
    },
    staffIdLabel() {
      return this.form.provider === 'ALI_CCC' ? '坐席用户 ID' : '座席账号（座席邮箱）'
    },
    staffIdPlaceholder() {
      return this.form.provider === 'ALI_CCC' ? '坐席在呼叫中心内的用户 ID' : '座席邮箱，如 agent@company.com'
    }
  },
  created() {
    this.loadAccounts()
    this.loadData()
  },
  methods: {
    tenantLabel,
    providerLabel(v) {
      const map = { TENCENT_TCCC: '腾讯云 TCCC', ALI_CCC: '阿里云 CCC', GENERIC_HTTP: '通用 HTTP', MOCK: 'MOCK' }
      return map[v] || v
    },
    accountName(id) {
      const a = this.accounts.find(x => x.id === id)
      return a ? a.accountName : id
    },
    async loadAccounts() {
      const res = await getPlatformAccountPageAPI({ pageNum: 1, pageSize: 100 })
      if (res.code === 200) {
        this.accounts = (res.data && res.data.records) || []
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformAppPageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.records) || []
          this.total = (res.data && res.data.total) || 0
        } else {
          this.$message.error(res.message || '查询失败')
        }
      } finally {
        this.loading = false
      }
    },
    search() {
      this.query.pageNum = 1
      this.loadData()
    },
    handleSizeChange(size) {
      this.query.pageSize = size
      this.query.pageNum = 1
      this.loadData()
    },
    handlePageChange(page) {
      this.query.pageNum = page
      this.loadData()
    },
    openCreate() {
      const first = this.accounts[0]
      this.form = {
        accountId: first ? first.id : null,
        provider: first ? first.provider : 'TENCENT_TCCC',
        appId: '',
        appName: '',
        tenantId: '',
        seatQuota: 0,
        seatUsed: 0,
        caller: '',
        staffId: '',
        staffMobile: '',
        forceUseMobile: 1,
        apiAction: 'CreateCallOutSession',
        apiVersion: '2020-02-10',
        extraJson: '',
        status: 1,
        remark: ''
      }
      this.seatInfo = { authorized: 0, remaining: -1, bound: false, appName: '' }
      this.dialogVisible = true
    },
    openEdit(row) {
      this.form = Object.assign({}, row)
      this.seatInfo = { authorized: row.seatUsed || 0, bound: true, appName: row.appName }
      this.dialogVisible = true
      this.loadSeatUsage()
    },
    onAccountChange(id) {
      const a = this.accounts.find(x => x.id === id)
      if (a) {
        this.form.provider = a.provider
      }
    },
    onTenantChange() {
      this.loadSeatUsage()
    },
    /**
     * 拉取该租户各应用的坐席占用，作为分配坐席数时的参考（组织维度由企业端自行分配）
     */
    async loadSeatUsage() {
      if (!this.form.tenantId) {
        this.seatInfo = { authorized: 0, apps: [] }
        return
      }
      try {
        const res = await getWhTenantAppQuotasAPI({ tenantId: this.form.tenantId })
        if (res.code === 200) {
          const apps = res.data || []
          this.seatInfo = { authorized: apps.reduce((sum, a) => sum + (a.used || 0), 0), apps }
        }
      } catch (e) {
        // 配额查询失败不阻断编辑，保持上一次展示
      }
    },
    submit() {
      this.$refs.formRef.validate(async valid => {
        if (!valid) return
        this.saving = true
        try {
          const payload = Object.assign({}, this.form, {
            tenantId: this.form.tenantId ? String(this.form.tenantId) : null,
            orgId: 0
          })
          const res = await savePlatformAppAPI(payload)
          if (res.code === 200) {
            this.$message.success('保存成功')
            this.dialogVisible = false
            this.loadData()
          } else {
            this.$message.error(res.message || '保存失败')
          }
        } finally {
          this.saving = false
        }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('删除应用「' + row.appName + '」？该租户将回落到系统配置线路。', '提示', { type: 'warning' })
      } catch (e) {
        return
      }
      const res = await deletePlatformAppAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已删除')
        this.loadData()
      } else {
        this.$message.error(res.message || '删除失败')
      }
    }
  }
}
</script>

<style scoped>
.app-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.sub { color: #667085; font-size: 12px; line-height: 18px; overflow-wrap: anywhere; }
.seat-full { color: #b42318; font-weight: 600; }
.seat-editor { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.seat-unit { color: #3d4351; }
.seat-note { color: #667085; font-size: 12px; line-height: 18px; }
.seat-live { margin-top: 8px; padding: 8px 12px; border: 1px solid #e4e7ec; border-radius: 6px; background: #f8f9fb; color: #3d4351; font-size: 12px; line-height: 20px; overflow-wrap: anywhere; }
.seat-live b { color: #1d2433; font-weight: 600; }
.seat-src { margin-left: 8px; color: #667085; }
.seat-src.warn { color: #875100; }
@media (max-width: 640px) {
  .seat-src { display: block; margin-left: 0; }
}
</style>
