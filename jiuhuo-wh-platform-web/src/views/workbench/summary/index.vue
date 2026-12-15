<template>
  <div class="wh-page">
    <!-- 页面标题 -->
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">外呼日小结</div>
        <div class="wh-page-desc">按日汇总坐席通话量、接通与话费，生成小结后可写入跟进</div>
      </div>
    </div>

    <!-- 筛选 -->
    <div class="search-bar">
      <el-date-picker v-model="genDate" type="date" placeholder="选择日期" size="small" style="width: 160px" />
      <el-button type="primary" size="small" :loading="genLoading" @click="handleGenerate"><el-icon><MagicStick /></el-icon><span>生成当日小结</span></el-button>
      <span class="divider" />
      <el-input v-model="query.callerUserName" placeholder="主叫人" clearable size="small" style="width: 130px" />
      <el-date-picker v-model="dateRange" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" size="small" style="width: 230px" />
      <el-select v-model="query.status" placeholder="状态" clearable size="small" style="width: 120px">
        <el-option label="草稿" value="DRAFT" />
        <el-option label="已确认" value="CONFIRMED" />
        <el-option label="已写入跟进" value="WRITTEN" />
      </el-select>
      <el-button size="small" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button size="small" @click="handleReset"><el-icon><Refresh /></el-icon><span>重置</span></el-button>
    </div>

    <!-- 列表 -->
    <div class="card-wrap">
    <el-table v-loading="loading" :data="tableData" border stripe style="width: 100%">
      <el-table-column prop="summaryDate" label="小结日期" width="104">
        <template #default="s">{{ formatDate(s.row.summaryDate) }}</template>
      </el-table-column>
      <el-table-column prop="callerUserName" label="主叫人" width="88" />
      <el-table-column prop="callCount" label="通话总数" width="80" align="center" />
      <el-table-column prop="connectedCount" label="接通数" width="72" align="center" />
      <el-table-column label="总时长" width="80" align="center">
        <template #default="s">{{ formatDuration(s.row.durationTotal) }}</template>
      </el-table-column>
      <el-table-column prop="feeTotal" label="话费合计" width="88" align="right">
        <template #default="s">¥{{ Number(s.row.feeTotal || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="96" align="center">
        <template #default="s">
          <el-tag :type="statusTag(s.row.status)" size="small">{{ statusText(s.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="summaryText" label="日小结内容" min-width="240">
        <template #default="s">
          <el-tooltip :content="s.row.summaryText || '—'" placement="top" :show-after="300">
            <span class="summary-text-ellipsis">{{ oneLineText(s.row.summaryText) }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="136" align="center">
        <template #default="s">
          <el-button type="text" size="mini" @click="openDetail(s.row)">查看</el-button>
          <el-button type="text" size="mini" @click="handleWrite(s.row)">写入跟进</el-button>
        </template>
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

    <!-- 详情弹窗 -->
    <el-dialog title="日小结详情" v-model="detailVisible" width="780px" top="8vh">
      <div v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="小结日期">{{ formatDate(detail.summaryDate) }}</el-descriptions-item>
          <el-descriptions-item label="主叫人">{{ detail.callerUserName }}</el-descriptions-item>
          <el-descriptions-item label="通话总数">{{ detail.callCount }}</el-descriptions-item>
          <el-descriptions-item label="接通数">{{ detail.connectedCount }}</el-descriptions-item>
          <el-descriptions-item label="总时长">{{ formatDuration(detail.durationTotal) }}</el-descriptions-item>
          <el-descriptions-item label="话费合计">¥{{ Number(detail.feeTotal || 0).toFixed(2) }}</el-descriptions-item>
        </el-descriptions>
        <div class="section-head" style="margin-top: 16px">
          <h4>小结内容（可编辑确认）</h4>
          <div>
            <el-button size="mini" @click="handleSave">保存</el-button>
            <el-button size="mini" type="primary" @click="handleConfirm">确认</el-button>
            <el-button size="mini" type="success" @click="handleWrite(detail)">写入跟进</el-button>
          </div>
        </div>
        <el-input v-model="detail.summaryText" type="textarea" :rows="14" />
      </div>
    </el-dialog>
  </div>
</template>

<script>
import {
  generateWhDailySummaryAPI,
  getWhDailySummaryPageAPI,
  getWhDailySummaryDetailAPI,
  saveWhDailySummaryAPI,
  writeWhDailySummaryFollowUpAPI
} from '@/api/wh'

export default {
  name: 'WhDailySummary',
  data() {
    return {
      loading: false,
      genLoading: false,
      genDate: new Date(),
      tableData: [],
      total: 0,
      dateRange: [],
      query: { callerUserName: '', status: '', startDate: null, endDate: null, pageNum: 1, pageSize: 10 },
      detailVisible: false,
      detail: null
    }
  },
  created() {
    this.getList()
  },
  methods: {
    formatDate(time) {
      if (!time) return '-'
      const d = new Date(time)
      const pad = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
    },
    formatDuration(sec) {
      if (!sec) return '00:00'
      const m = Math.floor(sec / 60)
      const s = sec % 60
      return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
    },
    statusText(status) {
      const map = { DRAFT: '草稿', CONFIRMED: '已确认', WRITTEN: '已写入跟进' }
      return map[status] || status
    },
    // 日小结原文带换行，直接渲染会把行撑高；列表只显示单行，完整内容走 tooltip / 查看
    oneLineText(text) {
      const value = String(text || '').replace(/\s+/g, ' ').trim()
      return value || '—'
    },
    statusTag(status) {
      const map = { DRAFT: 'info', CONFIRMED: 'warning', WRITTEN: 'success' }
      return map[status] || 'info'
    },
    async getList() {
      this.loading = true
      try {
        const res = await getWhDailySummaryPageAPI(this.query)
        if (res.code === 200) {
          this.tableData = res.data.records || []
          this.total = res.data.total || 0
        }
      } finally {
        this.loading = false
      }
    },
    handleGenerate() {
      this.genLoading = true
      generateWhDailySummaryAPI({ date: this.formatDate(this.genDate) }).then(res => {
        if (res.code === 200) {
          this.$message.success(`已生成 ${res.data.length} 条当日小结`)
          this.getList()
        } else {
          this.$message.error(res.msg || '生成失败')
        }
      }).finally(() => { this.genLoading = false })
    },
    handleSearch() {
      if (this.dateRange && this.dateRange.length === 2) {
        this.query.startDate = this.formatDate(this.dateRange[0])
        this.query.endDate = this.formatDate(this.dateRange[1])
      } else {
        this.query.startDate = null
        this.query.endDate = null
      }
      this.query.pageNum = 1
      this.getList()
    },
    handleReset() {
      this.query = { callerUserName: '', status: '', startDate: null, endDate: null, pageNum: 1, pageSize: 10 }
      this.dateRange = []
      this.getList()
    },
    handleSizeChange(size) {
      this.query.pageSize = size
      this.query.pageNum = 1
      this.getList()
    },
    handlePageChange(page) {
      this.query.pageNum = page
      this.getList()
    },
    openDetail(row) {
      getWhDailySummaryDetailAPI(row.id).then(res => {
        if (res.code === 200) {
          this.detail = res.data
          this.detailVisible = true
        }
      })
    },
    handleSave() {
      saveWhDailySummaryAPI(this.detail.id, { summaryText: this.detail.summaryText }).then(res => {
        if (res.code === 200) {
          this.$message.success('已保存')
          this.getList()
        }
      })
    },
    handleConfirm() {
      saveWhDailySummaryAPI(this.detail.id, { summaryText: this.detail.summaryText, status: 'CONFIRMED' }).then(res => {
        if (res.code === 200) {
          this.$message.success('已确认')
          this.getList()
        }
      })
    },
    handleWrite(row) {
      writeWhDailySummaryFollowUpAPI(row.id).then(res => {
        if (res.code === 200) {
          this.$message.success('日小结已写入跟进记录')
          this.getList()
        }
      })
    }
  }
}
</script>

<style lang="scss" scoped>
/* 日小结列表单元格强制单行省略，避免长文本/换行把行高撑到三四百像素 */
.summary-text-ellipsis {
  display: block;
  max-width: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  cursor: pointer;
}
.divider {
  width: 1px;
  height: 20px;
  background: #e4e7ec;
}
.section-head {
  margin-bottom: 8px;
}
.section-head h4 {
  margin: 0;
  padding-left: 8px;
  border-left: 3px solid var(--wh-brand);
  color: #1d2433;
  font-size: 14px;
  line-height: 20px;
}
.section-head > div {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
@media (max-width: 768px) {
  .divider { display: none; }
}
@import "../wh-ui.scss";
</style>
