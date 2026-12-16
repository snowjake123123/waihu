<template>
  <div v-loading="loading" class="recharge-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">充值管理</h2>
      <el-button type="primary" v-perm="'btn.platform.recharge.save'" @click="openCreate">
        <el-icon><Plus /></el-icon><span>登记充值</span>
      </el-button>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="220px" @change="search" />
      <el-select v-model="query.payStatus" placeholder="全部状态" clearable style="width: 140px" @change="search">
        <el-option label="待确认" value="UNPAID" />
        <el-option label="已到账" value="PAID" />
        <el-option label="已失败" value="FAILED" />
        <el-option label="已退款" value="REFUND" />
      </el-select>
      <el-select v-model="query.channel" placeholder="全部渠道" clearable style="width: 140px" @change="search">
        <el-option label="银行转账" value="BANK" />
        <el-option label="支付宝" value="ALIPAY" />
        <el-option label="微信" value="WECHAT" />
        <el-option label="线下" value="OFFLINE" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <div class="tip">
      充值确认到账是幂等操作：同一支付单号只上账一次；赠送金额单独记流水且不计入可开票金额。
    </div>

    <el-table :data="list" border stripe>
      <el-table-column prop="rechargeNo" label="充值单号" min-width="170" />
      <el-table-column label="租户" min-width="140">
        <template #default="{ row }">{{ row.tenantName || tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="充值金额" width="108" align="right">
        <template #default="{ row }"><b class="amount">{{ money(row.amount) }}</b></template>
      </el-table-column>
      <el-table-column label="赠送" width="96" align="right">
        <template #default="{ row }">{{ money(row.giftAmount) }}</template>
      </el-table-column>
      <el-table-column prop="channel" label="渠道" width="90">
        <template #default="{ row }">{{ channelText(row.channel) }}</template>
      </el-table-column>
      <el-table-column prop="payStatus" label="状态" width="92" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.payStatus)" effect="light">{{ statusText(row.payStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="变动前/后" width="170" align="right">
        <template #default="{ row }">{{ money(row.balanceBefore) }} → {{ money(row.balanceAfter) }}</template>
      </el-table-column>
      <el-table-column prop="orderNo" label="支付单号" min-width="150" />
      <el-table-column prop="payTime" label="到账时间" width="160">
        <template #default="{ row }">{{ formatDate(row.payTime) }}</template>
      </el-table-column>
      <el-table-column prop="operatorName" label="操作人" width="100" />
      <el-table-column label="操作" width="190" align="center" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.payStatus === 'UNPAID'" link type="success" v-perm="'btn.platform.recharge.confirm'"
            @click="openConfirm(row)">确认到账</el-button>
          <el-button v-if="row.payStatus === 'UNPAID'" link type="danger" v-perm="'btn.platform.recharge.cancel'"
            @click="cancel(row)">撤销</el-button>
          <el-button v-if="row.payStatus === 'PAID'" link type="warning" v-perm="'btn.platform.recharge.refund'"
            @click="refund(row)">退款</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无充值记录</div></template>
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

    <!-- 登记充值 -->
    <el-dialog v-model="createVisible" title="登记充值" width="520px">
      <el-form :model="form" label-width="104px">
        <el-form-item label="租户" required>
          <wh-tenant-select v-model="form.tenantId" placeholder="选择充值租户" width="280px" />
        </el-form-item>
        <el-form-item label="充值金额" required>
          <el-input-number v-model="form.amount" :min="0.01" :precision="2" :step="1000" style="width: 180px" />
        </el-form-item>
        <el-form-item label="赠送金额">
          <el-input-number v-model="form.giftAmount" :min="0" :precision="2" :step="100" style="width: 180px" />
        </el-form-item>
        <el-form-item label="支付单号" required>
          <el-input v-model="form.orderNo" placeholder="银行流水号/第三方支付单号，用于幂等" maxlength="64" />
        </el-form-item>
        <el-form-item label="渠道">
          <el-select v-model="form.channel" style="width: 180px">
            <el-option label="银行转账" value="BANK" />
            <el-option label="支付宝" value="ALIPAY" />
            <el-option label="微信" value="WECHAT" />
            <el-option label="线下" value="OFFLINE" />
          </el-select>
        </el-form-item>
        <el-form-item label="回单附件">
          <el-input v-model="form.voucherUrl" placeholder="回单/凭证链接，可空" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">登记</el-button>
      </template>
    </el-dialog>

    <!-- 确认到账 -->
    <el-dialog v-model="confirmVisible" title="确认到账" width="480px">
      <div class="confirm-tip">
        确认后立即上账，写入充值流水与（如有）赠送流水；同一支付单号重复确认不会重复上账。
      </div>
      <el-form :model="confirmForm" label-width="100px">
        <el-form-item label="到账时间">
          <el-date-picker v-model="confirmForm.payTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss"
            placeholder="默认当前时间" style="width: 230px" />
        </el-form-item>
        <el-form-item label="渠道交易号">
          <el-input v-model="confirmForm.transactionNo" maxlength="64" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="confirmVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitConfirm">确认到账</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformRechargePageAPI,
  savePlatformRechargeAPI,
  confirmPlatformRechargeAPI,
  cancelPlatformRechargeAPI,
  refundPlatformRechargeAPI
} from '@/api/wh/billing'
import { tenantLabel } from '@/utils/wh-dict'

export default {
  name: 'PlatformRechargePanel',
  data() {
    return {
      loading: false,
      submitting: false,
      list: [],
      total: 0,
      query: { tenantId: '', payStatus: '', channel: '', pageNum: 1, pageSize: 20 },
      createVisible: false,
      form: { tenantId: '', amount: 0, giftAmount: 0, orderNo: '', channel: 'BANK', voucherUrl: '', remark: '' },
      confirmVisible: false,
      confirmForm: { id: null, payTime: '', transactionNo: '' }
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    tenantLabel,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    channelText(c) {
      const map = { BANK: '银行', ALIPAY: '支付宝', WECHAT: '微信', OFFLINE: '线下' }
      return map[c] || c || '—'
    },
    statusText(s) {
      const map = { UNPAID: '待确认', PAID: '已到账', FAILED: '已失败', REFUND: '已退款' }
      return map[s] || s || '—'
    },
    statusType(s) {
      const map = { UNPAID: 'warning', PAID: 'success', FAILED: 'danger', REFUND: 'info' }
      return map[s] || 'info'
    },
    formatDate(v) {
      if (!v) return '—'
      const d = new Date(v)
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformRechargePageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.list) || []
          this.total = (res.data && res.data.total) || 0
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
    openCreate() {
      this.form = { tenantId: '', amount: 0, giftAmount: 0, orderNo: '', channel: 'BANK', voucherUrl: '', remark: '' }
      this.createVisible = true
    },
    async submit() {
      if (!this.form.tenantId) {
        this.$message.warning('请选择充值租户')
        return
      }
      if (!this.form.orderNo) {
        this.$message.warning('请填写支付单号（幂等键）')
        return
      }
      this.submitting = true
      try {
        const res = await savePlatformRechargeAPI(this.form)
        if (res.code === 200) {
          this.$message.success('已登记，待确认到账')
          this.createVisible = false
          this.loadData()
        } else {
          this.$message.error(res.msg || '登记失败')
        }
      } finally {
        this.submitting = false
      }
    },
    openConfirm(row) {
      this.confirmForm = { id: row.id, payTime: '', transactionNo: '' }
      this.confirmVisible = true
    },
    async submitConfirm() {
      this.submitting = true
      try {
        const res = await confirmPlatformRechargeAPI(this.confirmForm.id, {
          payTime: this.confirmForm.payTime || null,
          transactionNo: this.confirmForm.transactionNo || null
        })
        if (res.code === 200) {
          this.$message.success('已确认到账')
          this.confirmVisible = false
          this.loadData()
        } else {
          this.$message.error(res.msg || '确认失败')
        }
      } finally {
        this.submitting = false
      }
    },
    cancel(row) {
      this.$confirm('确认撤销该未到账充值单？', '撤销充值').then(async () => {
        const res = await cancelPlatformRechargeAPI(row.id)
        if (res.code === 200) {
          this.$message.success('已撤销')
          this.loadData()
        } else {
          this.$message.error(res.msg || '撤销失败')
        }
      }).catch(() => {})
    },
    refund(row) {
      this.$prompt('请输入退款金额（不超过充值本金，赠送不退）', '充值退款', {
        inputValue: String(this.money(row.amount)),
        inputPattern: /^\d+(\.\d{1,2})?$/,
        inputErrorMessage: '金额格式不正确'
      }).then(async ({ value }) => {
        const res = await refundPlatformRechargeAPI(row.id, { amount: value })
        if (res.code === 200) {
          this.$message.success('退款成功，已生成反向流水')
          this.loadData()
        } else {
          this.$message.error(res.msg || '退款失败')
        }
      }).catch(() => {})
    }
  }
}
</script>

<style scoped>
.recharge-wrap { display: flex; flex-direction: column; gap: 12px; }
.toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 12px; border: 1px solid #e4e7ec; border-radius: 8px; background: #fff; }
.tip { padding: 8px 12px; border: 1px dashed #d0d5dd; border-radius: 6px; color: #667085; font-size: 12px; line-height: 18px; }
.amount { color: #1d2433; }
.confirm-tip { margin-bottom: 12px; padding: 8px 12px; border-radius: 6px; background: #f9fafb; color: #667085; font-size: 12px; line-height: 18px; }
.pager { display: flex; justify-content: flex-end; }
.empty { padding: 24px; text-align: center; color: #98a2b3; font-size: 13px; }
</style>
