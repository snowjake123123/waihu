<template>
  <div class="wh-page">
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">受限电话</div>
        <div class="wh-page-desc">号码级拦截台账：客户投诉、监管要求、内部风控命中的号码在此统一登记，拨号前自动校验</div>
      </div>
      <div class="header-actions">
        <div class="strategy-picker">
          <span class="strategy-label">当前策略</span>
          <el-select v-model="strategy" size="small" style="width: 168px" :loading="strategyLoading" @change="handleStrategyChange">
            <el-option label="提醒后可强制拨" value="WARN" />
            <el-option label="直接拦截" value="BLOCK" />
          </el-select>
        </div>
        <el-button type="primary" class="page-action" @click="openDialog()">
          <el-icon><Plus /></el-icon><span>新增受限号码</span>
        </el-button>
      </div>
    </div>

    <div class="search-bar">
      <el-input v-model="queryParams.keyword" placeholder="号码尾号 / 公司 / 联系人 / 原因" clearable style="width: 240px" @keyup.enter="handleSearch" />
      <el-select v-model="queryParams.status" placeholder="状态" clearable style="width: 120px">
        <el-option label="生效中" value="ACTIVE" />
        <el-option label="已解除" value="RELEASED" />
      </el-select>
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="handleReset"><el-icon><Refresh /></el-icon><span>重置</span></el-button>
      <span class="search-spacer"></span>
      <span class="list-summary">共 <b>{{ total }}</b> 条记录</span>
    </div>

    <div class="card-wrap">
      <el-table v-loading="loading" :data="tableData" border stripe style="width: 100%">
        <el-table-column prop="phone" label="号码" width="118" />
        <el-table-column prop="status" label="状态" width="88" align="center">
          <template #default="s">
            <el-tag :type="s.row.status === 'ACTIVE' ? 'danger' : 'info'" size="small">
              {{ s.row.status === 'ACTIVE' ? '生效中' : '已解除' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="companyName" label="关联公司" min-width="170" show-overflow-tooltip>
          <template #default="s">{{ s.row.companyName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" width="88">
          <template #default="s">{{ s.row.contactName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="restrictReason" label="限制原因" min-width="170" show-overflow-tooltip>
          <template #default="s">{{ s.row.restrictReason || '—' }}</template>
        </el-table-column>
        <el-table-column prop="source" label="来源" width="96">
          <template #default="s">{{ sourceText(s.row.source) }}</template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作人" width="88">
          <template #default="s">{{ s.row.operatorName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="effectiveTime" label="生效时间" width="132">
          <template #default="s">{{ formatDate(s.row.effectiveTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right" align="center">
          <template #default="s">
            <el-button v-if="s.row.status === 'ACTIVE'" type="text" size="small" @click="handleRelease(s.row)">解除</el-button>
            <span v-else class="released-note" :title="s.row.releaseRemark || ''">{{ s.row.releaseByName || '—' }} 已解除</span>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <el-pagination
          background
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePage"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <div class="restricted-notice">
      <el-icon class="notice-icon"><InfoFilled /></el-icon>
      <div class="notice-text">
        <b>受限 ≠ 授权。</b>受限电话只拦截号码本身，不代表对某个客户或某项业务整体授权；强制拦截会直接阻断拨号，
        「提醒后可强制拨」需坐席二次确认。解除限制必须填写原因并保留审计记录，涉及谁能解除、是否审批、跨公司共享的口径待业务确认。
      </div>
    </div>

    <!-- 新增 / 编辑受限号码 -->
    <el-dialog :title="form.id ? '编辑受限号码' : '新增受限号码'" v-model="dialogVisible" width="560px" destroy-on-close @closed="clearStuckOverlay">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="受限号码" prop="phone">
          <el-input v-model="form.phone" placeholder="11 位手机号或带区号的固话/400 号码" maxlength="20" />
        </el-form-item>
        <el-form-item label="关联公司">
          <el-input v-model="form.companyName" placeholder="该号码所属公司/档案名称，便于坐席判断" maxlength="100" />
        </el-form-item>
        <el-form-item label="联系人">
          <el-input v-model="form.contactName" placeholder="可不填" maxlength="32" />
        </el-form-item>
        <el-form-item label="限制原因" prop="restrictReason">
          <el-input v-model="form.restrictReason" type="textarea" :rows="2" placeholder="如：客户明确要求不再外呼 / 投诉骚扰 / 监管要求" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="form.source" style="width: 100%">
            <el-option label="手工添加" value="MANUAL" />
            <el-option label="导入命中" value="IMPORT" />
            <el-option label="客户投诉" value="COMPLAINT" />
            <el-option label="客户要求" value="CUSTOMER" />
          </el-select>
        </el-form-item>
        <el-form-item label="生效时间">
          <el-date-picker v-model="form.effectiveTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="默认立即生效" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div>
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitLoading" @click="handleSubmit">确定</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getWhRestrictedPageAPI, saveWhRestrictedAPI, releaseWhRestrictedAPI,
  getWhRestrictedStrategyAPI, saveWhRestrictedStrategyAPI
} from '@/api/wh'

export default {
  data() {
    return {
      loading: false,
      submitLoading: false,
      strategyLoading: false,
      strategy: 'WARN',
      tableData: [],
      total: 0,
      queryParams: { keyword: '', status: '', pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      form: this.emptyForm(),
      rules: {
        phone: [{ required: true, message: '请输入受限号码', trigger: 'blur' }],
        restrictReason: [{ required: true, message: '请填写限制原因，解除时需对照核查', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getList()
    this.loadStrategy()
  },
  methods: {
    emptyForm() {
      return { id: null, phone: '', companyName: '', contactName: '', restrictReason: '', source: 'MANUAL', effectiveTime: '' }
    },
    formatDate(t) {
      if (!t) return '—'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    sourceText(s) {
      return { MANUAL: '手工添加', IMPORT: '导入命中', COMPLAINT: '客户投诉', CUSTOMER: '客户要求' }[s] || '手工添加'
    },
    async getList() {
      this.loading = true
      try {
        const r = await getWhRestrictedPageAPI(this.queryParams)
        if (r.code === 200) {
          this.tableData = r.data.records || []
          this.total = Number(r.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    loadStrategy() {
      this.strategyLoading = true
      getWhRestrictedStrategyAPI()
        .then(r => {
          if (r.code === 200 && r.data) this.strategy = r.data.strategy || 'WARN'
        })
        .catch(() => {})
        .finally(() => { this.strategyLoading = false })
    },
    handleStrategyChange(value) {
      const label = value === 'BLOCK' ? '直接拦截' : '提醒后可强制拨'
      this.$confirm(
        value === 'BLOCK'
          ? '切换为「直接拦截」后，命中受限电话的号码将完全无法外呼，需先解除限制。确认切换？'
          : `切换为「${label}」后，命中受限电话时先提示坐席，确认后可强制拨打。确认切换？`,
        '调整外呼策略',
        { type: 'warning', confirmButtonText: '确认切换', cancelButtonText: '取消' }
      )
        .then(() => saveWhRestrictedStrategyAPI({ strategy: value }))
        .then(r => {
          if (r && r.code === 200) this.$message.success('策略已更新为「' + label + '」')
        })
        .catch(() => { this.loadStrategy() })
    },
    handleSearch() { this.queryParams.pageNum = 1; this.getList() },
    handleReset() {
      this.queryParams = { keyword: '', status: '', pageNum: 1, pageSize: this.queryParams.pageSize }
      this.getList()
    },
    handlePage(p) { this.queryParams.pageNum = p; this.getList() },
    handleSizeChange(size) { this.queryParams.pageSize = size; this.queryParams.pageNum = 1; this.getList() },
    openDialog(row) {
      this.form = row
        ? { id: row.id, phone: row.phone, companyName: row.companyName || '', contactName: row.contactName || '', restrictReason: row.restrictReason || '', source: row.source || 'MANUAL', effectiveTime: row.effectiveTime || '' }
        : this.emptyForm()
      this.dialogVisible = true
    },
    handleSubmit() {
      this.$refs.formRef.validate(valid => {
        if (!valid) return
        this.submitLoading = true
        saveWhRestrictedAPI({ ...this.form })
          .then(r => {
            if (r.code === 200) {
              this.$message.success(this.form.id ? '已保存' : '已加入受限电话名单')
              this.dialogVisible = false
              this.getList()
            }
          })
          .finally(() => { this.submitLoading = false })
      })
    },
    handleRelease(row) {
      this.$prompt(
        `解除后该号码可重新外呼，本次解除会记入审计。请填写解除原因：`,
        `解除受限号码 ${row.phone}`,
        {
          confirmButtonText: '确认解除',
          cancelButtonText: '取消',
          inputPlaceholder: '如：客户回电同意接听 / 原投诉已处理完毕',
          inputValidator: v => (!!v && v.trim().length > 1) || '请填写解除原因（至少 2 个字）'
        }
      )
        .then(({ value }) => releaseWhRestrictedAPI(row.id, { remark: value }))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已解除受限')
            this.getList()
          }
        })
        .catch(() => {})
    },
    // 关闭动画竞态兜底：避免 overlay 卡住导致整页点不动
    clearStuckOverlay() {
      setTimeout(() => {
        document.querySelectorAll('.el-overlay.dialog-fade-leave-from, .el-overlay.dialog-fade-enter-from').forEach(el => {
          if (el.style.display !== 'none') el.style.display = 'none'
        })
      }, 120)
    }
  }
}
</script>

<style lang="scss" scoped>
.search-spacer { flex: 1; }
.list-summary { color: var(--wh-text-secondary); font-size: 12px; b { color: var(--wh-text); font-weight: 600; } }
.header-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-left: auto; }
.strategy-picker {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 12px;
  border: 1px solid var(--wh-border-light);
  border-radius: var(--wh-radius-pill);
  background: var(--wh-surface-subtle);
  .strategy-label { color: var(--wh-text-secondary); font-size: 12px; white-space: nowrap; }
}
/* 表格横向滚动交给 el-table 自己处理，外层不要再套滚动容器，否则 fixed 列会失效 */
.card-wrap { overflow: hidden !important; }
.table-footer { display: flex; justify-content: flex-end; padding-top: 12px; }
.released-note { color: var(--wh-text-tertiary); font-size: 12px; }

.restricted-notice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-top: 14px;
  padding: 12px 16px;
  border: 1px solid rgba(var(--wh-brand-rgb), 0.14);
  border-radius: var(--wh-radius);
  background: var(--wh-brand-soft);
  color: var(--wh-brand-dark);
  font-size: 12px;
  line-height: 20px;

  .notice-icon { margin-top: 2px; flex: 0 0 auto; font-size: 15px; }
  .notice-text b { font-weight: 650; }
}
@media (max-width: 768px) {
  .search-spacer { display: none; }
  .table-footer { justify-content: flex-start; }
  .header-actions { width: 100%; }
}
@import "../wh-ui.scss";
</style>
