<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>账单</h2>
        <p>按账期查看本企业应付金额，账单由平台出账后生效</p>
      </div>
    </div>

    <div class="toolbar">
      <el-date-picker
        v-model="query.period"
        type="month"
        placeholder="选择账期月份"
        value-format="YYYY-MM"
        style="width: 180px"
      />
      <el-select v-model="query.status" placeholder="账单状态" clearable style="width: 130px">
        <el-option label="待支付" value="UNPAID" />
        <el-option label="已支付" value="PAID" />
        <el-option label="已作废" value="VOID" />
      </el-select>
      <el-button type="primary" v-perm="'btn.tenant.invoice.search'" @click="handleSearch">查询</el-button>
      <el-button v-perm="'btn.tenant.invoice.reset'" @click="handleReset">重置</el-button>
    </div>

    <div class="bill-tip">同一账期按组织分别出账，可能出现多张账单；金额为 0 的待支付账单无需付款。</div>

    <el-table v-loading="loading" :data="rows" border>
      <el-table-column prop="period" label="账期" width="96" />
      <el-table-column prop="orgName" label="组织" min-width="130">
        <template #default="{ row }">{{ row.orgName || '本企业' }}</template>
      </el-table-column>
      <el-table-column prop="totalCalls" label="通话数" width="90" align="center" />
      <el-table-column prop="totalMinutes" label="分钟数" width="90" align="center" />
      <el-table-column prop="seatCount" label="坐席数" width="90" align="center" />
      <el-table-column label="账单金额" width="110" align="right">
        <template #default="{ row }">¥{{ Number(row.totalAmount || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="118">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          <div v-if="isZeroUnpaid(row)" class="zero-tip">0 元无需支付</div>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="出账时间" min-width="150">
        <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
      </el-table-column>
      <el-table-column prop="paidTime" label="支付时间" min-width="150">
        <template #default="{ row }">{{ formatDate(row.paidTime) }}</template>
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
import { getWhTenantInvoicePageAPI } from '@/api/wh'

export default {
  name: 'WhTenantInvoice',
  data() {
    return {
      loading: false,
      rows: [],
      total: 0,
      query: { period: '', status: '', pageNum: 1, pageSize: 10 }
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    async loadData() {
      this.loading = true
      try {
        const res = await getWhTenantInvoicePageAPI(this.query)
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
      this.query = { period: '', status: '', pageNum: 1, pageSize: 10 }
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
    statusText(s) {
      const map = { UNPAID: '待支付', PAID: '已支付', VOID: '已作废' }
      return map[s] || s || '—'
    },
    statusType(s) {
      const map = { UNPAID: 'warning', PAID: 'success', VOID: 'info' }
      return map[s] || 'info'
    },
    isZeroUnpaid(row) {
      return row && row.status === 'UNPAID' && Number(row.totalAmount || 0) === 0
    },
    formatDate(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    }
  }
}
</script>

<style scoped>
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.tenant-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.bill-tip { margin-bottom: 12px; padding: 8px 12px; border: 1px dashed #d0d5dd; border-radius: 6px; color: #667085; font-size: 12px; line-height: 18px; }
.zero-tip { margin-top: 2px; color: #667085; font-size: 11px; line-height: 14px; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
</style>


