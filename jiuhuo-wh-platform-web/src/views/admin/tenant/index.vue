<template>
  <div class="platform-page">
    <div class="page-head">
      <div>
        <h2>租户管理</h2>
        <p>全平台租户一览：外呼开通情况、坐席分配、账单状态。开通与配额调整在「应用与坐席分配」中操作</p>
      </div>
      <div class="head-actions">
        <el-input v-model="keyword" placeholder="租户名称" clearable style="width: 200px" />
        <el-button type="primary" v-perm="'btn.platform.tenant.refresh'" @click="loadData">刷新</el-button>
      </div>
    </div>

    <el-table v-loading="loading" :data="pagedRows" border>
      <el-table-column prop="tenantName" label="租户" min-width="200">
        <template #default="{ row }">
          <div class="tenant-cell">
            <strong>{{ row.tenantName }}</strong>
            <span class="tenant-id">ID {{ row.tenantId }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="开通状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag size="small" :type="row.appCount > 0 ? 'success' : 'info'">{{ row.appCount > 0 ? '已开通' : '未开通' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="appCount" label="应用数" width="85" align="center" />
      <el-table-column label="坐席配额" width="120" align="center">
        <template #default="{ row }">
          <span v-if="row.seatQuota > 0">{{ row.seatUsed }} / {{ row.seatQuota }}</span>
          <span v-else>{{ row.seatUsed }} / 不限</span>
        </template>
      </el-table-column>
      <el-table-column label="待付账单" width="115" align="right">
        <template #default="{ row }">
          <span :class="{ warn: row.unpaidAmount > 0 }">¥{{ Number(row.unpaidAmount || 0).toFixed(2) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="216" align="center">
        <template #default="{ row }">
          <el-button type="text" size="small" v-perm="'btn.platform.tenant.assignApp'" @click="goApp(row)">分配应用/坐席</el-button>
          <el-button type="text" size="small" v-perm="'btn.platform.tenant.auth'" @click="goAuth(row)">跨租户授权</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager" v-if="filteredRows.length > 0">
      <el-pagination
        background
        :current-page="page"
        :page-size="pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="filteredRows.length"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<script>
import { getPlatformAppPageAPI, getPlatformInvoicePageAPI } from '@/api/wh/platform'
import { getTenantOptionsAPI } from '@/api/wh/meta'

export default {
  name: 'WhPlatformTenant',
  data() {
    return {
      loading: false,
      keyword: '',
      rows: [],
      page: 1,
      pageSize: 10
    }
  },
  computed: {
    filteredRows() {
      if (!this.keyword) return this.rows
      return this.rows.filter(r => (r.tenantName || '').indexOf(this.keyword) >= 0)
    },
    pagedRows() {
      const start = (this.page - 1) * this.pageSize
      return this.filteredRows.slice(start, start + this.pageSize)
    }
  },
  watch: {
    keyword() {
      this.page = 1
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    handleSizeChange(size) {
      this.pageSize = size
      this.page = 1
    },
    handlePageChange(page) {
      this.page = page
    },
    async loadData() {
      this.loading = true
      try {
        const [tenantRes, appRes, invoiceRes] = await Promise.all([
          getTenantOptionsAPI(''),
          getPlatformAppPageAPI({ pageNum: 1, pageSize: 500 }),
          getPlatformInvoicePageAPI({ pageNum: 1, pageSize: 500 })
        ])
        const tenants = (tenantRes.code === 200 && tenantRes.data) || []
        const apps = (appRes.code === 200 && appRes.data && appRes.data.records) || []
        const invoices = (invoiceRes.code === 200 && invoiceRes.data && invoiceRes.data.records) || []

        const appMap = {}
        apps.forEach(a => {
          const key = String(a.tenantId)
          if (!appMap[key]) {
            appMap[key] = { appCount: 0, seatQuota: 0, seatUsed: 0 }
          }
          appMap[key].appCount += 1
          appMap[key].seatQuota += a.seatQuota || 0
          appMap[key].seatUsed += a.seatUsed || 0
        })
        const unpaidMap = {}
        invoices.forEach(i => {
          if (i.status === 'UNPAID') {
            unpaidMap[String(i.tenantId)] = (unpaidMap[String(i.tenantId)] || 0) + Number(i.totalAmount || 0)
          }
        })

        this.rows = tenants.map(t => {
          const key = String(t.tenantId)
          const app = appMap[key] || { appCount: 0, seatQuota: 0, seatUsed: 0 }
          return {
            tenantId: key,
            tenantName: t.tenantName || key,
            appCount: app.appCount,
            seatQuota: app.seatQuota,
            seatUsed: app.seatUsed,
            unpaidAmount: unpaidMap[key] || 0
          }
        })
      } finally {
        this.loading = false
      }
    },
    goApp(row) {
      this.$router.push('/platform/app')
      this.$message.info('在「应用与坐席分配」中筛选租户「' + row.tenantName + '」进行分配')
    },
    goAuth(row) {
      this.$router.push('/platform/auth')
      this.$message.info('在「跨租户授权」中按租户「' + row.tenantName + '」授权坐席')
    }
  }
}
</script>

<style scoped>
.platform-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.page-head { gap: 16px; }
.head-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.platform-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.warn { color: #b42318; font-weight: 600; }
.tenant-cell { display: flex; flex-direction: column; line-height: 18px; }
.tenant-cell strong { overflow-wrap: anywhere; }
.tenant-id { color: #667085; font-size: 12px; overflow-wrap: anywhere; }
</style>

