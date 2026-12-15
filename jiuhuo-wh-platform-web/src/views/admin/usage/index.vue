<template>
  <div v-loading="loading" class="usage-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">用量流水</h2>
      <el-button plain type="primary" v-perm="'btn.platform.usage.backfill'" @click="openBackfill"><el-icon><Refresh /></el-icon><span>历史通话补落用量</span></el-button>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="220px" @change="search" />
      <wh-org-select v-model="query.orgId" :tenant-id="query.tenantId" placeholder="全部组织" width="200px" @change="search" />
      <el-input v-model="query.period" placeholder="账期 yyyy-MM" clearable style="width: 150px" @keyup.enter="search" />
      <el-input v-model="query.callNo" placeholder="通话单号" clearable style="width: 180px" @keyup.enter="search" />
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column label="租户" min-width="130">
        <template #default="{ row }">{{ tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="组织" width="104">
        <template #default="{ row }">{{ orgText(row.orgId) }}</template>
      </el-table-column>
      <el-table-column prop="period" label="账期" width="88" />
      <el-table-column prop="callerUserName" label="坐席" width="88" />
      <el-table-column prop="durationSec" label="时长(秒)" width="80" align="right" />
      <el-table-column prop="billableMinutes" label="计费分钟" width="88" align="right" />
      <el-table-column label="金额" width="96" align="right">
        <template #default="{ row }">
          <el-tooltip :content="'单价 ' + money(row.unitPrice) + ' 元/分钟 × ' + (row.billableMinutes || 0) + ' 分钟'" placement="top">
            <b>{{ money(row.amount) }}</b>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column prop="callNo" label="通话单号" min-width="150" />
      <el-table-column label="计费模式" width="96">
        <template #default="{ row }">
          <el-tag effect="plain" size="small">{{ modeText(row.billingMode) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="用量日期" width="120">
        <template #default="{ row }">{{ fmtTime(row.usageDate) }}</template>
      </el-table-column>
      <template #empty><div class="empty">暂无用量流水</div></template>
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

    <el-dialog v-model="backfillVisible" title="历史通话补落用量" width="520px">
      <el-form :model="backfill" label-width="96px">
        <el-form-item label="租户">
          <wh-tenant-select v-model="backfill.tenantId" placeholder="默认当前登录租户" width="280px" />
        </el-form-item>
        <el-form-item label="组织">
          <wh-org-select v-model="backfill.orgId" :tenant-id="backfill.tenantId" width="280px" />
        </el-form-item>
        <el-form-item label="扫描条数">
          <el-input-number v-model="backfill.limit" :min="1" :max="2000" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="backfillVisible = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="doBackfill">开始补账</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { getPlatformUsagePageAPI, backfillPlatformUsageAPI } from '@/api/wh/platform'
import { tenantLabel, orgText } from '@/utils/wh-dict'

export default {
  name: 'PlatformUsagePanel',
  data() {
    return {
      loading: false,
      running: false,
      list: [],
      total: 0,
      query: { tenantId: '', orgId: '', period: '', callNo: '', pageNum: 1, pageSize: 10 },
      backfillVisible: false,
      backfill: { tenantId: '', orgId: '0', limit: 200 }
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    tenantLabel,
    orgText,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    // 计费模式枚举中文化：库里存 MINUTE/SEAT/MONTHLY/MINUTE_SEAT
    modeText(v) {
      const map = { MINUTE: '按分钟', SEAT: '按坐席', MONTHLY: '包月', MINUTE_SEAT: '分钟+坐席' }
      return map[v] || v || '-'
    },
    fmtTime(v) {
      if (!v) {
        return '-'
      }
      const d = new Date(v)
      if (isNaN(d.getTime())) {
        return String(v).substring(0, 10)
      }
      const p = n => (n < 10 ? '0' + n : '' + n)
      return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes())
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformUsagePageAPI(this.query)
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
    openBackfill() {
      this.backfill = { tenantId: this.query.tenantId || '', orgId: this.query.orgId || '0', limit: 200 }
      this.backfillVisible = true
    },
    async doBackfill() {
      this.running = true
      try {
        const res = await backfillPlatformUsageAPI(this.backfill)
        if (res.code === 200) {
          this.$message.success('扫描 ' + ((res.data && res.data.scanned) || 0) + ' 条，新增用量 ' + ((res.data && res.data.backfilled) || 0) + ' 条')
          this.backfillVisible = false
          this.loadData()
        } else {
          this.$message.error(res.message || '补账失败')
        }
      } finally {
        this.running = false
      }
    }
  }
}
</script>

<style scoped>
.usage-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
</style>

