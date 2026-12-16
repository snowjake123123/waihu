<template>
  <div class="wh-page">
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">问题库</div>
        <div class="wh-page-desc">AI 从通话中识别出的客户问题，确认后进入研发需求池</div>
      </div>
    </div>

    <div class="search-bar">
      <el-input
        v-model="queryParams.keyword"
        placeholder="搜索问题内容"
        clearable
        style="width: 220px"
        @clear="handleSearch"
        @keyup.enter="handleSearch"
      />
      <el-select v-model="queryParams.priority" placeholder="优先级" clearable style="width: 120px" @change="handleSearch">
        <el-option label="高" value="HIGH" />
        <el-option label="中" value="MEDIUM" />
        <el-option label="低" value="LOW" />
      </el-select>
      <el-select v-model="queryParams.confirmStatus" placeholder="入池状态" clearable style="width: 130px" @change="handleSearch">
        <el-option label="待确认" value="PENDING" />
        <el-option label="已入池" value="IN_POOL" />
        <el-option label="已忽略" value="IGNORED" />
      </el-select>
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="handleReset"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
    </div>

    <div class="card-wrap">
      <el-table v-loading="loading" :data="problemList" border stripe>
        <el-table-column label="问题内容" min-width="240">
          <template #default="s">
            <el-link type="primary" :underline="false" class="problem-link" @click="openProblemDetail(s.row)">
              {{ s.row.content || '（无内容）' }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="类别" width="88">
          <template #default="s">{{ s.row.category || '-' }}</template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="72" align="center">
          <template #default="s">
            <span :class="['prio', priorityClass(s.row.priority)]">{{ priorityText(s.row.priority) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="intentLevel" label="意向等级" width="88">
          <template #default="s">{{ levelText(s.row.intentLevel) }}</template>
        </el-table-column>
        <el-table-column prop="callRecordId" label="来源通话" width="176">
          <template #default="s">
            <el-link v-if="s.row.callRecordId" type="primary" :underline="false" class="call-no" @click="goCallRecord(s.row.callRecordId)">
              #{{ s.row.callRecordId }}
            </el-link>
            <span v-else class="sub-text">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="firstAskTime" label="首次提问" width="136">
          <template #default="s">{{ formatDate(s.row.firstAskTime) }}</template>
        </el-table-column>
        <el-table-column prop="confirmStatus" label="状态" width="88" align="center">
          <template #default="s">
            <el-tag :type="statusTag(s.row.confirmStatus)" size="small">{{ statusText(s.row.confirmStatus) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="148" align="center">
          <template #default="s">
            <template v-if="isPending(s.row.confirmStatus)">
              <el-button type="primary" size="small" @click="handleIntoPool(s.row)">确认入池</el-button>
              <el-button size="small" @click="handleIgnore(s.row)">忽略</el-button>
            </template>
            <span v-else class="done-text">{{ s.row.confirmStatus === 'IN_POOL' ? '已进入需求池' : '已处理' }}</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-if="Number(total) > 0"
          background
          layout="total, sizes, prev, pager, next, jumper"
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="Number(total) || 0"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </div>

    <!-- 问题详情 -->
    <el-dialog title="问题详情" v-model="detailVisible" width="640px">
      <div v-if="currentProblem" class="problem-detail">
        <div class="pd-row">
          <span class="pd-label">问题内容</span>
          <div class="pd-value">{{ currentProblem.content || '-' }}</div>
        </div>
        <div class="pd-grid">
          <div class="pd-row"><span class="pd-label">类别</span><span class="pd-value">{{ currentProblem.category || '-' }}</span></div>
          <div class="pd-row"><span class="pd-label">优先级</span><span class="pd-value">{{ priorityText(currentProblem.priority) }}</span></div>
          <div class="pd-row"><span class="pd-label">意向等级</span><span class="pd-value">{{ levelText(currentProblem.intentLevel) }}</span></div>
          <div class="pd-row"><span class="pd-label">状态</span><span class="pd-value"><el-tag :type="statusTag(currentProblem.confirmStatus)" size="small">{{ statusText(currentProblem.confirmStatus) }}</el-tag></span></div>
          <div class="pd-row"><span class="pd-label">首次提问</span><span class="pd-value">{{ formatDate(currentProblem.firstAskTime) }}</span></div>
          <div class="pd-row"><span class="pd-label">确认时间</span><span class="pd-value">{{ currentProblem.confirmTime ? formatDate(currentProblem.confirmTime) : '-' }}</span></div>
          <div class="pd-row"><span class="pd-label">修改次数</span><span class="pd-value">{{ currentProblem.modified || 0 }}</span></div>
          <div class="pd-row">
            <span class="pd-label">来源通话</span>
            <span class="pd-value">
              <el-link v-if="currentProblem.callRecordId" type="primary" :underline="false" @click="goCallRecord(currentProblem.callRecordId)">
                #{{ currentProblem.callRecordId }} · 查看通话详情
              </el-link>
              <span v-else class="sub-text">未关联通话</span>
            </span>
          </div>
        </div>
      </div>
      <template #footer>
        <div>
          <el-button @click="detailVisible = false">关闭</el-button>
          <el-button v-if="currentProblem && currentProblem.callRecordId" type="primary" @click="goCallRecord(currentProblem.callRecordId)">查看所属通话</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { getWhProblemPageAPI, confirmWhProblemInPoolAPI, ignoreWhProblemAPI } from '@/api/wh'

export default {
  data() {
    return {
      loading: false,
      problemList: [],
      total: 0,
      detailVisible: false,
      currentProblem: null,
      queryParams: { keyword: '', priority: '', confirmStatus: '', pageNum: 1, pageSize: 10 }
    }
  },
  created() {
    this.getList()
  },
  methods: {
    openProblemDetail(row) {
      this.currentProblem = row
      this.detailVisible = true
    },
    goCallRecord(recordId) {
      if (!recordId) return
      this.$router.push({ name: 'WhRecord', query: { recordId: String(recordId) } })
    },
    formatDate(t) {
      if (!t) return '-'
      const d = new Date(t)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    isPending(s) {
      return !s || s === 'PENDING' || s === 'CONFIRMED'
    },
    statusText(s) {
      return { PENDING: '待确认', CONFIRMED: '已确认', IN_POOL: '已入池', IGNORED: '已忽略', REJECTED: '已拒绝' }[s] || s || '-'
    },
    statusTag(s) {
      return { PENDING: 'warning', CONFIRMED: 'success', IN_POOL: 'success', IGNORED: 'info', REJECTED: 'info' }[s] || 'info'
    },
    // AI 写入的优先级/意向等级是 LOW/MEDIUM/HIGH，页面统一显示中文
    priorityText(v) {
      const map = { HIGH: '高', MEDIUM: '中', LOW: '低', P0: '高', P1: '中', P2: '低' }
      return map[v] || v || '-'
    },
    levelText(v) {
      const map = { HIGH: '高', MEDIUM: '中', LOW: '低' }
      return map[v] || v || '-'
    },
    priorityClass(v) {
      const map = { HIGH: 'high', MEDIUM: 'medium', LOW: 'low', P0: 'high', P1: 'medium', P2: 'low' }
      return 'prio-' + (map[v] || 'low')
    },
    async getList() {
      this.loading = true
      try {
        const res = await getWhProblemPageAPI(this.queryParams)
        if (res.code === 200) {
          this.problemList = res.data.records || []
          this.total = Number(res.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    handleSearch() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    handleReset() {
      this.queryParams = { keyword: '', priority: '', confirmStatus: '', pageNum: 1, pageSize: this.queryParams.pageSize }
      this.getList()
    },
    handleSizeChange(size) {
      this.queryParams.pageSize = size
      this.queryParams.pageNum = 1
      this.getList()
    },
    handlePageChange(page) {
      this.queryParams.pageNum = page
      this.getList()
    },
    handleIntoPool(row) {
      this.$confirm(`确认将「${row.content}」转入研发需求池？`, '确认入池', {
        confirmButtonText: '确认入池',
        cancelButtonText: '取消',
        type: 'info'
      })
        .then(async () => {
          const res = await confirmWhProblemInPoolAPI({ id: row.id })
          if (res.code === 200) {
            if (res.data && res.data.already) {
              this.$message.info('该问题已在需求池中')
            } else {
              this.$message.success('已入池，需求编号 ' + (res.data.reqNo || ''))
            }
            this.getList()
          } else {
            this.$message.error(res.msg || '入池失败')
          }
        })
        .catch(() => {})
    },
    handleIgnore(row) {
      this.$confirm('忽略后该问题不再进入需求池，确认忽略？', '忽略问题', {
        confirmButtonText: '确认忽略',
        cancelButtonText: '取消',
        type: 'warning'
      })
        .then(async () => {
          const res = await ignoreWhProblemAPI({ id: row.id })
          if (res.code === 200) {
            this.$message.success('已忽略')
            this.getList()
          } else {
            this.$message.error(res.msg || '操作失败')
          }
        })
        .catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.prio {
  font-size: 12px;
  font-weight: 600;

  &.prio-high { color: #b42318; }
  &.prio-medium { color: #875100; }
  &.prio-low { color: #4f5665; }
}
.done-text { color: #667085; font-size: 12px; }
.sub-text { color: #667085; font-size: 12px; }
.problem-link { font-size: 13px; }
.call-no { white-space: nowrap; }
.problem-detail {
  .pd-row {
    display: flex;
    gap: 12px;
    padding: 6px 0;
    font-size: 13px;
    line-height: 20px;
  }

  .pd-label {
    flex: 0 0 76px;
    color: #667085;
  }

  .pd-value {
    flex: 1;
    min-width: 0;
    color: #1d2939;
    word-break: break-all;
  }

  .pd-grid {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 0 16px;
  }
}
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
@import "../wh-ui.scss";
</style>
