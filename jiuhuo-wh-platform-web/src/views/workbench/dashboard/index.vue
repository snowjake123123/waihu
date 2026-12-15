<template>
  <div class="wh-page">
    <!-- 页面标题 + 周期选择 -->
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">管理看板</div>
        <div class="wh-page-desc">按自然日 / 自然周 / 自然月查看外呼经营数据，可回溯历史周期</div>
      </div>
      <div class="period-toolbar">
        <el-radio-group v-model="period" size="small" @change="handlePeriodChange">
          <el-radio-button label="DAY">日报</el-radio-button>
          <el-radio-button label="WEEK">周报</el-radio-button>
          <el-radio-button label="MONTH">月报</el-radio-button>
        </el-radio-group>
        <el-date-picker
          v-model="periodDate"
          :type="period === 'WEEK' ? 'week' : period === 'MONTH' ? 'month' : 'date'"
          :format="period === 'MONTH' ? 'YYYY-MM' : 'YYYY-MM-DD'"
          :placeholder="period === 'WEEK' ? '选择周' : period === 'MONTH' ? '选择月份' : '选择日期'"
          :clearable="false"
          size="small"
          class="period-picker"
          @change="loadReport"
        />
        <el-button-group class="period-nav">
          <el-button size="small" title="上一期" @click="shiftPeriod(-1)"><el-icon><ArrowLeft /></el-icon></el-button>
          <el-button size="small" title="下一期" @click="shiftPeriod(1)"><el-icon><ArrowRight /></el-icon></el-button>
        </el-button-group>
        <el-button size="small" :disabled="isCurrentPeriod" @click="resetPeriod">回到本期</el-button>
      </div>
    </div>

    <!-- 指标卡 -->
    <el-row :gutter="14">
      <el-col :xs="12" :sm="8" :md="4" v-for="card in cards" :key="card.key">
        <div class="metric-card">
          <div class="metric-icon" :style="{ background: card.bg, color: card.color }">
            <el-icon><component :is="card.icon" /></el-icon>
          </div>
          <div class="metric-body">
            <div class="metric-value">{{ statData[card.key] || 0 }}</div>
            <div class="metric-label">{{ card.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="14">
      <el-col :xs="24" :lg="14">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span>外呼趋势</span>
              <span class="card-sub">{{ report.startDate || '' }} ~ {{ report.endDate || '' }}</span>
            </div>
          </template>
          <div ref="trendChart" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :xs="24" :lg="10">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span>客户问题分类</span>
              <span class="card-sub">共 {{ problemTotal }} 条</span>
            </div>
          </template>
          <div ref="pieChart" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>

    <!-- 周/月经营报告 -->
    <el-card shadow="never" class="report-card">
      <template #header>
        <div class="card-head report-head">
          <span>{{ report.reportTitle || '外呼经营报告' }}</span>
          <span class="report-range">区间 {{ report.startDate || '-' }} ~ {{ report.endDate || '-' }}</span>
        </div>
      </template>

      <div v-if="report.total" class="report-total">
        <!-- 核心指标：放大突出，管理层一眼看到经营结果 -->
        <div class="kpi-row">
          <div v-for="k in primaryKpis" :key="k.key" class="kpi-item">
            <div class="kpi-value" :class="k.cls">{{ k.value }}</div>
            <div class="kpi-label">{{ k.label }}</div>
            <div v-if="k.sub" class="kpi-sub">{{ k.sub }}</div>
          </div>
        </div>
        <!-- 次要指标：按语义分组，小字弱化，避免一行挤十几个数 -->
        <div class="kpi-groups">
          <div v-for="g in secondaryGroups" :key="g.title" class="kpi-group">
            <div class="group-title">{{ g.title }}</div>
            <div class="group-items">
              <div v-for="it in g.items" :key="it.key" class="group-item">
                <span class="item-label">{{ it.label }}</span>
                <span class="item-value">{{ it.value }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <el-tabs v-model="reportTab" class="report-tabs">
        <el-tab-pane name="TYPE">
          <template #label><span class="tab-label">按档案类型</span></template>
          <el-table v-loading="reportLoading" :data="report.dimensions || []" border size="small" style="width: 100%">
            <el-table-column prop="dimensionName" label="档案类型" min-width="180" fixed />
            <el-table-column prop="callCount" label="外呼数" width="80" align="center" />
            <el-table-column prop="connectedCount" label="接通" width="76" align="center" />
            <el-table-column prop="unconnectedCount" label="未接通" width="82" align="center" />
            <el-table-column prop="connectRate" label="接通率" width="86" align="center">
              <template #default="s"><span :class="['rate', rateClass(s.row.connectRate)]">{{ s.row.connectRate }}%</span></template>
            </el-table-column>
            <el-table-column prop="durationTotal" label="总时长" width="92" align="center">
              <template #default="s">{{ formatDuration(s.row.durationTotal) }}</template>
            </el-table-column>
            <el-table-column prop="avgDuration" label="平均时长" width="92" align="center">
              <template #default="s">{{ formatDuration(s.row.avgDuration) }}</template>
            </el-table-column>
            <el-table-column prop="feeTotal" label="话费" width="90" align="right">
              <template #default="s">¥{{ Number(s.row.feeTotal || 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column prop="summaryCount" label="已生成小结" width="100" align="center" />
            <el-table-column prop="pendingFollowup" label="待写跟进" width="90" align="center" />
            <el-table-column prop="problemCount" label="客户问题" width="88" align="center" />
            <el-table-column prop="customerCount" label="涉及客户" width="88" align="center" />
          </el-table>
        </el-tab-pane>

        <el-tab-pane name="AGENT">
          <template #label><span class="tab-label">按坐席人员</span></template>
          <el-table v-loading="reportLoading" :data="report.agents || []" border size="small" style="width: 100%">
            <el-table-column prop="agentName" label="坐席" min-width="140" fixed />
            <el-table-column prop="callCount" label="外呼数" width="80" align="center" />
            <el-table-column prop="connectedCount" label="接通" width="76" align="center" />
            <el-table-column prop="unconnectedCount" label="未接通" width="82" align="center" />
            <el-table-column prop="connectRate" label="接通率" width="86" align="center">
              <template #default="s"><span :class="['rate', rateClass(s.row.connectRate)]">{{ s.row.connectRate }}%</span></template>
            </el-table-column>
            <el-table-column prop="durationTotal" label="总时长" width="92" align="center">
              <template #default="s">{{ formatDuration(s.row.durationTotal) }}</template>
            </el-table-column>
            <el-table-column prop="avgDuration" label="平均时长" width="92" align="center">
              <template #default="s">{{ formatDuration(s.row.avgDuration) }}</template>
            </el-table-column>
            <el-table-column prop="feeTotal" label="话费" width="90" align="right">
              <template #default="s">¥{{ Number(s.row.feeTotal || 0).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column prop="summaryCount" label="已生成小结" width="100" align="center" />
            <el-table-column prop="pendingFollowup" label="待写跟进" width="90" align="center" />
            <el-table-column prop="problemCount" label="客户问题" width="88" align="center" />
            <el-table-column prop="customerCount" label="涉及客户" width="88" align="center" />
            <el-table-column prop="activeDays" label="活跃天数" width="88" align="center" />
            <el-table-column prop="lastCallTime" label="最近通话" width="132" align="center">
              <template #default="s">{{ formatDateTime(s.row.lastCallTime) }}</template>
            </el-table-column>
          </el-table>
          <div v-if="!(report.agents || []).length" class="empty-tip">本期暂无坐席通话数据</div>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script>
import * as echarts from 'echarts'
import {
  getWhDashboardSummaryAPI,
  getWhDashboardProblemCategoryAPI,
  getWhDashboardPeriodReportAPI
} from '@/api/wh'

export default {
  data() {
    const now = new Date()
    return {
      statData: {},
      cards: [
        { key: 'callCount', label: '总通话数', icon: 'Phone', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' },
        { key: 'taskCount', label: '外呼任务数', icon: 'Tickets', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' },
        { key: 'problemCount', label: '客户问题数（累计）', icon: 'Warning', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' },
        { key: 'replyCount', label: '回复任务数', icon: 'ChatDotRound', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' },
        { key: 'requirementCount', label: '研发需求数', icon: 'Document', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' },
        { key: 'authCount', label: '授权员工数', icon: 'User', bg: 'var(--wh-brand-soft)', color: 'var(--wh-brand-dark)' }
      ],
      trendChart: null,
      pieChart: null,
      trendData: [],
      pieData: [],
      period: 'WEEK',
      periodDate: now,
      reportTab: 'TYPE',
      reportLoading: false,
      report: {}
    }
  },
  computed: {
    problemTotal() {
      return (this.pieData || []).reduce((sum, i) => sum + (Number(i.count) || 0), 0)
    },
    /** 核心指标：放大展示，管理层先看这几个 */
    primaryKpis() {
      const t = this.report.total || {}
      return [
        { key: 'callCount', label: '外呼量', value: t.callCount || 0, sub: `接通 ${t.connectedCount || 0} · 未接通 ${t.unconnectedCount || 0}` },
        { key: 'connectRate', label: '接通率', value: `${t.connectRate || 0}%`, cls: this.rateClass(t.connectRate), sub: `平均时长 ${this.formatDuration(t.avgDuration)}` },
        { key: 'feeTotal', label: '话费', value: `¥${Number(t.feeTotal || 0).toFixed(2)}`, sub: `总时长 ${this.formatDuration(t.durationTotal)}` },
        { key: 'activeAgents', label: '活跃坐席', value: t.activeAgents || 0, sub: `涉及客户 ${t.customerCount || 0} · 活跃 ${t.activeDays || 0} 天` }
      ]
    },
    /** 次要指标：按语义分组，小字呈现 */
    secondaryGroups() {
      const t = this.report.total || {}
      return [
        {
          title: '通话质量',
          items: [
            { key: 'durationTotal', label: '总时长', value: this.formatDuration(t.durationTotal) },
            { key: 'avgDuration', label: '平均时长', value: this.formatDuration(t.avgDuration) },
            { key: 'unconnected', label: '未接通', value: t.unconnectedCount || 0 }
          ]
        },
        {
          title: '跟进产出',
          items: [
            { key: 'problemCount', label: '客户问题', value: t.problemCount || 0 },
            { key: 'summaryCount', label: '已生成小结', value: t.summaryCount || 0 },
            { key: 'pendingFollowup', label: '待写跟进', value: t.pendingFollowup || 0 }
          ]
        },
        {
          title: '覆盖规模',
          items: [
            { key: 'customerCount', label: '涉及客户', value: t.customerCount || 0 },
            { key: 'activeDays', label: '活跃天数', value: t.activeDays || 0 }
          ]
        }
      ]
    },
    isCurrentPeriod() {
      if (!this.periodDate) return true
      const picked = new Date(this.periodDate)
      const now = new Date()
      if (this.period === 'DAY') {
        return this.formatDateParam(picked) === this.formatDateParam(now)
      }
      if (this.period === 'MONTH') {
        return picked.getFullYear() === now.getFullYear() && picked.getMonth() === now.getMonth()
      }
      const startOfWeek = d => {
        const x = new Date(d)
        const day = (x.getDay() + 6) % 7
        x.setDate(x.getDate() - day)
        x.setHours(0, 0, 0, 0)
        return x
      }
      return startOfWeek(picked).getTime() === startOfWeek(now).getTime()
    }
  },
  mounted() {
    this.loadAll()
    this.loadReport()
    window.addEventListener('resize', this.handleResize)
    window.addEventListener('wh-theme-change', this.handleThemeChange)
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.handleResize)
    window.removeEventListener('wh-theme-change', this.handleThemeChange)
    if (this.trendChart) this.trendChart.dispose()
    if (this.pieChart) this.pieChart.dispose()
  },
  methods: {
    pad(n) {
      return String(n).padStart(2, '0')
    },
    formatDateParam(d) {
      return `${d.getFullYear()}-${this.pad(d.getMonth() + 1)}-${this.pad(d.getDate())}`
    },
    formatDateTime(t) {
      if (!t) return '-'
      const d = new Date(t)
      return `${d.getFullYear()}-${this.pad(d.getMonth() + 1)}-${this.pad(d.getDate())} ${this.pad(d.getHours())}:${this.pad(d.getMinutes())}`
    },
    formatDuration(sec) {
      if (!sec && sec !== 0) return '00:00'
      const total = Number(sec)
      const h = Math.floor(total / 3600)
      const m = Math.floor((total % 3600) / 60)
      const s = total % 60
      if (h > 0) {
        return `${h}:${this.pad(m)}:${this.pad(s)}`
      }
      return `${this.pad(m)}:${this.pad(s)}`
    },
    rateClass(rate) {
      const n = Number(rate)
      if (n >= 60) return 'is-good'
      if (n >= 30) return 'is-mid'
      return 'is-low'
    },
    handlePeriodChange() {
      this.periodDate = new Date()
      this.loadReport()
    },
    shiftPeriod(step) {
      if (!this.periodDate) this.periodDate = new Date()
      const d = new Date(this.periodDate)
      if (this.period === 'MONTH') {
        d.setDate(1)
        d.setMonth(d.getMonth() + step)
      } else if (this.period === 'DAY') {
        d.setDate(d.getDate() + step)
      } else {
        d.setDate(d.getDate() + step * 7)
      }
      this.periodDate = d
      this.loadReport()
    },
    resetPeriod() {
      this.periodDate = new Date()
      this.loadReport()
    },
    loadReport() {
      this.reportLoading = true
      const dateParam = this.periodDate ? this.formatDateParam(new Date(this.periodDate)) : undefined
      getWhDashboardPeriodReportAPI({ period: this.period, date: dateParam }).then(res => {
        if (res.code === 200) {
          this.report = res.data || {}
          this.trendData = this.report.dailyTrend || []
          this.renderTrend(this.trendData)
        }
      }).finally(() => { this.reportLoading = false })
      // 问题分类与报表同口径：跟随所选周期
      getWhDashboardProblemCategoryAPI({ period: this.period, date: dateParam }).then(res => {
        if (res.code === 200) {
          this.pieData = res.data || []
          this.renderPie(this.pieData)
        }
      })
    },
    async loadAll() {
      const res = await getWhDashboardSummaryAPI()
      if (res.code === 200) this.statData = res.data || {}
    },
    /** Canvas 里读不到 CSS 变量，统一在这里取主题令牌 */
    themeColor(name, fallback) {
      const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
      return v || fallback
    },
    /** 主题色转 rgba，用于面积渐变 */
    withAlpha(color, alpha) {
      if (!color) return `rgba(91, 84, 232, ${alpha})`
      if (color.startsWith('#')) {
        let hex = color.slice(1)
        if (hex.length === 3) {
          hex = hex.split('').map(c => c + c).join('')
        }
        const r = parseInt(hex.slice(0, 2), 16)
        const g = parseInt(hex.slice(2, 4), 16)
        const b = parseInt(hex.slice(4, 6), 16)
        return `rgba(${r}, ${g}, ${b}, ${alpha})`
      }
      if (color.startsWith('rgb(')) {
        return color.replace('rgb(', 'rgba(').replace(')', `, ${alpha})`)
      }
      return color
    },
    handleThemeChange() {
      if (this.trendData.length) this.renderTrend(this.trendData)
      if (this.pieData.length) this.renderPie(this.pieData)
    },
    renderTrend(data) {
      if (!this.$refs.trendChart) return
      if (this.trendChart) {
        this.trendChart.dispose()
        this.trendChart = null
      }
      const brand = this.themeColor('--wh-brand', '#5b54e8')
      const green = this.themeColor('--wh-success', '#12a06a')
      const chart = echarts.init(this.$refs.trendChart)
      this.trendChart = chart
      const dates = data.map(i => i.date)
      const calls = data.map(i => Number(i.callCount) || 0)
      const connected = data.map(i => Number(i.connectedCount) || 0)
      const rates = data.map(i => (Number(i.callCount) ? (Number(i.connectedCount) * 100 / Number(i.callCount)) : 0))
      const showSymbol = data.length <= 10
      chart.setOption({
        animationDuration: 900,
        animationEasing: 'cubicOut',
        tooltip: {
          trigger: 'axis',
          backgroundColor: 'rgba(29, 41, 57, 0.92)',
          borderWidth: 0,
          padding: [10, 12],
          textStyle: { color: '#fff', fontSize: 12 },
          axisPointer: { type: 'line', lineStyle: { color: 'rgba(91, 84, 232, 0.35)', width: 1, type: 'dashed' } },
          formatter: params => {
            if (!params || !params.length) return ''
            const idx = params[0].dataIndex
            const rows = [
              `<div style="font-weight:600;margin-bottom:6px">${dates[idx]}</div>`,
              `<div>外呼量：<b>${calls[idx]}</b></div>`,
              `<div>接通量：<b>${connected[idx]}</b></div>`,
              `<div>接通率：<b>${rates[idx].toFixed(1)}%</b></div>`
            ]
            return rows.join('')
          }
        },
        legend: {
          data: ['外呼量', '接通量'],
          right: 8,
          top: 0,
          icon: 'roundRect',
          itemWidth: 10,
          itemHeight: 4,
          textStyle: { color: '#667085', fontSize: 12 }
        },
        grid: { left: 44, right: 20, top: 42, bottom: 32 },
        xAxis: {
          type: 'category',
          boundaryGap: false,
          data: dates.map(d => d.substring(5)),
          axisLine: { lineStyle: { color: '#e4e7ec' } },
          axisTick: { show: false },
          axisLabel: { color: '#98a2b3', fontSize: 11, hideOverlap: true }
        },
        yAxis: {
          type: 'value',
          splitLine: { lineStyle: { color: '#f2f4f7', type: 'dashed' } },
          axisLabel: { color: '#98a2b3', fontSize: 11 }
        },
        series: [
          {
            name: '外呼量',
            type: 'line',
            smooth: 0.42,
            showSymbol,
            symbol: 'circle',
            symbolSize: 7,
            lineStyle: { width: 2.6, color: brand, shadowColor: this.withAlpha(brand, 0.25), shadowBlur: 12, shadowOffsetY: 6 },
            itemStyle: { color: brand, borderColor: '#fff', borderWidth: 2 },
            emphasis: { focus: 'series', scale: 1.4 },
            areaStyle: {
              color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                { offset: 0, color: this.withAlpha(brand, 0.26) },
                { offset: 1, color: this.withAlpha(brand, 0.01) }
              ])
            },
            data: calls
          },
          {
            name: '接通量',
            type: 'line',
            smooth: 0.42,
            showSymbol,
            symbol: 'circle',
            symbolSize: 6,
            lineStyle: { width: 2.2, color: green },
            itemStyle: { color: green, borderColor: '#fff', borderWidth: 2 },
            emphasis: { focus: 'series', scale: 1.3 },
            areaStyle: {
              color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                { offset: 0, color: this.withAlpha(green, 0.2) },
                { offset: 1, color: this.withAlpha(green, 0.01) }
              ])
            },
            data: connected
          }
        ]
      })
    },
    renderPie(data) {
      if (!this.$refs.pieChart) return
      if (this.pieChart) {
        this.pieChart.dispose()
        this.pieChart = null
      }
      const categoryLabels = { PRICE: '价格', DELIVERY: '物流', QUALITY: '质量', SERVICE: '服务', OTHER: '其他' }
      const palette = ['#5b54e8', '#2aa7a0', '#f0a020', '#3b82f6', '#e4577a', '#8b5cf6', '#94a3b8']
      const raw = (data || []).filter(i => Number(i.count) > 0)
      const pieData = raw.length
        ? raw.map(i => ({ name: categoryLabels[i.category] || i.category || '未分类', value: Number(i.count) || 0 }))
        : [{ name: '暂无数据', value: 1, itemStyle: { color: '#eef1f6' } }]
      const total = raw.reduce((sum, i) => sum + (Number(i.count) || 0), 0)
      const chart = echarts.init(this.$refs.pieChart)
      this.pieChart = chart
      chart.setOption({
        animationDuration: 900,
        animationEasing: 'cubicOut',
        color: palette,
        tooltip: {
          show: raw.length > 0,
          trigger: 'item',
          backgroundColor: 'rgba(29, 41, 57, 0.92)',
          borderWidth: 0,
          textStyle: { color: '#fff', fontSize: 12 },
          formatter: p => `${p.marker} ${p.name}：<b>${p.value}</b> 条（${p.percent}%）`
        },
        legend: {
          show: raw.length > 0,
          orient: 'vertical',
          right: 6,
          top: 'center',
          icon: 'circle',
          itemWidth: 8,
          itemHeight: 8,
          itemGap: 12,
          textStyle: { color: '#667085', fontSize: 12 },
          formatter: name => {
            const item = pieData.find(i => i.name === name)
            return `${name}  ${item ? item.value : 0}`
          }
        },
        title: {
          text: String(total),
          subtext: raw.length ? '问题总数' : '本期暂无问题',
          left: '34%',
          top: '38%',
          textAlign: 'center',
          textStyle: { fontSize: 26, fontWeight: 600, color: '#1d2939' },
          subtextStyle: { fontSize: 12, color: '#98a2b3' }
        },
        series: [{
          type: 'pie',
          radius: ['50%', '70%'],
          center: ['34%', '50%'],
          avoidLabelOverlap: true,
          padAngle: 2,
          itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
          label: { show: false },
          labelLine: { show: false },
          emphasis: {
            scale: true,
            scaleSize: 6,
            label: { show: false },
            itemStyle: { shadowBlur: 12, shadowColor: 'rgba(29, 41, 57, 0.18)' }
          },
          data: pieData
        }]
      })
    },
    handleResize() {
      if (this.trendChart) this.trendChart.resize()
      if (this.pieChart) this.pieChart.resize()
    }
  }
}
</script>

<style lang="scss" scoped>
.period-toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.period-picker {
  width: 150px;
}
.period-nav :deep(.el-button) {
  padding: 5px 8px;
}
.chart-box {
  width: 100%;
  height: 280px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 14px;
  font-weight: 600;
  color: #1d2939;
}
.card-sub {
  color: #98a2b3;
  font-size: 12px;
  font-weight: 400;
}
.report-card {
  margin-top: 12px;
}
.report-head {
  flex-wrap: wrap;
}
.report-range {
  color: #98a2b3;
  font-size: 12px;
  font-weight: 400;
}
.report-total {
  margin-bottom: 10px;
}
// 核心指标：四个大数字横排，视觉权重最高
.kpi-row {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}
.kpi-item {
  padding: 14px 16px;
  border: 1px solid var(--wh-border-light);
  border-radius: var(--wh-radius, 14px);
  background: var(--wh-surface, #fff);
  box-shadow: var(--wh-shadow-xs, none);
}
.kpi-value {
  color: var(--wh-text, #0f172a);
  font-size: 26px;
  font-weight: 700;
  line-height: 34px;
  letter-spacing: -0.01em;

  &.is-good { color: #0f7a3e; }
  &.is-mid { color: #9a5b00; }
  &.is-low { color: #c02a1c; }
}
.kpi-label {
  margin-top: 2px;
  color: var(--wh-text-regular, #334155);
  font-size: 13px;
  font-weight: 600;
  line-height: 20px;
}
.kpi-sub {
  margin-top: 4px;
  color: var(--wh-text-secondary, #64748b);
  font-size: 12px;
  line-height: 18px;
}
// 次要指标：三组小字，同组信息聚合在一起
.kpi-groups {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.kpi-group {
  padding: 10px 14px;
  border: 1px solid var(--wh-border-light);
  border-radius: var(--wh-radius-sm, 10px);
  background: var(--wh-surface-subtle, #f9fafc);
}
.group-title {
  margin-bottom: 6px;
  color: var(--wh-text-secondary, #64748b);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}
.group-items {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.group-item {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  line-height: 20px;
}
.item-label {
  color: var(--wh-text-secondary, #64748b);
}
.item-value {
  color: var(--wh-text, #0f172a);
  font-weight: 600;
}
@media (max-width: 1100px) {
  .kpi-row { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .kpi-groups { grid-template-columns: 1fr; }
}
@media (max-width: 640px) {
  .kpi-row { grid-template-columns: 1fr; }
}
.report-tabs :deep(.el-tabs__header) {
  margin-bottom: 10px;
}
.tab-label {
  font-size: 13px;
}
.rate {
  font-weight: 600;

  &.is-good { color: #0f8a5f; }
  &.is-mid { color: #b26a00; }
  &.is-low { color: #b42318; }
}
.empty-tip {
  padding: 18px 0;
  text-align: center;
  color: #98a2b3;
  font-size: 12px;
}
@media (max-width: 1100px) {
  .chart-box { height: 250px; }
  .period-toolbar { gap: 8px; }
}
@import "../wh-ui.scss";
</style>
