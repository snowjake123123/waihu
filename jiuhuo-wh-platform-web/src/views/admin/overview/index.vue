<template>
  <div v-loading="loading" class="ov-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">运营概览</h2>
      <span class="head-note">全平台账号、坐席与账单用量一览 · 统计范围 {{ rangeLabel }}</span>
      <div class="head-tools">
        <el-radio-group v-model="quickKey" size="default" @change="handleQuickChange">
          <el-radio-button label="MONTH">本月</el-radio-button>
          <el-radio-button label="D30">近 30 天</el-radio-button>
          <el-radio-button label="D90">近 90 天</el-radio-button>
          <el-radio-button label="CUSTOM">自定义</el-radio-button>
        </el-radio-group>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          :clearable="false"
          :editable="false"
          class="ov-range"
          style="width: 260px"
          @change="handleRangeChange"
        />
      </div>
    </div>

    <div class="stat-section">
      <div class="section-title">平台规模</div>
      <div class="stat-grid">
        <div v-for="s in scaleCards" :key="s.label" class="stat-card">
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value">{{ s.value }}<span v-if="s.unit" class="stat-unit">{{ s.unit }}</span></div>
          <div class="stat-foot">{{ s.foot }}</div>
        </div>
      </div>
    </div>

    <div class="stat-section">
      <div class="section-title">{{ usageSectionTitle }}</div>
      <div class="stat-grid">
        <div v-for="s in usageCards" :key="s.label" class="stat-card">
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value">{{ s.value }}<span v-if="s.unit" class="stat-unit">{{ s.unit }}</span></div>
          <div class="stat-foot">{{ s.foot }}</div>
        </div>
      </div>
    </div>

    <div class="stat-section">
      <div class="section-title">账单与回款</div>
      <div class="stat-grid">
        <div v-for="s in billingCards" :key="s.label" class="stat-card" :class="{ 'c-warn': s.warn }">
          <div class="stat-label">{{ s.label }}</div>
          <div class="stat-value">{{ s.value }}<span v-if="s.unit" class="stat-unit">{{ s.unit }}</span></div>
          <div class="stat-foot">{{ s.foot }}</div>
        </div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <span>{{ trendTitle }}</span>
        <span class="panel-sub">收款率 = 已收金额 / 账单金额，VOID 账单不计入</span>
      </div>
      <div class="table-wrap"><el-table :data="overview.trend || []" size="small" border empty-text="暂无用量与账单数据">
        <el-table-column prop="period" label="账期" width="76" />
        <el-table-column label="通话次数" width="68" align="right">
          <template #default="{ row }">{{ row.calls || 0 }}</template>
        </el-table-column>
        <el-table-column label="计费分钟" width="72" align="right">
          <template #default="{ row }">{{ row.minutes || 0 }}</template>
        </el-table-column>
        <el-table-column label="用量金额" width="84" align="right">
          <template #default="{ row }">¥{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="账单金额" width="84" align="right">
          <template #default="{ row }">¥{{ money(row.invoiceAmount) }}</template>
        </el-table-column>
        <el-table-column label="已收" width="76" align="right">
          <template #default="{ row }">¥{{ money(row.paidAmount) }}</template>
        </el-table-column>
        <el-table-column label="待收" width="76" align="right">
          <template #default="{ row }">
            <span :class="{ 'money-warn': Number(row.unpaidAmount || 0) > 0 }">¥{{ money(row.unpaidAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="收款率" min-width="110">
          <template #default="{ row }">
            <div class="rate-cell">
              <div class="rate-bar"><i :style="{ width: Math.min(Number(row.collectRate || 0), 100) + '%' }"></i></div>
              <span class="rate-text">{{ Number(row.collectRate || 0).toFixed(1) }}%</span>
            </div>
          </template>
        </el-table-column>
      </el-table></div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <span>本月用量 TOP 租户</span>
        <span class="panel-sub">按本月用量金额降序，最多 6 家</span>
      </div>
      <div class="table-wrap"><el-table :data="overview.tenantTop || []" size="small" border empty-text="本月暂无租户用量流水">
        <el-table-column label="租户" min-width="160">
          <template #default="{ row }">
            <span class="tenant-name">{{ tenantLabel(row.tenantId) || row.tenantId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="通话次数" width="90" align="right">
          <template #default="{ row }">{{ row.calls || 0 }}</template>
        </el-table-column>
        <el-table-column label="计费分钟" width="90" align="right">
          <template #default="{ row }">{{ row.minutes || 0 }}</template>
        </el-table-column>
        <el-table-column label="用量金额" width="100" align="right">
          <template #default="{ row }">¥{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column label="金额占比" min-width="140">
          <template #default="{ row }">
            <div class="rate-cell">
              <div class="rate-bar"><i :style="{ width: sharePercent(row.amount) + '%' }"></i></div>
              <span class="rate-text">{{ percent(row.amount) }}</span>
            </div>
          </template>
        </el-table-column>
      </el-table></div>
    </div>

    <div class="panel">
      <div class="panel-head">支持的计费模式</div>
      <div class="mode-grid">
        <div v-for="m in billingModes" :key="m.value" class="mode-card">
          <div class="mode-name">{{ m.label }}</div>
          <div class="mode-code">{{ m.value }}</div>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import { getPlatformOverviewAPI, getPlatformOptionsAPI } from '@/api/wh/platform'
import { tenantLabel } from '@/utils/wh-dict'

export default {
  name: 'PlatformOverviewPanel',
  data() {
    return {
      loading: false,
      overview: {},
      billingModes: [],
      quickKey: 'MONTH',
      dateRange: []
    }
  },
  computed: {
    // 是否处于区间口径：以快捷按钮为准，按钮与日期框永远保持同一状态
    isRanged() {
      return this.quickKey !== 'MONTH'
    },
    hasRange() {
      return Array.isArray(this.dateRange) && this.dateRange.length === 2
    },
    rangeLabel() {
      if (this.isRanged && this.hasRange) {
        return this.dateRange[0] + ' ~ ' + this.dateRange[1]
      }
      return this.overview.period || '本月'
    },
    usageSectionTitle() {
      return this.isRanged ? '区间用量与计费' : '本月用量与计费'
    },
    trendTitle() {
      return this.isRanged ? '区间账单与用量' : '近 6 个月账单与用量'
    },
    billing() {
      return this.overview.billing || {}
    },
    scaleCards() {
      const o = this.overview || {}
      return [
        { label: '云账号', value: o.accountCount || 0, unit: '个', foot: '覆盖 ' + (o.providerCount || 0) + ' 类线路商' },
        { label: '外呼应用', value: o.appCount || 0, unit: '个', foot: '按租户 / 组织分配' },
        { label: '坐席配额 / 已用', value: (o.seatQuota || 0) + ' / ' + (o.seatUsed || 0), unit: '席', foot: '账号总上限 ' + (o.seatLimit || 0) + ' 席' },
        { label: '生效计费规则', value: o.ruleCount || 0, unit: '条', foot: '按优先级匹配命中' }
      ]
    },
    usageCards() {
      const o = this.overview || {}
      const prefix = this.isRanged ? '区间' : '本月'
      return [
        { label: prefix + '通话', value: o.monthCalls || 0, unit: '次', foot: '账期 ' + (o.period || '-') },
        { label: prefix + '计费分钟', value: o.monthMinutes || 0, unit: '分钟', foot: '按计费规则折算' },
        { label: prefix + '用量金额', value: this.money(o.monthAmount), unit: '元', foot: '按当前规则落流水' },
        { label: prefix + '用量租户', value: o.monthTenantCount || 0, unit: '家', foot: '范围内有用量流水的租户' }
      ]
    },
    billingCards() {
      const b = this.billing
      const prefix = this.isRanged ? '区间' : '本月'
      return [
        { label: prefix + '账单', value: '¥' + this.money(b.invoiceAmount), foot: (b.invoiceCount || 0) + ' 张 · 按租户/组织出账' },
        { label: prefix + '已收', value: '¥' + this.money(b.paidAmount), foot: prefix + '收款率 ' + this.rateText(b.collectRate) },
        { label: prefix + '待收', value: '¥' + this.money(b.unpaidAmount), foot: '范围内未支付账单', warn: Number(b.unpaidAmount || 0) > 0 },
        { label: '全平台欠费', value: '¥' + this.money(b.arrearAmount), foot: (b.arrearTenantCount || 0) + ' 家租户存在未付账单', warn: Number(b.arrearAmount || 0) > 0 }
      ]
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    tenantLabel,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    rateText(v) {
      return Number(v || 0).toFixed(1) + '%'
    },
    percent(v) {
      const total = Number(this.billing.monthAmount || this.overview.monthAmount || 0)
      if (!total) {
        return '0%'
      }
      return (Number(v || 0) * 100 / total).toFixed(1) + '%'
    },
    sharePercent(v) {
      const total = Number(this.billing.monthAmount || this.overview.monthAmount || 0)
      if (!total) {
        return 0
      }
      return Math.min(Number(v || 0) * 100 / total, 100)
    },
    async loadData() {
      this.loading = true
      try {
        const params = this.isRanged && this.hasRange
          ? { startDate: this.dateRange[0], endDate: this.dateRange[1] }
          : {}
        const [ov, opt] = await Promise.all([
          getPlatformOverviewAPI(params),
          getPlatformOptionsAPI()
        ])
        if (ov.code === 200) this.overview = ov.data || {}
        if (opt.code === 200) {
          this.billingModes = opt.data.billingModes || []
        }
      } finally {
        this.loading = false
      }
    },
    /**
     * 快捷预设：本月不传范围（沿用后端当月口径），其余按自然日回溯
     */
    handleQuickChange(key) {
      if (key === 'MONTH') {
        // 清空日期框，避免「本月」高亮但日期框还留着上一次范围
        this.dateRange = []
        this.loadData()
        return
      }
      if (key === 'CUSTOM') {
        // 点自定义但还没有范围时，先给一个近 30 天的默认值，避免出现空范围
        if (!this.hasRange) {
          this.dateRange = this.shiftDays(30)
        }
        this.loadData()
        return
      }
      this.dateRange = this.shiftDays(key === 'D30' ? 30 : 90)
      this.loadData()
    },
    handleRangeChange(val) {
      if (!val || val.length !== 2) {
        this.quickKey = 'MONTH'
        this.dateRange = []
      } else {
        // 手选的范围恰好等于某个快捷预设时，按钮回跳到对应预设，保持语义一致
        const d30 = this.shiftDays(30)
        const d90 = this.shiftDays(90)
        if (val[0] === d30[0] && val[1] === d30[1]) {
          this.quickKey = 'D30'
        } else if (val[0] === d90[0] && val[1] === d90[1]) {
          this.quickKey = 'D90'
        } else {
          this.quickKey = 'CUSTOM'
        }
      }
      this.loadData()
    },
    shiftDays(days) {
      const end = new Date()
      const start = new Date(end.getTime() - (days - 1) * 24 * 3600 * 1000)
      const fmt = d => {
        const p = n => String(n).padStart(2, '0')
        return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
      }
      return [fmt(start), fmt(end)]
    }
  }
}
</script>

<style scoped>
.ov-wrap { display: flex; flex-direction: column; gap: 12px; }
.head-note { color: #667085; font-size: 12px; line-height: 18px; }
.head-tools { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-left: auto; }
.stat-section { display: flex; flex-direction: column; gap: 8px; }
.section-title { padding-left: 2px; color: #667085; font-size: 12px; font-weight: 600; }
.stat-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.stat-card { min-width: 0; padding: 12px 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.stat-card.c-warn { border-color: #efc5c0; background: #fff8f7; }
.stat-label { color: #667085; font-size: 12px; }
.stat-value { margin-top: 4px; color: #1d2433; font-size: 20px; font-weight: 600; line-height: 28px; overflow-wrap: anywhere; }
.stat-unit { margin-left: 4px; color: #667085; font-size: 12px; font-weight: 400; }
.stat-foot { margin-top: 4px; color: #667085; font-size: 12px; line-height: 18px; }
.panel { border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.panel-head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 8px 12px; padding: 12px 16px; border-bottom: 1px solid #edf0f3; color: #1d2433; font-size: 14px; font-weight: 600; }
.panel-sub { color: #667085; font-size: 12px; font-weight: 400; }
.table-wrap { padding: 0 12px 12px; }
.rate-cell { display: flex; align-items: center; gap: 8px; }
.rate-bar { flex: 1; height: 4px; border-radius: 2px; background: #edf0f3; overflow: hidden; }
.rate-bar i { display: block; height: 100%; border-radius: 2px; background: var(--wh-brand); }
.rate-text { width: 44px; flex: 0 0 44px; color: #667085; font-size: 12px; text-align: right; }
.money-warn { color: #b42318; font-weight: 600; }
.tenant-name { color: #1d2433; font-size: 12px; overflow-wrap: anywhere; }
.mode-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; padding: 16px; }
.mode-card { min-width: 0; padding: 12px; border: 1px dashed #c8cdd6; border-radius: 6px; background: #f8f9fb; }
.mode-name { color: #1d2433; font-size: 14px; font-weight: 600; }
.mode-code { margin-top: 4px; color: #667085; font-size: 12px; overflow-wrap: anywhere; }
@media (max-width: 1100px) {
  .stat-grid,
  .mode-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 640px) {
  .stat-grid,
  .mode-grid { grid-template-columns: minmax(0, 1fr); }
}
</style>
