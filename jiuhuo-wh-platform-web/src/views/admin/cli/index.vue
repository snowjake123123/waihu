<template>
  <div class="wh-cli-container">
    <div class="wh-page-head">
      <h2 class="wh-page-title">CLI 分析通道</h2>
    </div>

    <el-card shadow="never" class="intro-card">
      <template #header><div class="card-head">
        <span>CLI / AI 分析通道</span>
        <el-tag type="success" size="small">只读</el-tag>
      </div></template>
      <el-descriptions :column="3" border size="small">
        <el-descriptions-item label="增量游标">返回的 nextCursor 直接作为下次 since 参数</el-descriptions-item>
        <el-descriptions-item label="单页上限">500 条</el-descriptions-item>
        <el-descriptions-item label="鉴权">Bearer Token（请求头 Authorization）</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card shadow="never" class="query-card">
      <template #header><div class="card-head"><span>数据预览</span></div></template>
      <el-form :inline="true" size="small">
        <el-form-item label="接口">
          <el-select v-model="endpoint" style="width: 220px">
            <el-option label="通话记录 /wh/cli/calls" value="calls" />
            <el-option label="转写文本 /wh/cli/transcripts" value="transcripts" />
            <el-option label="日小结 /wh/cli/daily-summaries" value="daily-summaries" />
          </el-select>
        </el-form-item>
        <el-form-item label="起始时间 since">
          <el-input v-model="since" placeholder="2026-11-01 00:00:00" style="width: 190px" />
        </el-form-item>
        <el-form-item label="每页条数 limit">
          <el-input-number v-model="limit" :min="1" :max="500" size="small" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" v-perm="'btn.platform.cli.query'" @click="handleQuery"><el-icon><Search /></el-icon><span>拉取</span></el-button>
          <el-button v-perm="'btn.platform.cli.copy'" @click="copyCurl"><el-icon><DocumentCopy /></el-icon><span>复制 cURL</span></el-button>
        </el-form-item>
      </el-form>

      <div class="meta-line">
        <span>本次返回 {{ result.count || 0 }} 条</span>
        <span class="cursor">下次游标：{{ result.nextCursor || '（无更多数据）' }}</span>
        <el-button type="text" size="mini" @click="useNextCursor">用下次游标继续拉取</el-button>
      </div>

      <div v-if="columns.length > 6" v-loading="loading" class="record-list">
        <article v-for="(row, index) in result.data" :key="index" class="record-card">
          <div class="record-index">记录 {{ index + 1 }}</div>
          <dl class="record-fields">
            <div v-for="col in columns" :key="col" class="record-field">
              <dt>{{ fieldLabel(col) }}</dt>
              <dd>{{ cellText(col, row[col]) }}</dd>
            </div>
          </dl>
        </article>
      </div>
      <el-table v-else v-loading="loading" :data="result.data || []" border stripe size="mini" max-height="420">
        <el-table-column v-for="col in columns" :key="col" :prop="col" :label="fieldLabel(col)" min-width="140" />
      </el-table>
    </el-card>
  </div>
</template>

<script>
import {
  getWhCliMetaAPI,
  getWhCliCallsAPI,
  getWhCliTranscriptsAPI,
  getWhCliDailySummariesAPI
} from '@/api/wh'

/**
 * 字段中文名：CLI 通道直接返回后端 Map 的英文 key，页面统一翻成业务口径
 */
const FIELD_LABELS = {
  callNo: '通话编号',
  callTime: '通话时间',
  callerUserName: '主叫人',
  calleeName: '被叫联系人',
  calleePhone: '被叫号码',
  targetCompany: '对方公司',
  targetType: '档案归属',
  targetId: '档案 ID',
  durationSec: '通话时长（秒）',
  status: '状态',
  summaryCode: '小结编码',
  summaryText: '小结内容',
  recognizedCompany: '识别公司',
  recognizedIdentity: '识别身份',
  claimStatus: '认领状态',
  updateTime: '更新时间',
  callRecordId: '通话记录 ID',
  fullText: '转写全文',
  speakerLabel: '说话人标识',
  asrProvider: '识别引擎',
  summaryDate: '小结日期',
  callCount: '外呼数',
  connectedCount: '接通数',
  durationTotal: '总时长（秒）',
  feeTotal: '话费（元）'
}

/**
 * 枚举值中文名，按字段区分（status 在三个接口里含义不同）
 */
const VALUE_LABELS = {
  status: {
    DIALING: '通话中',
    CONNECTED: '已接通',
    NO_ANSWER: '未接通',
    BUSY: '占线',
    INVALID: '呼叫失败',
    DONE: '已完成',
    PENDING: '处理中',
    FAILED: '失败',
    GENERATED: '已生成',
    GENERATING: '生成中'
  },
  targetType: {
    CUSTOMER: '客户',
    SUPPLIER: '供货商',
    LOGISTICS: '承运商',
    // 历史取值：读取兼容，新数据不再写入
    CARRIER: '承运商',
    DEALINGS: '服务商',
    OTHER: '其他'
  },
  claimStatus: {
    NONE: '未认领',
    CLAIMED: '已认领',
    IGNORED: '暂不建档'
  }
}

/**
 * 未收录字段的兜底：callRecordId → call record id
 */
function humanizeKey(key) {
  return String(key).replace(/([a-z0-9])([A-Z])/g, '$1 $2').toLowerCase()
}

export default {
  name: 'WhCliChannel',
  data() {
    return {
      meta: {},
      endpoint: 'calls',
      since: '',
      limit: 20,
      loading: false,
      result: { count: 0, nextCursor: null, data: [] }
    }
  },
  computed: {
    columns() {
      const rows = this.result.data || []
      if (!rows.length) return []
      return Object.keys(rows[0])
    }
  },
  created() {
    getWhCliMetaAPI().then(res => {
      if (res.code === 200) this.meta = res.data
    })
    this.handleQuery()
  },
  methods: {
    async handleQuery() {
      this.loading = true
      try {
        const params = { limit: this.limit }
        if (this.since) params.since = this.since
        let res = null
        if (this.endpoint === 'calls') {
          res = await getWhCliCallsAPI(params)
        } else if (this.endpoint === 'transcripts') {
          res = await getWhCliTranscriptsAPI(params)
        } else {
          res = await getWhCliDailySummariesAPI(params)
        }
        if (res.code === 200) {
          this.result = res.data
        } else {
          this.$message.error(res.msg || '拉取失败')
        }
      } finally {
        this.loading = false
      }
    },
    fieldLabel(col) {
      return FIELD_LABELS[col] || humanizeKey(col)
    },
    cellText(col, value) {
      if (value === null || value === undefined || value === '') return '—'
      if (typeof value === 'object') return JSON.stringify(value)
      const text = String(value)
      const dict = VALUE_LABELS[col]
      return dict && dict[text] ? dict[text] : text
    },
    useNextCursor() {
      if (!this.result.nextCursor) {
        this.$message.info('已无更多数据')
        return
      }
      this.since = this.result.nextCursor
      this.handleQuery()
    },
    copyCurl() {
      const url = `${window.location.origin}/api/wh/cli/${this.endpoint}?limit=${this.limit}${this.since ? '&since=' + encodeURIComponent(this.since) : ''}`
      const text = `curl -H "Authorization: Bearer <token>" "${url}"`
      const input = document.createElement('textarea')
      input.value = text
      document.body.appendChild(input)
      input.select()
      document.execCommand('copy')
      document.body.removeChild(input)
      this.$message.success('cURL 已复制到剪贴板')
    }
  }
}
</script>

<style lang="scss" scoped>
.intro-card { margin-bottom: 12px; }
.meta-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
  margin: 4px 0 12px;
  color: #667085;
  font-size: 12px;
  line-height: 20px;
}
.cursor {
  flex: 1;
  min-width: 240px;
  color: var(--wh-brand-dark);
  overflow-wrap: anywhere;
}
.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 420px;
  overflow-y: auto;
}
.record-card {
  padding: 12px;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  background: #f8f9fb;
}
.record-index {
  margin-bottom: 8px;
  color: #1d2433;
  font-size: 14px;
  font-weight: 600;
}
.record-fields {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(220px, 100%), 1fr));
  gap: 12px 16px;
  margin: 0;
}
.record-field {
  min-width: 0;

  dt { color: #667085; font-size: 12px; line-height: 18px; overflow-wrap: anywhere; }
  dd { margin: 2px 0 0; color: #1d2433; font-size: 14px; line-height: 20px; white-space: pre-wrap; overflow-wrap: anywhere; }
}
@media (max-width: 640px) {
  .cursor { min-width: 100%; }
}
@import "../../workbench/wh-ui.scss";
</style>

