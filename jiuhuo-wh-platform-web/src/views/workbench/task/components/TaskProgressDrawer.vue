<template>
  <el-drawer :model-value="modelValue" title="任务进度" size="560px" @update:model-value="v => $emit('update:modelValue', v)" @open="load">
    <div v-loading="loading" class="progress-drawer">
      <div class="task-head">
        <div class="task-name">{{ task && task.taskName }}</div>
        <el-tag size="small" :type="statusTag">{{ statusText }}</el-tag>
      </div>

      <div class="metric-grid">
        <div v-for="m in metrics" :key="m.label" class="metric">
          <div class="metric-label">{{ m.label }}</div>
          <div class="metric-value">{{ m.value }}<span v-if="m.unit" class="unit">{{ m.unit }}</span></div>
        </div>
      </div>

      <div class="progress-block">
        <div class="progress-head">
          <span>完成进度</span>
          <span class="progress-num">{{ called }} / {{ progress.total || 0 }}</span>
        </div>
        <el-progress :percentage="callRate" :stroke-width="10" :show-text="false" />
        <div class="progress-foot">拨打率 {{ callRate }}% · 接通率 {{ progress.connectRate || 0 }}% · 预计还需 {{ progress.estimateFinishMinutes || 0 }} 分钟</div>
      </div>

      <div class="sub-title">按坐席统计</div>
      <el-table :data="progress.byUser || []" size="small" border empty-text="尚未分配坐席">
        <el-table-column prop="userName" label="坐席" min-width="90" />
        <el-table-column prop="assigned" label="分得" width="60" align="right" />
        <el-table-column prop="called" label="已拨" width="60" align="right" />
        <el-table-column prop="connected" label="接通" width="60" align="right" />
        <el-table-column prop="connectRate" label="接通率" width="72" align="right">
          <template #default="{ row }">{{ row.connectRate || 0 }}%</template>
        </el-table-column>
      </el-table>

      <div class="sub-title">进度趋势（整十分钟快照）</div>
      <el-table :data="trend" size="small" border empty-text="快照任务每 5 分钟生成一次，稍后再看">
        <el-table-column prop="snapTime" label="时间" min-width="130">
          <template #default="{ row }">{{ formatTime(row.snapTime) }}</template>
        </el-table-column>
        <el-table-column prop="pendingCount" label="待拨" width="60" align="right" />
        <el-table-column prop="connectedCount" label="接通" width="60" align="right" />
        <el-table-column prop="unreachedCount" label="未接" width="60" align="right" />
        <el-table-column prop="connectRate" label="接通率" width="72" align="right">
          <template #default="{ row }">{{ row.connectRate || 0 }}%</template>
        </el-table-column>
      </el-table>
    </div>
  </el-drawer>
</template>

<script>
import { getWhTaskProgressAPI, getWhTaskProgressTrendAPI } from '@/api/wh/task'

export default {
  name: 'TaskProgressDrawer',
  props: {
    modelValue: { type: Boolean, default: false },
    task: { type: Object, default: null }
  },
  data() {
    return { loading: false, progress: {}, trend: [], timer: null }
  },
  computed: {
    statusText() { return { PENDING: '待拨', DIALING: '拨打中', PAUSED: '已暂停', DONE: '已完成', CLOSED: '已关闭' }[this.progress.status] || '-' },
    statusTag() { return { PENDING: 'info', DIALING: 'warning', PAUSED: 'warning', DONE: 'success', CLOSED: 'danger' }[this.progress.status] || '' },
    called() {
      const p = this.progress
      if (!p || !p.total) return 0
      return Math.max(Number(p.total) - Number(p.pending || 0) - Number(p.retryPending || 0), 0)
    },
    callRate() {
      const total = Number(this.progress.total || 0)
      return total ? Math.min(Math.round(this.called * 1000 / total) / 10, 100) : 0
    },
    metrics() {
      const p = this.progress || {}
      return [
        { label: '名单总数', value: p.total || 0 },
        { label: '可拨待拨', value: p.pending || 0 },
        { label: '待重试', value: p.retryPending || 0 },
        { label: '拨打中', value: p.dialing || 0 },
        { label: '已接通', value: p.connected || 0 },
        { label: '未接通', value: p.unreached || 0 },
        { label: '已分配', value: p.assigned || 0 },
        { label: '未分配', value: p.unassigned || 0 },
        { label: '今日拨打', value: p.todayCalled || 0 },
        { label: '平均时长', value: p.avgDurationSec || 0, unit: '秒' }
      ]
    }
  },
  watch: {
    modelValue(v) { if (v) this.load() },
    'task.id'() { if (this.modelValue) this.load() }
  },
  beforeUnmount() { this.stopTimer() },
  methods: {
    async load() {
      if (!this.task || !this.task.id) return
      this.loading = true
      try {
        const [p, t] = await Promise.all([
          getWhTaskProgressAPI(this.task.id),
          getWhTaskProgressTrendAPI(this.task.id, 24)
        ])
        if (p.code === 200) this.progress = p.data || {}
        if (t.code === 200) this.trend = t.data || []
      } catch (e) {
        // 进度是辅助信息，失败时保留上次结果
      } finally {
        this.loading = false
        this.startTimer()
      }
    },
    startTimer() {
      this.stopTimer()
      this.timer = setInterval(() => {
        if (this.modelValue && document.visibilityState === 'visible') this.load()
      }, 30000)
    },
    stopTimer() { if (this.timer) { clearInterval(this.timer); this.timer = null } },
    formatTime(t) {
      if (!t) return '-'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    }
  }
}
</script>

<style lang="scss" scoped>
.progress-drawer { display: flex; flex-direction: column; gap: 16px; }
.task-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.task-name { font-size: 16px; font-weight: 600; color: #1f2937; }
.metric-grid { display: grid; grid-template-columns: repeat(5, 1fr); gap: 10px; }
.metric { padding: 10px 12px; border: 1px solid #eaecf0; border-radius: 8px; background: #fcfdff; }
.metric-label { color: #667085; font-size: 12px; }
.metric-value { margin-top: 4px; font-size: 20px; font-weight: 650; color: #1f2937; font-variant-numeric: tabular-nums; }
.metric-value .unit { margin-left: 2px; font-size: 12px; font-weight: 400; color: #667085; }
.progress-block { padding: 12px 14px; border: 1px solid #eaecf0; border-radius: 8px; }
.progress-head { display: flex; justify-content: space-between; color: #344054; font-size: 13px; margin-bottom: 8px; }
.progress-num { font-variant-numeric: tabular-nums; color: #667085; }
.progress-foot { margin-top: 8px; color: #667085; font-size: 12px; }
.sub-title { font-size: 13px; font-weight: 600; color: #344054; margin-bottom: -6px; }
</style>
