<template>
  <div v-loading="loading" class="inv-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">账单</h2>
      <el-button type="primary" v-perm="'btn.platform.invoice.generate'" @click="openGenerate"><el-icon><Plus /></el-icon><span>生成账单</span></el-button>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="220px" @change="search" />
      <el-input v-model="query.period" placeholder="账期 yyyy-MM" clearable style="width: 150px" @keyup.enter="search" />
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column prop="period" label="账期" width="88" />
      <el-table-column label="租户" min-width="136">
        <template #default="{ row }">{{ tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="组织" width="104">
        <template #default="{ row }">{{ orgText(row.orgId, row.orgName) }}</template>
      </el-table-column>
      <el-table-column label="账单总额" width="104" align="right">
        <template #default="{ row }"><b class="amount">{{ money(row.totalAmount) }}</b></template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="totalCalls" label="通话次数" width="88" align="right" />
      <el-table-column prop="totalMinutes" label="分钟数" width="80" align="right" />
      <el-table-column prop="seatCount" label="坐席数" width="80" align="right" />
      <el-table-column label="分钟费" width="96" align="right">
        <template #default="{ row }">
          <el-tooltip :content="'坐席费 ' + money(row.seatAmount) + ' · 包月费 ' + money(row.monthlyAmount)" placement="top">
            <span class="fee">{{ money(row.minuteAmount) }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="176" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-perm="'btn.platform.invoice.snapshot'" @click="showSnapshot(row)">规则快照</el-button>
          <el-button v-if="row.status === 'UNPAID'" link type="success" v-perm="'btn.platform.invoice.pay'" @click="pay(row)">确认收款</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无账单</div></template>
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

    <el-dialog v-model="genVisible" title="生成账单" width="520px">
      <el-form :model="gen" label-width="96px">
        <el-form-item label="租户">
          <wh-tenant-select v-model="gen.tenantId" placeholder="默认当前登录租户" width="300px" />
        </el-form-item>
        <el-form-item label="组织">
          <wh-org-select v-model="gen.orgId" :tenant-id="gen.tenantId" width="300px" @change="onOrgChange" />
        </el-form-item>
        <el-form-item label="账期">
          <el-date-picker v-model="gen.period" type="month" value-format="YYYY-MM" placeholder="选择账期" style="width: 180px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="doGenerate">生成</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="snapshotVisible" title="出账规则快照" width="560px">
      <pre class="snapshot">{{ snapshotText }}</pre>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformInvoicePageAPI,
  generatePlatformInvoiceAPI,
  payPlatformInvoiceAPI,
  getPlatformOptionsAPI
} from '@/api/wh/platform'
import { tenantLabel, orgText } from '@/utils/wh-dict'

export default {
  name: 'PlatformInvoicePanel',
  data() {
    return {
      loading: false,
      running: false,
      list: [],
      total: 0,
      statuses: [],
      query: { tenantId: '', period: '', status: '', pageNum: 1, pageSize: 10 },
      genVisible: false,
      gen: { tenantId: '', orgId: '0', orgName: '', period: '' },
      snapshotVisible: false,
      snapshotText: ''
    }
  },
  created() {
    this.loadOptions()
    this.loadData()
  },
  methods: {
    tenantLabel,
    orgText,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    statusLabel(s) {
      const map = { UNPAID: '待收款', PAID: '已收款', VOID: '已作废' }
      return map[s] || s
    },
    statusType(s) {
      const map = { UNPAID: 'warning', PAID: 'success', VOID: 'info' }
      return map[s] || 'info'
    },
    async loadOptions() {
      const res = await getPlatformOptionsAPI()
      if (res.code === 200) {
        this.statuses = res.data.invoiceStatus || []
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformInvoicePageAPI(this.query)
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
    openGenerate() {
      this.gen = { tenantId: this.query.tenantId || '', orgId: '0', orgName: '', period: this.query.period || '' }
      this.genVisible = true
    },
    onOrgChange(val, org) {
      this.gen.orgName = org ? org.orgName : ''
    },
    async doGenerate() {
      this.running = true
      try {
        const res = await generatePlatformInvoiceAPI(this.gen)
        if (res.code === 200) {
          this.$message.success('账单已生成')
          this.genVisible = false
          this.loadData()
        } else {
          this.$message.error(res.message || '生成失败')
        }
      } finally {
        this.running = false
      }
    },
    async pay(row) {
      try {
        await this.$confirm(
          '确认「' + tenantLabel(row.tenantId) + ' · ' + row.period + '」账单已收款 ' + this.money(row.totalAmount) + ' 元？',
          '确认收款',
          { type: 'warning' }
        )
      } catch (e) {
        return
      }
      const res = await payPlatformInvoiceAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已标记为已收款')
        this.loadData()
      } else {
        this.$message.error(res.message || '操作失败')
      }
    },
    showSnapshot(row) {
      let text = row.ruleSnapshot || '无快照'
      try {
        text = JSON.stringify(JSON.parse(text), null, 2)
      } catch (e) {
        // 非 JSON 时原样展示
      }
      this.snapshotText = text
      this.snapshotVisible = true
    }
  }
}
</script>

<style scoped>
.inv-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.amount { color: #875100; }
.snapshot { max-height: 420px; margin: 0; padding: 12px; border: 1px solid #e4e7ec; border-radius: 6px; background: #f8f9fb; font-size: 12px; line-height: 20px; white-space: pre-wrap; overflow-wrap: anywhere; overflow: auto; }
</style>

