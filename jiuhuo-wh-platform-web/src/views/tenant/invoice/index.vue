<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>账单</h2>
        <p>按账期查看期初余额、充值、消费、调整与期末余额；账单由平台出账后生效</p>
      </div>
      <el-button type="primary" @click="openApply()">申请开票</el-button>
    </div>

    <!-- 余额卡：余额 / 可用 / 欠费 / 未出账 / 本期充值 / 预测期末 -->
    <div class="account-cards" v-loading="accountLoading">
      <div class="acc-card">
        <span class="acc-label">账户余额</span>
        <span class="acc-value">¥{{ money(account.balance) }}</span>
      </div>
      <div class="acc-card">
        <span class="acc-label">可用额度（含信用）</span>
        <span class="acc-value">¥{{ money(account.available) }}</span>
      </div>
      <div class="acc-card" :class="{ danger: Number(account.arrearsAmount || 0) > 0 }">
        <span class="acc-label">欠费</span>
        <span class="acc-value">¥{{ money(account.arrearsAmount) }}</span>
      </div>
      <div class="acc-card">
        <span class="acc-label">本期已用（未出账）</span>
        <span class="acc-value">¥{{ money(account.unbilledAmount) }}</span>
      </div>
      <div class="acc-card">
        <span class="acc-label">本期充值</span>
        <span class="acc-value">¥{{ money(account.periodRecharge) }}</span>
      </div>
      <div class="acc-card">
        <span class="acc-label">预测期末余额</span>
        <span class="acc-value">¥{{ money(account.estimateEndBalance) }}</span>
        <span class="acc-note">{{ account.estimateNote || '' }}</span>
      </div>
    </div>

    <el-tabs v-model="activeTab">
      <el-tab-pane label="账单" name="bill">
        <div class="toolbar">
          <el-date-picker
            v-model="query.period"
            type="month"
            placeholder="选择账期月份"
            value-format="YYYY-MM"
            style="width: 180px"
          />
          <el-select v-model="query.status" placeholder="账单状态" clearable style="width: 130px">
            <el-option label="待支付" value="UNPAID" />
            <el-option label="已支付" value="PAID" />
            <el-option label="已作废" value="VOID" />
          </el-select>
          <el-button type="primary" v-perm="'btn.tenant.invoice.search'" @click="handleSearch">查询</el-button>
          <el-button v-perm="'btn.tenant.invoice.reset'" @click="handleReset">重置</el-button>
        </div>

        <div class="bill-tip">
          同一账期按组织分别出账，可能出现多张账单；可开票金额 ¥{{ money(invoiceable) }}（赠送金额不可开票）。
        </div>

        <el-table v-loading="loading" :data="rows" border>
          <el-table-column prop="period" label="账期" width="88" />
          <el-table-column prop="billNo" label="账单号" min-width="150">
            <template #default="{ row }">{{ row.billNo || '—' }}</template>
          </el-table-column>
          <el-table-column prop="orgName" label="组织" min-width="110">
            <template #default="{ row }">{{ row.orgName || '本企业' }}</template>
          </el-table-column>
          <el-table-column label="期初余额" width="104" align="right">
            <template #default="{ row }">¥{{ money(row.periodStartBalance) }}</template>
          </el-table-column>
          <el-table-column label="充值" width="96" align="right">
            <template #default="{ row }">¥{{ money(row.rechargeAmount) }}</template>
          </el-table-column>
          <el-table-column label="本期消费" width="104" align="right">
            <template #default="{ row }">¥{{ money(row.consumeAmount) }}</template>
          </el-table-column>
          <el-table-column label="调整" width="90" align="right">
            <template #default="{ row }">¥{{ money(row.adjustAmount) }}</template>
          </el-table-column>
          <el-table-column label="期末余额" width="104" align="right">
            <template #default="{ row }">¥{{ money(row.periodEndBalance) }}</template>
          </el-table-column>
          <el-table-column label="已开票" width="96" align="right">
            <template #default="{ row }">¥{{ money(row.invoiceAmount) }}</template>
          </el-table-column>
          <el-table-column label="通话/分钟" width="104" align="center">
            <template #default="{ row }">{{ row.totalCalls || 0 }} / {{ row.totalMinutes || 0 }}</template>
          </el-table-column>
          <el-table-column label="账单金额" width="104" align="right">
            <template #default="{ row }"><b class="amount">¥{{ money(row.totalAmount) }}</b></template>
          </el-table-column>
          <el-table-column label="应付日" width="108">
            <template #default="{ row }">{{ formatDay(row.dueDate) }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="104">
            <template #default="{ row }">
              <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
              <div v-if="isZeroUnpaid(row)" class="zero-tip">0 元无需支付</div>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="196" align="center" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="showDetail(row)">详情</el-button>
              <el-button v-if="row.status !== 'VOID' && Number(row.totalAmount || 0) > 0" link type="success"
                @click="openApply(row)">开票</el-button>
              <el-button v-if="row.status === 'UNPAID' && Number(row.totalAmount || 0) > 0" link type="warning"
                @click="pay(row)">确认已付</el-button>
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
      </el-tab-pane>

      <el-tab-pane label="资金流水" name="flow">
        <div class="bill-tip">余额唯一权威来源为资金流水；任何余额变更都会对应一条流水。</div>
        <el-table v-loading="flowLoading" :data="flowRows" border>
          <el-table-column prop="createTime" label="时间" width="160">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
          <el-table-column prop="flowType" label="类型" width="110">
            <template #default="{ row }">{{ flowTypeText(row.flowType) }}</template>
          </el-table-column>
          <el-table-column label="发生额" width="110" align="right">
            <template #default="{ row }">
              <span :class="row.direction > 0 ? 'in' : 'out'">
                {{ row.direction > 0 ? '+' : '-' }}¥{{ money(row.amount) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="变动前" width="110" align="right">
            <template #default="{ row }">¥{{ money(row.balanceBefore) }}</template>
          </el-table-column>
          <el-table-column label="变动后" width="110" align="right">
            <template #default="{ row }">¥{{ money(row.balanceAfter) }}</template>
          </el-table-column>
          <el-table-column prop="bizNo" label="关联单号" min-width="160" />
          <el-table-column prop="period" label="账期" width="90" />
          <el-table-column prop="remark" label="备注" min-width="180" />
        </el-table>
        <div class="pager">
          <el-pagination
            v-if="Number(flowTotal) > 0"
            background
            :current-page="flowQuery.pageNum"
            :page-size="flowQuery.pageSize"
            :total="Number(flowTotal) || 0"
            layout="total, prev, pager, next"
            @current-change="handleFlowPageChange"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="开票记录" name="apply">
        <div class="bill-tip">可开票金额 ¥{{ money(invoiceable) }}；同一账单不能重复申请，撤销仅限「已申请」状态。</div>
        <el-table v-loading="applyLoading" :data="applyRows" border>
          <el-table-column prop="applyNo" label="申请单号" min-width="170" />
          <el-table-column prop="period" label="账期" width="90" />
          <el-table-column label="金额" width="110" align="right">
            <template #default="{ row }">¥{{ money(row.amount) }}</template>
          </el-table-column>
          <el-table-column prop="invoiceType" label="类型" width="110">
            <template #default="{ row }">{{ invoiceTypeText(row.invoiceType) }}</template>
          </el-table-column>
          <el-table-column prop="title" label="抬头" min-width="180" />
          <el-table-column prop="invoiceNo" label="发票号码" min-width="130">
            <template #default="{ row }">{{ row.invoiceNo || '—' }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="applyStatusType(row.status)">{{ applyStatusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="rejectReason" label="驳回原因" min-width="150">
            <template #default="{ row }">{{ row.rejectReason || '—' }}</template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="160">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" align="center">
            <template #default="{ row }">
              <el-button v-if="row.status === 'APPLIED'" link type="danger" @click="cancelApply(row)">撤销</el-button>
              <span v-else class="sub-text">—</span>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 账单详情 -->
    <el-dialog v-model="detailVisible" title="账单详情" width="min(760px, 94vw)">
      <div v-if="detail">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="账单号">{{ detail.billNo || '—' }}</el-descriptions-item>
          <el-descriptions-item label="账期">{{ detail.period }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ statusText(detail.status) }}</el-descriptions-item>
          <el-descriptions-item label="期初余额">¥{{ money(detail.periodStartBalance) }}</el-descriptions-item>
          <el-descriptions-item label="本期充值">¥{{ money(detail.rechargeAmount) }}</el-descriptions-item>
          <el-descriptions-item label="本期消费">¥{{ money(detail.consumeAmount) }}</el-descriptions-item>
          <el-descriptions-item label="本期调整">¥{{ money(detail.adjustAmount) }}</el-descriptions-item>
          <el-descriptions-item label="期末余额">¥{{ money(detail.periodEndBalance) }}</el-descriptions-item>
          <el-descriptions-item label="已开票">¥{{ money(detail.invoiceAmount) }}</el-descriptions-item>
          <el-descriptions-item label="应付日">{{ formatDay(detail.dueDate) }}</el-descriptions-item>
          <el-descriptions-item label="账期范围">{{ formatDay(detail.periodStart) }} ~ {{ formatDay(detail.periodEnd) }}</el-descriptions-item>
          <el-descriptions-item label="账单金额">¥{{ money(detail.totalAmount) }}</el-descriptions-item>
        </el-descriptions>
        <div class="detail-sub">费用项</div>
        <el-table :data="detail.items || []" border size="small">
          <el-table-column prop="desc" label="项目" min-width="200" />
          <el-table-column label="金额" width="120" align="right">
            <template #default="{ row }">¥{{ money(row.amount) }}</template>
          </el-table-column>
        </el-table>
        <div class="detail-foot">可开票金额 ¥{{ money(detail.invoiceableAmount) }}</div>
      </div>
    </el-dialog>

    <!-- 申请开票 -->
    <el-dialog v-model="applyVisible" title="申请开票" width="600px">
      <el-form :model="applyForm" label-width="104px">
        <el-form-item label="开票类型">
          <el-select v-model="applyForm.invoiceType" style="width: 220px">
            <el-option label="电子普通发票" value="ELECTRONIC" />
            <el-option label="增值税专用发票" value="SPECIAL" />
            <el-option label="纸质普通发票" value="NORMAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="抬头类型">
          <el-radio-group v-model="applyForm.titleType">
            <el-radio label="COMPANY">企业</el-radio>
            <el-radio label="PERSONAL">个人</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="发票抬头" required>
          <el-input v-model="applyForm.title" maxlength="200" />
        </el-form-item>
        <el-form-item label="税号">
          <el-input v-model="applyForm.taxNo" maxlength="32" />
        </el-form-item>
        <template v-if="applyForm.invoiceType === 'SPECIAL'">
          <el-form-item label="开户行" required><el-input v-model="applyForm.bankName" /></el-form-item>
          <el-form-item label="银行账号" required><el-input v-model="applyForm.bankAccount" /></el-form-item>
          <el-form-item label="注册地址" required><el-input v-model="applyForm.regAddress" /></el-form-item>
          <el-form-item label="注册电话" required><el-input v-model="applyForm.regPhone" /></el-form-item>
        </template>
        <el-form-item label="接收邮箱">
          <el-input v-model="applyForm.receiveEmail" placeholder="电子发票接收邮箱" />
        </el-form-item>
        <el-form-item label="账期">
          <el-date-picker v-model="applyForm.period" type="month" value-format="YYYY-MM" style="width: 180px" />
        </el-form-item>
        <el-form-item label="开票金额" required>
          <el-input-number v-model="applyForm.amount" :min="0.01" :precision="2" :step="100" style="width: 200px" />
          <span class="form-tip">可开票 ¥{{ money(invoiceable) }}</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="applyVisible = false">取消</el-button>
        <el-button type="primary" :loading="applySubmitting" @click="submitApply">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { getWhTenantInvoicePageAPI } from '@/api/wh'
import {
  getTenantAccountAPI,
  getTenantFlowPageAPI,
  getTenantInvoiceDetailAPI,
  payTenantInvoiceAPI,
  applyTenantInvoiceAPI,
  getTenantInvoiceApplyPageAPI,
  cancelTenantInvoiceApplyAPI
} from '@/api/wh/billing'

export default {
  name: 'WhTenantInvoice',
  data() {
    return {
      activeTab: 'bill',
      loading: false,
      accountLoading: false,
      account: {},
      rows: [],
      total: 0,
      invoiceable: 0,
      query: { period: '', status: '', pageNum: 1, pageSize: 10 },
      detailVisible: false,
      detail: null,
      flowLoading: false,
      flowRows: [],
      flowTotal: 0,
      flowQuery: { pageNum: 1, pageSize: 20 },
      applyLoading: false,
      applyRows: [],
      applyVisible: false,
      applySubmitting: false,
      applyForm: {
        invoiceType: 'ELECTRONIC',
        titleType: 'COMPANY',
        title: '',
        taxNo: '',
        bankName: '',
        bankAccount: '',
        regAddress: '',
        regPhone: '',
        receiveEmail: '',
        period: '',
        amount: 0,
        billIds: []
      }
    }
  },
  watch: {
    activeTab(val) {
      if (val === 'flow' && this.flowRows.length === 0) this.loadFlow()
      if (val === 'apply') this.loadApplies()
    }
  },
  created() {
    this.loadAccount()
    this.loadData()
  },
  methods: {
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    async loadAccount() {
      this.accountLoading = true
      try {
        const res = await getTenantAccountAPI()
        this.account = res && res.code === 200 ? res.data || {} : {}
      } finally {
        this.accountLoading = false
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getWhTenantInvoicePageAPI(this.query)
        if (res.code === 200) {
          this.rows = (res.data && res.data.list) || []
          this.total = (res.data && res.data.total) || 0
          this.invoiceable = (res.data && res.data.invoiceableAmount) || 0
        }
      } finally {
        this.loading = false
      }
    },
    async loadFlow() {
      this.flowLoading = true
      try {
        const res = await getTenantFlowPageAPI(this.flowQuery)
        if (res.code === 200) {
          this.flowRows = (res.data && res.data.list) || []
          this.flowTotal = (res.data && res.data.total) || 0
        }
      } finally {
        this.flowLoading = false
      }
    },
    async loadApplies() {
      this.applyLoading = true
      try {
        const res = await getTenantInvoiceApplyPageAPI({ pageNum: 1, pageSize: 50 })
        if (res.code === 200) {
          this.applyRows = (res.data && res.data.list) || []
          if (res.data && res.data.invoiceableAmount != null) this.invoiceable = res.data.invoiceableAmount
        }
      } finally {
        this.applyLoading = false
      }
    },
    handleSearch() {
      this.query.pageNum = 1
      this.loadData()
    },
    handleReset() {
      this.query = { period: '', status: '', pageNum: 1, pageSize: 10 }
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
    handleFlowPageChange(page) {
      this.flowQuery.pageNum = page
      this.loadFlow()
    },
    async showDetail(row) {
      const res = await getTenantInvoiceDetailAPI(row.id)
      if (res.code === 200) {
        this.detail = res.data
        this.detailVisible = true
      } else {
        this.$message.error(res.msg || '查询失败')
      }
    },
    pay(row) {
      this.$confirm('确认该账单已通过线下/对公转账支付？', '确认支付').then(async () => {
        const res = await payTenantInvoiceAPI(row.id)
        if (res.code === 200) {
          this.$message.success('已确认支付')
          this.loadData()
        } else {
          this.$message.error(res.msg || '操作失败')
        }
      }).catch(() => {})
    },
    openApply(row) {
      const paidAmount = row && row.totalAmount ? Number(row.totalAmount) : 0
      this.applyForm = {
        invoiceType: 'ELECTRONIC',
        titleType: 'COMPANY',
        title: '',
        taxNo: '',
        bankName: '',
        bankAccount: '',
        regAddress: '',
        regPhone: '',
        receiveEmail: '',
        period: row ? row.period : '',
        amount: paidAmount || Math.min(Number(this.invoiceable || 0), 0),
        billIds: row && row.id ? [row.id] : []
      }
      this.applyVisible = true
      this.loadApplies()
    },
    async submitApply() {
      if (!this.applyForm.title) {
        this.$message.warning('请填写发票抬头')
        return
      }
      this.applySubmitting = true
      try {
        const res = await applyTenantInvoiceAPI(this.applyForm)
        if (res.code === 200) {
          this.$message.success('已提交开票申请')
          this.applyVisible = false
          this.loadData()
          this.loadApplies()
        } else {
          this.$message.error(res.msg || '提交失败')
        }
      } finally {
        this.applySubmitting = false
      }
    },
    cancelApply(row) {
      this.$confirm('确认撤销该开票申请？', '撤销').then(async () => {
        const res = await cancelTenantInvoiceApplyAPI(row.id)
        if (res.code === 200) {
          this.$message.success('已撤销')
          this.loadApplies()
        } else {
          this.$message.error(res.msg || '撤销失败')
        }
      }).catch(() => {})
    },
    statusText(s) {
      const map = { UNPAID: '待支付', PAID: '已支付', VOID: '已作废' }
      return map[s] || s || '—'
    },
    statusType(s) {
      const map = { UNPAID: 'warning', PAID: 'success', VOID: 'info' }
      return map[s] || 'info'
    },
    applyStatusText(s) {
      const map = {
        APPLIED: '已申请',
        APPROVED: '已审核',
        ISSUED: '已开票',
        REJECTED: '已驳回',
        CANCELLED: '已撤销'
      }
      return map[s] || s || '—'
    },
    applyStatusType(s) {
      const map = { APPLIED: 'warning', APPROVED: 'primary', ISSUED: 'success', REJECTED: 'danger', CANCELLED: 'info' }
      return map[s] || 'info'
    },
    invoiceTypeText(t) {
      const map = { ELECTRONIC: '电子普票', SPECIAL: '增值税专票', NORMAL: '纸质普票' }
      return map[t] || t || '—'
    },
    flowTypeText(t) {
      const map = {
        RECHARGE: '充值',
        GIFT: '赠送',
        CONSUME: '消费',
        ADJUST: '调整',
        REFUND: '退款',
        ARREARS_PAY: '欠费补缴'
      }
      return map[t] || t || '—'
    },
    isZeroUnpaid(row) {
      return row && row.status === 'UNPAID' && Number(row.totalAmount || 0) === 0
    },
    formatDay(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    },
    formatDate(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    }
  }
}
</script>

<style scoped>
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.page-head { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 12px; }
.page-head h2 { margin: 0 0 4px; font-size: 18px; color: #1d2433; }
.page-head p { margin: 0; font-size: 12px; color: #667085; }
.account-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 10px; margin-bottom: 12px; }
.acc-card { display: flex; flex-direction: column; gap: 4px; padding: 12px; border: 1px solid #eaecf0; border-radius: 8px; background: #fafbfd; }
.acc-card.danger { border-color: #fda29b; background: #fffbfa; }
.acc-label { font-size: 12px; color: #667085; }
.acc-value { font-size: 18px; font-weight: 600; color: #1d2433; }
.acc-note { font-size: 11px; color: #98a2b3; line-height: 14px; }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.tenant-page > .el-table { border: 1px solid #e4e7ec; border-radius: 8px; overflow: hidden; }
.bill-tip { margin-bottom: 12px; padding: 8px 12px; border: 1px dashed #d0d5dd; border-radius: 6px; color: #667085; font-size: 12px; line-height: 18px; }
.zero-tip { margin-top: 2px; color: #667085; font-size: 11px; line-height: 14px; }
.amount { color: #1d2433; }
.in { color: #079455; }
.out { color: #d92d20; }
.sub-text { color: #98a2b3; font-size: 12px; }
.detail-sub { margin: 14px 0 8px; font-size: 13px; font-weight: 600; color: #1d2433; }
.detail-foot { margin-top: 10px; font-size: 12px; color: #667085; }
.form-tip { margin-left: 10px; font-size: 12px; color: #667085; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
</style>
