<template>
  <div v-loading="loading" class="inv-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">账单</h2>
      <el-button type="primary" v-perm="'btn.platform.invoice.generate'" @click="openGenerate"><el-icon><Plus /></el-icon><span>生成账单</span></el-button>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="220px" @change="search" />
      <el-input v-model="query.period" placeholder="账期 yyyy-MM" clearable style="width: 150px" @keyup.enter="search" />
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 140px" @change="search">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <div class="toolbar-gap"></div>
      <el-button v-perm="'btn.platform.invoice.apply'" @click="openApplyManage">开票申请</el-button>
      <el-button v-perm="'btn.platform.reconcile.run'" @click="openReconcile">对账</el-button>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column prop="period" label="账期" width="88" />
      <el-table-column prop="billNo" label="账单号" min-width="150">
        <template #default="{ row }">{{ row.billNo || '—' }}</template>
      </el-table-column>
      <el-table-column label="租户" min-width="136">
        <template #default="{ row }">{{ tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="组织" width="104">
        <template #default="{ row }">{{ orgText(row.orgId, row.orgName) }}</template>
      </el-table-column>
      <el-table-column label="期初余额" width="100" align="right">
        <template #default="{ row }">{{ money(row.periodStartBalance) }}</template>
      </el-table-column>
      <el-table-column label="充值" width="96" align="right">
        <template #default="{ row }">{{ money(row.rechargeAmount) }}</template>
      </el-table-column>
      <el-table-column label="本期消费" width="100" align="right">
        <template #default="{ row }">{{ money(row.consumeAmount) }}</template>
      </el-table-column>
      <el-table-column label="调整" width="86" align="right">
        <template #default="{ row }">{{ money(row.adjustAmount) }}</template>
      </el-table-column>
      <el-table-column label="期末余额" width="100" align="right">
        <template #default="{ row }">{{ money(row.periodEndBalance) }}</template>
      </el-table-column>
      <el-table-column label="已开票" width="96" align="right">
        <template #default="{ row }">{{ money(row.invoiceAmount) }}</template>
      </el-table-column>
      <el-table-column label="账单总额" width="104" align="right">
        <template #default="{ row }"><b class="amount">{{ money(row.totalAmount) }}</b></template>
      </el-table-column>
      <el-table-column label="线路成本" width="96" align="right">
        <template #default="{ row }">{{ money(row.totalLineCost) }}</template>
      </el-table-column>
      <el-table-column label="毛利" width="96" align="right">
        <template #default="{ row }"><span class="profit">{{ money(row.grossProfit) }}</span></template>
      </el-table-column>
      <el-table-column label="应付日" width="102">
        <template #default="{ row }">{{ day(row.dueDate) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.status)" effect="light">{{ statusLabel(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="totalCalls" label="通话次数" width="88" align="right" />
      <el-table-column prop="totalMinutes" label="分钟数" width="80" align="right" />
      <el-table-column prop="seatCount" label="坐席数" width="80" align="right" />
      <el-table-column label="分钟费" width="96" align="right">
        <template #default="{ row }">
          <el-tooltip :content="'坐席费 ' + money(row.seatAmount) + ' · 包月费 ' + money(row.monthlyAmount)" placement="top">
            <span class="fee">{{ money(row.minuteAmount) }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" align="center" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" v-perm="'btn.platform.invoice.snapshot'" @click="showSnapshot(row)">规则快照</el-button>
          <el-button v-if="row.status === 'UNPAID'" link type="success" v-perm="'btn.platform.invoice.pay'" @click="pay(row)">确认收款</el-button>
          <el-button v-if="row.status !== 'PAID' && row.status !== 'VOID'" link type="warning" v-perm="'btn.platform.invoice.recalc'" @click="recalculate(row)">重算</el-button>
          <el-button v-if="row.status !== 'PAID' && row.status !== 'VOID'" link type="danger" v-perm="'btn.platform.invoice.void'" @click="voidBill(row)">作废</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无账单</div></template>
    </el-table>

    <div class="pager">
      <el-pagination background
        v-if="Number(total) > 0"
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="genVisible" title="生成账单" width="520px">
      <el-form :model="gen" label-width="96px">
        <el-form-item label="租户">
          <wh-tenant-select v-model="gen.tenantId" placeholder="默认当前登录租户" width="300px" />
        </el-form-item>
        <el-form-item label="组织">
          <wh-org-select v-model="gen.orgId" :tenant-id="gen.tenantId" width="300px" @change="onOrgChange" />
        </el-form-item>
        <el-form-item label="账期">
          <el-date-picker v-model="gen.period" type="month" value-format="YYYY-MM" placeholder="选择账期" style="width: 180px" />
        </el-form-item>
        <el-form-item label="试算">
          <el-checkbox v-model="gen.dryRun">只试算不生成账单（校验用量与勾稽）</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="genVisible = false">取消</el-button>
        <el-button type="primary" :loading="running" @click="doGenerate">生成</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="snapshotVisible" title="出账规则快照" width="560px">
      <pre class="snapshot">{{ snapshotText }}</pre>
    </el-dialog>

    <!-- 开票申请管理 -->
    <el-dialog v-model="applyVisible" title="开票申请管理" width="min(1080px, 96vw)" top="5vh">
      <el-table :data="applyList" border size="small" v-loading="applyLoading">
        <el-table-column prop="applyNo" label="申请单号" min-width="164" />
        <el-table-column label="租户" min-width="136">
          <template #default="{ row }">{{ tenantLabel(row.tenantId) }}</template>
        </el-table-column>
        <el-table-column prop="period" label="账期" width="86" />
        <el-table-column label="金额" width="100" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
        <el-table-column prop="invoiceType" label="类型" width="100">
          <template #default="{ row }">{{ invoiceTypeText(row.invoiceType) }}</template>
        </el-table-column>
        <el-table-column prop="title" label="抬头" min-width="170" />
        <el-table-column prop="status" label="状态" width="96">
          <template #default="{ row }">
            <el-tag size="small" :type="applyStatusType(row.status)">{{ applyStatusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="invoiceNo" label="发票号" min-width="120">
          <template #default="{ row }">{{ row.invoiceNo || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="190" align="center">
          <template #default="{ row }">
            <template v-if="row.status === 'APPLIED'">
              <el-button link type="success" @click="auditApply(row, true)">通过</el-button>
              <el-button link type="danger" @click="auditApply(row, false)">驳回</el-button>
            </template>
            <el-button v-if="row.status === 'APPLIED' || row.status === 'APPROVED'" link type="primary"
              @click="issueApply(row)">登记开票</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 对账 -->
    <el-dialog v-model="reconcileVisible" title="资金与账单对账" width="min(920px, 96vw)" top="6vh">
      <div class="reconcile-bar">
        <el-input v-model="reconcilePeriod" placeholder="账期 yyyy-MM，空=本月" style="width: 180px" />
        <el-button type="primary" :loading="reconcileRunning" @click="runReconcile">开始对账</el-button>
        <span v-if="reconcileResult" class="reconcile-summary">
          对账号 {{ reconcileResult.reconcileNo }} · 租户 {{ reconcileResult.tenants }} · 差异 {{ reconcileResult.diffCount }} 笔
        </span>
      </div>
      <el-table :data="reconcileRows" border size="small" v-loading="reconcileLoading">
        <el-table-column prop="dimension" label="维度" width="130" />
        <el-table-column prop="tenants" label="租户数" width="80" align="right" />
        <el-table-column prop="diffCount" label="差异笔数" width="90" align="right" />
        <el-table-column label="差异金额" width="110" align="right">
          <template #default="{ row }">{{ money(row.diffAmount) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="结果" width="90" />
        <el-table-column prop="createTime" label="对账时间" min-width="150">
          <template #default="{ row }">{{ row.createTime }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90">
          <template #default="{ row }">
            <el-button link type="primary" @click="showReconcileDetail(row)">差异明细</el-button>
          </template>
        </el-table-column>
      </el-table>
      <pre v-if="reconcileDetailText" class="snapshot">{{ reconcileDetailText }}</pre>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformInvoicePageAPI,
  generatePlatformInvoiceAPI,
  payPlatformInvoiceAPI,
  getPlatformOptionsAPI
} from '@/api/wh/platform'
import {
  recalculatePlatformInvoiceAPI,
  voidPlatformInvoiceAPI,
  getPlatformInvoiceApplyPageAPI,
  auditPlatformInvoiceApplyAPI,
  issuePlatformInvoiceApplyAPI,
  runPlatformReconcileAPI,
  getPlatformReconcilePageAPI,
  getPlatformReconcileDetailAPI
} from '@/api/wh/billing'
import { tenantLabel, orgText } from '@/utils/wh-dict'

export default {
  name: 'PlatformInvoicePanel',
  data() {
    return {
      loading: false,
      running: false,
      list: [],
      total: 0,
      statuses: [],
      query: { tenantId: '', period: '', status: '', pageNum: 1, pageSize: 10 },
      genVisible: false,
      gen: { tenantId: '', orgId: '0', orgName: '', period: '', dryRun: false },
      snapshotVisible: false,
      snapshotText: '',
      applyVisible: false,
      applyList: [],
      applyLoading: false,
      reconcileVisible: false,
      reconcilePeriod: '',
      reconcileRunning: false,
      reconcileLoading: false,
      reconcileResult: null,
      reconcileRows: [],
      reconcileDetailText: ''
    }
  },
  created() {
    this.loadOptions()
    this.loadData()
  },
  methods: {
    tenantLabel,
    orgText,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    day(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`
    },
    statusLabel(s) {
      const map = { UNPAID: '待收款', PAID: '已收款', VOID: '已作废' }
      return map[s] || s
    },
    statusType(s) {
      const map = { UNPAID: 'warning', PAID: 'success', VOID: 'info' }
      return map[s] || 'info'
    },
    async loadOptions() {
      const res = await getPlatformOptionsAPI()
      if (res.code === 200) {
        this.statuses = res.data.invoiceStatus || []
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformInvoicePageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.records) || []
          this.total = (res.data && res.data.total) || 0
        } else {
          this.$message.error(res.message || '查询失败')
        }
      } finally {
        this.loading = false
      }
    },
    search() {
      this.query.pageNum = 1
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
    openGenerate() {
      this.gen = { tenantId: this.query.tenantId || '', orgId: '0', orgName: '', period: this.query.period || '', dryRun: false }
      this.genVisible = true
    },
    onOrgChange(val, org) {
      this.gen.orgName = org ? org.orgName : ''
    },
    async doGenerate() {
      this.running = true
      try {
        const res = await generatePlatformInvoiceAPI(this.gen)
        if (res.code === 200) {
          if (this.gen.dryRun) {
            const d = res.data || {}
            this.$alert(
              '用量 ' + (d.usageCount || 0) + ' 条，合计 ¥' + this.money(d.usageAmount) + '，勾稽校验通过',
              '试算结果',
              { type: 'success' }
            )
          } else {
            this.$message.success('账单已生成')
            this.genVisible = false
            this.loadData()
          }
        } else {
          this.$message.error(res.msg || res.message || '生成失败')
        }
      } finally {
        this.running = false
      }
    },
    async recalculate(row) {
      try {
        await this.$confirm('按最新用量重算账单「' + (row.billNo || row.period) + '」？', '重算账单', { type: 'warning' })
      } catch (e) {
        return
      }
      const res = await recalculatePlatformInvoiceAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已重算')
        this.loadData()
      } else {
        this.$message.error(res.msg || res.message || '重算失败')
      }
    },
    async voidBill(row) {
      try {
        await this.$confirm('作废后不可恢复，确认作废账单「' + (row.billNo || row.period) + '」？', '作废账单', { type: 'warning' })
      } catch (e) {
        return
      }
      const res = await voidPlatformInvoiceAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已作废')
        this.loadData()
      } else {
        this.$message.error(res.msg || res.message || '作废失败')
      }
    },
    async openApplyManage() {
      this.applyVisible = true
      this.loadApplies()
    },
    async loadApplies() {
      this.applyLoading = true
      try {
        const res = await getPlatformInvoiceApplyPageAPI({ pageNum: 1, pageSize: 100 })
        if (res.code === 200) {
          this.applyList = (res.data && res.data.list) || []
        }
      } finally {
        this.applyLoading = false
      }
    },
    async auditApply(row, approve) {
      let rejectReason = ''
      if (!approve) {
        try {
          const { value } = await this.$prompt('请填写驳回原因', '驳回开票申请', {
            inputPattern: /\S+/,
            inputErrorMessage: '驳回原因不能为空'
          })
          rejectReason = value
        } catch (e) {
          return
        }
      }
      const res = await auditPlatformInvoiceApplyAPI({ id: row.id, approve, rejectReason })
      if (res.code === 200) {
        this.$message.success(approve ? '已通过' : '已驳回')
        this.loadApplies()
      } else {
        this.$message.error(res.msg || '操作失败')
      }
    },
    async issueApply(row) {
      let invoiceNo = ''
      try {
        const { value } = await this.$prompt('请输入发票号码', '登记开票', {
          inputPattern: /\S+/,
          inputErrorMessage: '发票号码不能为空'
        })
        invoiceNo = value
      } catch (e) {
        return
      }
      const res = await issuePlatformInvoiceApplyAPI({ id: row.id, invoiceNo })
      if (res.code === 200) {
        this.$message.success('已登记开票')
        this.loadApplies()
        this.loadData()
      } else {
        this.$message.error(res.msg || '登记失败')
      }
    },
    openReconcile() {
      this.reconcileVisible = true
      this.reconcilePeriod = this.query.period || ''
      this.reconcileResult = null
      this.reconcileDetailText = ''
      this.loadReconcileRows()
    },
    async runReconcile() {
      this.reconcileRunning = true
      try {
        const res = await runPlatformReconcileAPI({ period: this.reconcilePeriod || null })
        if (res.code === 200) {
          this.reconcileResult = res.data
          this.reconcileDetailText = JSON.stringify(res.data.details || {}, null, 2)
          this.$message.success(res.data.diffCount === 0 ? '对账通过，无差异' : '对账完成，发现差异')
          this.loadReconcileRows()
        } else {
          this.$message.error(res.msg || '对账失败')
        }
      } finally {
        this.reconcileRunning = false
      }
    },
    async loadReconcileRows() {
      this.reconcileLoading = true
      try {
        const res = await getPlatformReconcilePageAPI({ period: this.reconcilePeriod || null, pageNum: 1, pageSize: 20 })
        if (res.code === 200) {
          this.reconcileRows = (res.data && res.data.list) || []
        }
      } finally {
        this.reconcileLoading = false
      }
    },
    async showReconcileDetail(row) {
      const res = await getPlatformReconcileDetailAPI(row.id)
      if (res.code === 200 && res.data) {
        let text = res.data.detailJson || '[]'
        try {
          text = JSON.stringify(JSON.parse(text), null, 2)
        } catch (e) {
          // 非 JSON 原样展示
        }
        this.reconcileDetailText = text
      }
    },
    invoiceTypeText(t) {
      const map = { ELECTRONIC: '电子普票', SPECIAL: '增值税专票', NORMAL: '纸质普票' }
      return map[t] || t || '—'
    },
    applyStatusText(s) {
      const map = { APPLIED: '已申请', APPROVED: '已审核', ISSUED: '已开票', REJECTED: '已驳回', CANCELLED: '已撤销' }
      return map[s] || s || '—'
    },
    applyStatusType(s) {
      const map = { APPLIED: 'warning', APPROVED: 'primary', ISSUED: 'success', REJECTED: 'danger', CANCELLED: 'info' }
      return map[s] || 'info'
    },
    async pay(row) {
      try {
        await this.$confirm(
          '确认「' + tenantLabel(row.tenantId) + ' · ' + row.period + '」账单已收款 ' + this.money(row.totalAmount) + ' 元？',
          '确认收款',
          { type: 'warning' }
        )
      } catch (e) {
        return
      }
      const res = await payPlatformInvoiceAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已标记为已收款')
        this.loadData()
      } else {
        this.$message.error(res.message || '操作失败')
      }
    },
    showSnapshot(row) {
      let text = row.ruleSnapshot || '无快照'
      try {
        text = JSON.stringify(JSON.parse(text), null, 2)
      } catch (e) {
        // 非 JSON 时原样展示
      }
      this.snapshotText = text
      this.snapshotVisible = true
    }
  }
}
</script>

<style scoped>
.inv-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.amount { color: #875100; }
.profit { color: #079455; font-weight: 600; }
.reconcile-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
.reconcile-summary { font-size: 12px; color: #667085; }
.snapshot { max-height: 420px; margin: 0; padding: 12px; border: 1px solid #e4e7ec; border-radius: 6px; background: #f8f9fb; font-size: 12px; line-height: 20px; white-space: pre-wrap; overflow-wrap: anywhere; overflow: auto; }
</style>

