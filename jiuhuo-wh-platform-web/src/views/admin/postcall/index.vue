<template>
  <div v-loading="loading" class="postcall-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">后处理队列</h2>
      <div class="head-actions">
        <el-button :loading="running" @click="loadAll">刷新</el-button>
        <el-button type="primary" v-perm="'btn.platform.postcall.retry'" :loading="batchLoading" @click="batchRetry">
          批量重试当前筛选
        </el-button>
        <el-button v-perm="'btn.platform.postcall.config'" @click="openConfig">开关配置</el-button>
      </div>
    </div>

    <!-- 成功率卡片 -->
    <div class="stat-cards">
      <div v-for="item in statCards" :key="item.key" class="stat-card">
        <div class="stat-title">{{ item.title }}</div>
        <div class="stat-value">{{ item.value }}%</div>
        <div class="stat-sub">共 {{ item.total }} 条 · 失败 {{ item.failed }} 条 · 平均 {{ item.avgMs }}ms</div>
      </div>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="200px" @change="search" />
      <el-select v-model="query.stage" placeholder="全部阶段" clearable style="width: 140px" @change="search">
        <el-option label="转写 ASR" value="ASR" />
        <el-option label="小结 SUMMARY" value="SUMMARY" />
        <el-option label="ERP 写回" value="ERP_WRITEBACK" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="search">
        <el-option label="排队中" value="PENDING" />
        <el-option label="处理中" value="RUNNING" />
        <el-option label="失败" value="FAILED" />
        <el-option label="死信" value="DEAD" />
        <el-option label="已跳过" value="SKIPPED" />
        <el-option label="成功" value="SUCCESS" />
      </el-select>
      <el-input v-model="query.errorCode" placeholder="错误码" clearable style="width: 150px" @keyup.enter="search" />
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <span v-if="topErrors.length" class="top-errors">
        TOP 错误：
        <el-tag v-for="e in topErrors" :key="e.code" size="small" type="danger" effect="plain" class="err-tag"
          @click="filterError(e.code)">{{ e.code }} ({{ e.count }})</el-tag>
      </span>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column prop="taskNo" label="任务号" min-width="164" />
      <el-table-column prop="callNo" label="通话编号" min-width="140">
        <template #default="{ row }">{{ row.callNo || row.callRecordId }}</template>
      </el-table-column>
      <el-table-column prop="calleePhone" label="被叫" width="120" />
      <el-table-column label="阶段" width="100">
        <template #default="{ row }">{{ stageText(row.stage) }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="96" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="light">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="重试" width="80" align="center">
        <template #default="{ row }">{{ row.retryCount }}/{{ row.maxRetry }}</template>
      </el-table-column>
      <el-table-column prop="errorCode" label="错误码" width="150" />
      <el-table-column prop="errorMsg" label="错误信息" min-width="220" show-overflow-tooltip />
      <el-table-column label="下次重试" width="160">
        <template #default="{ row }">{{ row.nextRetryTime || '—' }}</template>
      </el-table-column>
      <el-table-column label="耗时" width="86" align="right">
        <template #default="{ row }">{{ row.durationMs == null ? '—' : row.durationMs + 'ms' }}</template>
      </el-table-column>
      <el-table-column label="来源" width="92">
        <template #default="{ row }">{{ triggerText(row.triggerSource) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" align="center" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status !== 'SUCCESS' && row.status !== 'RUNNING'" link type="primary"
            @click="retryRow(row)">重试</el-button>
          <el-button link type="info" @click="showDetail(row)">明细</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无后处理任务</div></template>
    </el-table>

    <div class="pager">
      <el-pagination background
        v-if="Number(total) > 0"
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        :page-sizes="[20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <!-- 开关配置 -->
    <el-dialog v-model="configVisible" title="后处理开关" width="520px">
      <el-form :model="configForm" label-width="170px">
        <el-form-item label="自动转写">
          <el-switch v-model="configForm['postcall.autoTranscribe']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="自动生成小结">
          <el-switch v-model="configForm['postcall.autoSummary']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="自动写回 ERP">
          <el-switch v-model="configForm['postcall.erpWriteback.enabled']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="写回前必须有小结">
          <el-switch v-model="configForm['postcall.erp.requireSummary']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="写回携带录音地址">
          <el-switch v-model="configForm['postcall.erp.pushRecording']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="最大重试次数">
          <el-input-number v-model="configForm['postcall.maxRetry']" :min="0" :max="10" />
        </el-form-item>
        <el-form-item label="仅已接通">
          <el-switch v-model="configForm['postcall.onlyConnected']" active-value="true" inactive-value="false" />
        </el-form-item>
        <el-form-item label="最短通话时长（秒）">
          <el-input-number v-model="configForm['postcall.minDurationSec']" :min="0" :max="600" />
        </el-form-item>
        <el-form-item label="RUNNING 超时（分钟）">
          <el-input-number v-model="configForm['postcall.running.timeoutMinutes']" :min="5" :max="180" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="configVisible = false">取消</el-button>
        <el-button type="primary" :loading="configSaving" @click="saveConfig">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailVisible" title="任务明细" width="560px">
      <pre class="detail-json">{{ detailText }}</pre>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformPostcallPageAPI,
  getPlatformPostcallStatisticsAPI,
  batchRetryPostcallAPI,
  getPlatformPostcallConfigAPI,
  savePlatformPostcallConfigAPI
} from '@/api/wh/postcall'

export default {
  name: 'PlatformPostcallPanel',
  data() {
    return {
      loading: false,
      running: false,
      batchLoading: false,
      list: [],
      total: 0,
      stats: {},
      topErrors: [],
      query: { tenantId: '', stage: '', status: 'FAILED', errorCode: '', pageNum: 1, pageSize: 20 },
      configVisible: false,
      configForm: {},
      configSaving: false,
      detailVisible: false,
      detailText: ''
    }
  },
  computed: {
    statCards() {
      const build = (key, title) => {
        const s = this.stats[key] || {}
        return {
          key,
          title,
          value: s.successRate == null ? 0 : s.successRate,
          total: s.total || 0,
          failed: s.failed || 0,
          avgMs: s.avgMs || 0
        }
      }
      return [build('asr', '转写成功率'), build('summary', '小结成功率'), build('erp', 'ERP 写回成功率')]
    }
  },
  created() {
    this.loadAll()
  },
  methods: {
    stageText(s) {
      const map = { ASR: '转写', SUMMARY: '小结', ERP_WRITEBACK: 'ERP 写回' }
      return map[s] || s || '—'
    },
    statusText(s) {
      const map = {
        PENDING: '排队中',
        RUNNING: '处理中',
        SUCCESS: '成功',
        FAILED: '失败',
        DEAD: '死信',
        SKIPPED: '已跳过'
      }
      return map[s] || s || '—'
    },
    statusType(s) {
      const map = { SUCCESS: 'success', PENDING: 'info', RUNNING: 'warning', FAILED: 'danger', DEAD: 'danger', SKIPPED: 'info' }
      return map[s] || 'info'
    },
    triggerText(t) {
      const map = { CALLBACK: '回调', MANUAL: '手动', SCHEDULE: '补偿' }
      return map[t] || t || '—'
    },
    async loadAll() {
      this.running = true
      try {
        await Promise.all([this.loadData(), this.loadStats()])
      } finally {
        this.running = false
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformPostcallPageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.list) || []
          this.total = (res.data && res.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    async loadStats() {
      const res = await getPlatformPostcallStatisticsAPI()
      if (res.code === 200) {
        this.stats = res.data || {}
        this.topErrors = (res.data && res.data.topErrors) || []
      }
    },
    search() {
      this.query.pageNum = 1
      this.loadData()
    },
    filterError(code) {
      this.query.errorCode = code
      this.query.status = ''
      this.search()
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
    async retryRow(row) {
      const res = await batchRetryPostcallAPI({ taskIds: [row.taskId] })
      if (res.code === 200) {
        this.$message.success('已重新入队')
        this.loadAll()
      } else {
        this.$message.error(res.msg || '重试失败')
      }
    },
    async batchRetry() {
      this.batchLoading = true
      try {
        const res = await batchRetryPostcallAPI({
          stage: this.query.stage || null,
          status: this.query.status || 'FAILED',
          errorCode: this.query.errorCode || null
        })
        if (res.code === 200) {
          const d = res.data || {}
          this.$message.success('已提交重试，成功 ' + (d.success || 0) + ' 条，失败 ' + ((d.failures || []).length) + ' 条')
          this.loadAll()
        } else {
          this.$message.error(res.msg || '批量重试失败')
        }
      } finally {
        this.batchLoading = false
      }
    },
    async openConfig() {
      const res = await getPlatformPostcallConfigAPI()
      if (res.code === 200) {
        this.configForm = Object.assign({}, res.data)
        this.configVisible = true
      }
    },
    async saveConfig() {
      this.configSaving = true
      try {
        const res = await savePlatformPostcallConfigAPI(this.configForm)
        if (res.code === 200) {
          this.$message.success('已保存')
          this.configVisible = false
        } else {
          this.$message.error(res.msg || '保存失败')
        }
      } finally {
        this.configSaving = false
      }
    },
    showDetail(row) {
      this.detailText = JSON.stringify(row, null, 2)
      this.detailVisible = true
    }
  }
}
</script>

<style scoped>
.postcall-wrap { display: flex; flex-direction: column; gap: 12px; }
.head-actions { display: flex; gap: 8px; }
.stat-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 10px; }
.stat-card { padding: 12px; border: 1px solid #eaecf0; border-radius: 8px; background: #fafbfd; }
.stat-title { font-size: 12px; color: #667085; }
.stat-value { margin: 4px 0; font-size: 22px; font-weight: 600; color: #1d2433; }
.stat-sub { font-size: 12px; color: #98a2b3; }
.toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #fff; }
.top-errors { display: flex; align-items: center; gap: 4px; font-size: 12px; color: #667085; }
.err-tag { cursor: pointer; }
.pager { display: flex; justify-content: flex-end; }
.empty { padding: 24px; text-align: center; color: #98a2b3; font-size: 13px; }
.detail-json { max-height: 420px; margin: 0; padding: 12px; border: 1px solid #e4e7ec; border-radius: 6px; background: #f8f9fb; font-size: 12px; line-height: 20px; white-space: pre-wrap; overflow: auto; }
</style>
