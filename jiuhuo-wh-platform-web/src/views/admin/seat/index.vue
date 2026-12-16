<template>
  <div class="ov-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">坐席总览</h2>
      <span class="head-note">跨租户查看坐席配额、在线状态与并发占用，仅平台运营可见</span>
    </div>

    <div class="stat-grid">
      <div v-for="s in cards" :key="s.label" class="stat-card">
        <div class="stat-label">{{ s.label }}</div>
        <div class="stat-value">{{ s.value }}<span v-if="s.unit" class="stat-unit">{{ s.unit }}</span></div>
        <div class="stat-foot">{{ s.foot }}</div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <span>坐席列表</span>
        <span class="panel-sub">数据来自 wh_seat / wh_seat_state，实时刷新</span>
      </div>
      <div class="toolbar">
        <wh-tenant-select v-model="query.tenantId" width="200px" placeholder="全部租户" @change="loadRows" />
        <el-input v-model="query.keyword" placeholder="坐席号 / 姓名" clearable style="width: 180px" @keyup.enter="loadRows" />
        <el-select v-model="query.status" placeholder="启用状态" clearable style="width: 120px" @change="loadRows">
          <el-option label="启用" value="ENABLED" />
          <el-option label="停用" value="DISABLED" />
        </el-select>
        <el-button type="primary" @click="loadRows">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="flex-1"></div>
        <el-button @click="loadStats">刷新汇总</el-button>
      </div>

      <div class="table-wrap">
        <el-table v-loading="loading" :data="rows" size="small" border>
          <el-table-column label="租户" min-width="150">
            <template #default="{ row }">{{ tenantLabel(row.tenantId) || row.tenantId }}</template>
          </el-table-column>
          <el-table-column prop="seatNo" label="坐席号" width="100" />
          <el-table-column prop="seatName" label="坐席" min-width="110" />
          <el-table-column prop="userName" label="员工" min-width="90" />
          <el-table-column prop="appName" label="应用" min-width="120">
            <template #default="{ row }">{{ row.appName || '未绑定' }}</template>
          </el-table-column>
          <el-table-column label="并发" width="80" align="center">
            <template #default="{ row }">{{ row.concurrencyUsed || 0 }} / {{ row.maxConcurrent || 1 }}</template>
          </el-table-column>
          <el-table-column label="在线状态" width="110" align="center">
            <template #default="{ row }">
              <span class="state-dot" :class="stateClass(row.workStatus)"></span>{{ stateText(row.workStatus) }}
            </template>
          </el-table-column>
          <el-table-column label="启用" width="80" align="center">
            <template #default="{ row }"><el-tag size="small" :type="row.status === 'ENABLED' ? 'success' : 'info'">{{ row.status === 'ENABLED' ? '启用' : '停用' }}</el-tag></template>
          </el-table-column>
          <el-table-column label="技能组" min-width="130">
            <template #default="{ row }">
              <el-tag v-for="s in row.skillGroups || []" :key="s.skillGroupId" size="small" class="skill-tag">{{ s.groupName }}</el-tag>
              <span v-if="!(row.skillGroups || []).length">—</span>
            </template>
          </el-table-column>
          <el-table-column label="今日通话/接通" width="120" align="center">
            <template #default="{ row }">{{ row.todayCalls || 0 }} / {{ row.todayConnected || 0 }}</template>
          </el-table-column>
          <el-table-column label="最近心跳" width="150">
            <template #default="{ row }">{{ formatTime(row.heartbeatTime) }}</template>
          </el-table-column>
        </el-table>
      </div>

      <div class="pager">
        <el-pagination
          v-if="Number(total) > 0"
          background
          :current-page="query.pageNum"
          :page-size="query.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="s => { query.pageSize = s; query.pageNum = 1; loadRows() }"
          @current-change="p => { query.pageNum = p; loadRows() }"
        />
      </div>
    </div>
  </div>
</template>

<script>
import { getWhPlatformSeatPageAPI, getWhPlatformSeatStatisticsAPI } from '@/api/wh/seat'
import { tenantLabel } from '@/utils/wh-dict'

export default {
  name: 'WhPlatformSeat',
  data() {
    return {
      loading: false,
      rows: [],
      total: 0,
      stats: {},
      query: { tenantId: '', keyword: '', status: '', pageNum: 1, pageSize: 20 }
    }
  },
  computed: {
    cards() {
      const s = this.stats || {}
      return [
        { label: '在线坐席', value: s.online || 0, unit: '人', foot: '空闲 + 振铃 + 通话 + 话后 + 小休' },
        { label: '空闲', value: s.idle || 0, unit: '人', foot: '可立即派单' },
        { label: '通话中', value: s.talking || 0, unit: '人', foot: '当前并发 ' + (s.currentConcurrency || 0) + ' 路' },
        { label: '小休', value: s.break || 0, unit: '人', foot: '不参与自动分配' },
        { label: '离线', value: s.offline || 0, unit: '人', foot: '心跳超时或主动下线' },
        { label: '今日通话', value: s.todayCalls || 0, unit: '次', foot: '接通 ' + (s.todayConnected || 0) + ' 次 · 均长 ' + (s.avgDurationSec || 0) + ' 秒' }
      ]
    }
  },
  created() {
    this.loadStats()
    this.loadRows()
  },
  methods: {
    tenantLabel,
    async loadStats() {
      try {
        const r = await getWhPlatformSeatStatisticsAPI()
        if (r.code === 200) this.stats = r.data || {}
      } catch (e) { /* 汇总失败不阻塞列表 */ }
    },
    async loadRows() {
      this.loading = true
      try {
        const r = await getWhPlatformSeatPageAPI(this.query)
        if (r.code === 200) {
          this.rows = (r.data && r.data.records) || []
          this.total = Number(r.data && r.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    reset() {
      this.query = { tenantId: '', keyword: '', status: '', pageNum: 1, pageSize: 20 }
      this.loadRows()
    },
    stateText(s) {
      return { OFFLINE: '离线', IDLE: '空闲', RINGING: '振铃', TALKING: '通话中', ACW: '话后处理', BREAK: '小休' }[s] || s || '离线'
    },
    stateClass(s) {
      return {
        OFFLINE: 'is-offline', IDLE: 'is-idle', RINGING: 'is-ringing',
        TALKING: 'is-talking', ACW: 'is-acw', BREAK: 'is-break'
      }[s] || 'is-offline'
    },
    formatTime(t) {
      if (!t) return '—'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    }
  }
}
</script>

<style lang="scss" scoped>
.toolbar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin: 10px 0 12px; }
.flex-1 { flex: 1; }
.state-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 5px; background: #98a2b3; }
.state-dot.is-idle { background: #12b76a; }
.state-dot.is-ringing { background: #f79009; }
.state-dot.is-talking { background: #2563eb; }
.state-dot.is-acw { background: #7a5af8; }
.state-dot.is-break { background: #f04438; }
.state-dot.is-offline { background: #98a2b3; }
.skill-tag { margin-right: 4px; }
.pager { display: flex; justify-content: flex-end; padding-top: 12px; }
</style>
