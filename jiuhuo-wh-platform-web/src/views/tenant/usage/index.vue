<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>用量流水</h2>
        <p>本企业每通外呼的计费明细，用于对账与核对账单</p>
      </div>
    </div>

    <div class="toolbar">
      <el-select
        v-model="query.orgId"
        placeholder="全部组织"
        clearable
        filterable
        style="width: 210px"
      >
        <el-option
          v-for="o in orgOptions"
          :key="o.orgId"
          :label="o.orgName"
          :value="String(o.orgId)"
        />
      </el-select>
      <el-button type="primary" v-perm="'btn.tenant.usage.search'" @click="handleSearch">查询</el-button>
      <el-button v-perm="'btn.tenant.usage.reset'" @click="handleReset">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border>
      <el-table-column prop="period" label="账期" width="96" />
      <el-table-column prop="callNo" label="通话单号" min-width="170" />
      <el-table-column prop="callerUserName" label="坐席" min-width="100" />
      <el-table-column prop="durationSec" label="通话时长(秒)" width="110" align="center" />
      <el-table-column prop="billableMinutes" label="计费分钟" width="96" align="center" />
      <el-table-column prop="billingMode" label="计费模式" width="110">
        <template #default="{ row }">{{ modeText(row.billingMode) }}</template>
      </el-table-column>
      <el-table-column prop="amount" label="金额" width="100" align="right">
        <template #default="{ row }">¥{{ Number(row.amount || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="usageDate" label="发生日期" min-width="130">
        <template #default="{ row }">{{ formatDate(row.usageDate) }}</template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-if="Number(total) > 0"
        background
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<script>
import { getWhTenantUsagePageAPI } from '@/api/wh'
import request from '@/utils/request'
import { loadDict, filterOrgs } from '@/utils/wh-dict'

export default {
  name: 'WhTenantUsage',
  data() {
    return {
      loading: false,
      rows: [],
      total: 0,
      tenantId: '',
      orgOptions: [],
      query: { orgId: '', pageNum: 1, pageSize: 10 }
    }
  },
  created() {
    this.loadOrgOptions()
    this.loadData()
  },
  methods: {
    /**
     * 组织下拉：只列本企业下的组织，选名称即可，不用再手填组织 ID
     */
    async loadOrgOptions() {
      try {
        const res = await request.get('/wh/auth/userinfo')
        this.tenantId = (res.data && res.data.tenantId) || ''
      } catch (e) {
        this.tenantId = ''
      }
      await loadDict()
      this.orgOptions = filterOrgs(this.tenantId, '')
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getWhTenantUsagePageAPI(this.query)
        if (res.code === 200) {
          this.rows = res.data.records || []
          this.total = res.data.total || 0
        }
      } finally {
        this.loading = false
      }
    },
    handleSearch() {
      this.query.pageNum = 1
      this.loadData()
    },
    handleReset() {
      this.query = { orgId: '', pageNum: 1, pageSize: 10 }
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
    modeText(m) {
      const map = { MINUTE: '按分钟', MONTHLY: '包月', SEAT: '按坐席', MINUTE_SEAT: '分钟+坐席' }
      return map[m] || m || '—'
    },
    formatDate(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    }
  }
}
</script>

<style scoped>
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.tenant-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
</style>


