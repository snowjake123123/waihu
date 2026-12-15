<template>
  <div v-loading="loading" class="rule-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">计费规则</h2>
      <el-button type="primary" v-perm="'btn.platform.rule.create'" @click="openCreate"><el-icon><Plus /></el-icon><span>新增规则</span></el-button>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="220px" @change="search" />
      <el-select v-model="query.billingMode" placeholder="全部计费模式" clearable style="width: 170px" @change="search">
        <el-option v-for="m in billingModes" :key="m.value" :label="m.label" :value="m.value" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <el-table :data="list" border stripe>
      <el-table-column prop="ruleName" label="规则名称" min-width="120" />
      <el-table-column label="计费租户 / 组织" width="150">
        <template #default="{ row }">
          <div>{{ tenantLabel(row.tenantId) }}</div>
          <div class="sub">{{ orgText(row.orgId) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="计费模式" width="104" align="center">
        <template #default="{ row }">
          <el-tag effect="light" type="warning">{{ modeLabel(row.billingMode) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="单价 / 坐席 / 包月" width="204">
        <template #default="{ row }">
          <div class="fee-cell" title="单价 / 坐席费 / 包月费">
            <span><em>单</em>{{ money(row.unitPrice) }}</span>
            <span><em>席</em>{{ money(row.seatPrice) }}</span>
            <span><em>月</em>{{ money(row.monthlyFee) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="赠送 / 最低" width="112">
        <template #default="{ row }">
          <div class="fee-cell" title="每月赠送分钟 / 单次最低消费">
            <span><em>赠</em>{{ row.freeMinutes || 0 }}</span>
            <span><em>低</em>{{ money(row.minCharge) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="72" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">{{ row.status === 1 ? '生效' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="priority" label="优先级" width="56" align="center" />
      <el-table-column label="生效区间" width="152">
        <template #default="{ row }">
          <span class="date-range">{{ dateText(row.effectiveFrom) }} ~ {{ dateText(row.effectiveTo) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="104" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-perm="'btn.platform.rule.edit'" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-perm="'btn.platform.rule.delete'" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无计费规则</div></template>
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

    <!-- 资金与欠费：通话中余额不足不中断，差额记在这里 -->
    <div class="fund-head">
      <div>
        <h3 class="fund-title">租户资金与欠费</h3>
        <p class="fund-desc">通话语费先扣余额，余额不足的部分计入欠费并继续通话；欠费超过信用额度只限制发起新外呼，不会中断通话中的通话。</p>
      </div>
    </div>

    <el-table :data="fundList" border stripe size="small">
      <el-table-column label="租户" min-width="150">
        <template #default="{ row }">{{ row.tenantName || tenantLabel(row.tenantId) }}</template>
      </el-table-column>
      <el-table-column label="可用余额" width="120" align="right">
        <template #default="{ row }"><span class="money">¥{{ money(row.balance) }}</span></template>
      </el-table-column>
      <el-table-column label="信用额度" width="120" align="right">
        <template #default="{ row }"><span class="money muted">¥{{ money(row.creditLimit) }}</span></template>
      </el-table-column>
      <el-table-column label="累计欠费" width="120" align="right">
        <template #default="{ row }">
          <span class="money" :class="{ danger: Number(row.arrearsAmount || 0) > 0 }">¥{{ money(row.arrearsAmount) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.status === 2" type="danger" effect="plain" size="small">欠费超额·限制新呼</el-tag>
          <el-tag v-else-if="Number(row.arrearsAmount || 0) > 0" type="warning" effect="plain" size="small">欠费中</el-tag>
          <el-tag v-else type="success" effect="plain" size="small">正常</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="首次欠费时间" width="160">
        <template #default="{ row }">{{ row.arrearsSince ? localDate(row.arrearsSince) : '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" align="center">
        <template #default="{ row }">
          <el-button link type="primary" @click="openFund(row)">充值/核销</el-button>
          <el-button link type="primary" @click="openArrears(row)">明细</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无租户资金账户</div></template>
    </el-table>

    <div class="pager">
      <el-pagination background
        v-if="Number(fundTotal) > 0"
        :current-page="fundQuery.pageNum"
        :page-size="fundQuery.pageSize"
        :page-sizes="[10, 20, 50]"
        :total="Number(fundTotal) || 0"
        layout="total, sizes, prev, pager, next"
        @size-change="s => { fundQuery.pageSize = s; fundQuery.pageNum = 1; loadFunds() }"
        @current-change="p => { fundQuery.pageNum = p; loadFunds() }"
      />
    </div>

    <el-dialog v-model="fundVisible" :title="'资金操作 · ' + (fundForm.tenantName || '')" width="460px">
      <el-form label-width="104px">
        <el-form-item label="当前余额">
          <span class="money">¥{{ money(fundForm.balance) }}</span>
          <span class="fund-inline">累计欠费 ¥{{ money(fundForm.arrearsAmount) }}</span>
        </el-form-item>
        <el-form-item label="充值金额">
          <el-input-number v-model="fundForm.recharge" :min="0" :step="100" :precision="2" style="width: 180px" />
        </el-form-item>
        <el-form-item label="核销欠费">
          <el-input-number v-model="fundForm.payArrears" :min="0" :step="100" :precision="2" style="width: 180px" />
        </el-form-item>
        <el-form-item label="信用额度">
          <el-input-number v-model="fundForm.creditLimit" :min="0" :step="100" :precision="2" style="width: 180px" />
          <div class="fund-hint">允许透支的上限，0 表示不允许欠费（余额扣完即记欠费，仍不中断通话）</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="fundVisible = false">取消</el-button>
        <el-button type="primary" :loading="fundSaving" @click="submitFund">确认</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="arrearsVisible" title="欠费明细" width="720px">
      <el-table :data="arrearsList" border size="small" max-height="420">
        <el-table-column prop="callNo" label="通话号" min-width="160" />
        <el-table-column prop="callerUserName" label="坐席" width="90" />
        <el-table-column prop="period" label="账期" width="80" />
        <el-table-column label="欠费金额" width="100" align="right">
          <template #default="{ row }"><span class="money danger">¥{{ money(row.amount) }}</span></template>
        </el-table-column>
        <el-table-column label="已补缴" width="100" align="right">
          <template #default="{ row }"><span class="money muted">¥{{ money(row.paidAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PAID' ? 'success' : 'warning'" effect="plain" size="small">{{ row.status === 'PAID' ? '已结清' : '未结清' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ row.createTime ? localDate(row.createTime) : '—' }}</template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination background
          v-if="Number(arrearsTotal) > 0"
          :current-page="arrearsQuery.pageNum"
          :page-size="arrearsQuery.pageSize"
          :total="Number(arrearsTotal) || 0"
          layout="total, prev, pager, next"
          @current-change="p => { arrearsQuery.pageNum = p; loadArrears() }"
        />
      </div>
    </el-dialog>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑计费规则' : '新增计费规则'" width="680px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="140px">
        <el-form-item label="规则名称" prop="ruleName">
          <el-input v-model="form.ruleName" placeholder="如：A 公司分钟计费 0.15 元" />
        </el-form-item>
        <el-form-item label="计费租户" prop="tenantId">
          <wh-tenant-select v-model="form.tenantId" width="100%" />
        </el-form-item>
        <el-form-item label="组织">
          <wh-org-select v-model="form.orgId" :tenant-id="form.tenantId" width="100%" @change="onOrgChange" />
        </el-form-item>
        <el-form-item label="计费模式" prop="billingMode">
          <el-radio-group v-model="form.billingMode" @change="onModeChange">
            <el-radio-button v-for="m in billingModes" :key="m.value" :label="m.value">{{ m.label }}</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="单价（元/分钟）">
          <el-input-number v-model="form.unitPrice" :min="0" :step="0.01" :precision="4" :disabled="form.billingMode === 'MONTHLY'" />
        </el-form-item>
        <el-form-item label="坐席费（元/席/月）">
          <el-input-number v-model="form.seatPrice" :min="0" :step="1" :precision="2" :disabled="form.billingMode !== 'SEAT' && form.billingMode !== 'MINUTE_SEAT'" />
        </el-form-item>
        <el-form-item label="包月费（元）">
          <el-input-number v-model="form.monthlyFee" :min="0" :step="100" :precision="2" :disabled="form.billingMode !== 'MONTHLY'" />
        </el-form-item>
        <el-form-item label="每月赠送分钟">
          <el-input-number v-model="form.freeMinutes" :min="0" :step="100" />
        </el-form-item>
        <el-form-item label="单次最低消费（元）">
          <el-input-number v-model="form.minCharge" :min="0" :step="0.1" :precision="2" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-input-number v-model="form.priority" :min="0" :step="1" />
        </el-form-item>
        <el-form-item label="生效区间">
          <el-date-picker v-model="form.effectiveFrom" type="date" value-format="YYYY-MM-DD" placeholder="开始日期" style="width: 180px" />
          <span class="range-sep">~</span>
          <el-date-picker v-model="form.effectiveTo" type="date" value-format="YYYY-MM-DD" placeholder="结束日期（可空）" style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="生效" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getPlatformRulePageAPI,
  savePlatformRuleAPI,
  deletePlatformRuleAPI,
  getPlatformOptionsAPI,
  getTenantAccountPageAPI,
  saveTenantAccountAPI,
  getArrearsPageAPI
} from '@/api/wh/platform'
import { tenantLabel, orgText } from '@/utils/wh-dict'

export default {
  name: 'PlatformRulePanel',
  data() {
    return {
      loading: false,
      saving: false,
      list: [],
      total: 0,
      billingModes: [],
      query: { tenantId: '', billingMode: '', pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      form: {},
      // 资金与欠费
      fundList: [],
      fundTotal: 0,
      fundQuery: { tenantId: '', pageNum: 1, pageSize: 10 },
      fundVisible: false,
      fundSaving: false,
      fundForm: {},
      arrearsVisible: false,
      arrearsList: [],
      arrearsTotal: 0,
      arrearsQuery: { tenantId: '', pageNum: 1, pageSize: 10 },
      rules: {
        ruleName: [{ required: true, message: '请输入规则名称', trigger: 'blur' }],
        tenantId: [{ required: true, message: '请选择计费租户', trigger: 'change' }],
        billingMode: [{ required: true, message: '请选择计费模式', trigger: 'change' }]
      }
    }
  },
  created() {
    this.loadOptions()
    this.loadData()
    this.loadFunds()
  },
  methods: {
    tenantLabel,
    orgText,
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    modeLabel(v) {
      const m = this.billingModes.find(x => x.value === v)
      return m ? m.label : v
    },
    localDate(v) {
      if (!v) return ''
      const d = new Date(v)
      if (isNaN(d.getTime())) return String(v).substring(0, 10)
      const p = n => (n < 10 ? '0' + n : '' + n)
      return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
    },
    dateText(v) {
      if (!v) return '不限'
      return this.localDate(v)
    },
    async loadOptions() {
      const res = await getPlatformOptionsAPI()
      if (res.code === 200) {
        this.billingModes = res.data.billingModes || []
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformRulePageAPI(this.query)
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
      this.fundQuery.tenantId = this.query.tenantId
      this.fundQuery.pageNum = 1
      this.loadFunds()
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
      this.form = {
        ruleName: '',
        tenantId: '',
        orgId: '0',
        orgName: '',
        billingMode: 'MINUTE',
        unitPrice: 0.15,
        seatPrice: 0,
        monthlyFee: 0,
        freeMinutes: 0,
        minCharge: 0,
        priority: 10,
        status: 1,
        effectiveFrom: '',
        effectiveTo: '',
        remark: ''
      }
      this.dialogVisible = true
    },
    openEdit(row) {
      this.form = Object.assign({}, row, {
        orgId: String(row.orgId === undefined || row.orgId === null ? 0 : row.orgId),
        effectiveFrom: this.localDate(row.effectiveFrom),
        effectiveTo: this.localDate(row.effectiveTo)
      })
      this.dialogVisible = true
    },
    onOrgChange(val, org) {
      this.form.orgName = org ? org.orgName : ''
    },
    onModeChange(mode) {
      if (mode === 'MONTHLY' && Number(this.form.monthlyFee) === 0) {
        this.form.monthlyFee = 1000
      }
      if ((mode === 'SEAT' || mode === 'MINUTE_SEAT') && Number(this.form.seatPrice) === 0) {
        this.form.seatPrice = 100
      }
    },
    submit() {
      this.$refs.formRef.validate(async valid => {
        if (!valid) return
        this.saving = true
        try {
          const res = await savePlatformRuleAPI(this.form)
          if (res.code === 200) {
            this.$message.success('保存成功')
            this.dialogVisible = false
            this.loadData()
          } else {
            this.$message.error(res.message || '保存失败')
          }
        } finally {
          this.saving = false
        }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('删除规则「' + row.ruleName + '」？已生成的账单不受影响。', '提示', { type: 'warning' })
      } catch (e) {
        return
      }
      const res = await deletePlatformRuleAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已删除')
        this.loadData()
      } else {
        this.$message.error(res.message || '删除失败')
      }
    },
    async loadFunds() {
      const res = await getTenantAccountPageAPI(this.fundQuery)
      if (res.code === 200) {
        this.fundList = (res.data && res.data.records) || []
        this.fundTotal = (res.data && res.data.total) || 0
      }
    },
    openFund(row) {
      this.fundForm = {
        tenantId: row.tenantId,
        tenantName: row.tenantName || tenantLabel(row.tenantId),
        balance: row.balance,
        arrearsAmount: row.arrearsAmount,
        creditLimit: Number(row.creditLimit || 0),
        recharge: 0,
        payArrears: 0
      }
      this.fundVisible = true
    },
    submitFund() {
      if (!this.fundForm.recharge && !this.fundForm.payArrears && this.fundForm.creditLimit === undefined) {
        this.$message.warning('请填写充值金额、核销金额或信用额度')
        return
      }
      this.fundSaving = true
      saveTenantAccountAPI({
        tenantId: this.fundForm.tenantId,
        recharge: this.fundForm.recharge || 0,
        payArrears: this.fundForm.payArrears || 0,
        creditLimit: this.fundForm.creditLimit
      }).then(res => {
        if (res.code === 200) {
          this.$message.success('已保存')
          this.fundVisible = false
          this.loadFunds()
        } else {
          this.$message.error(res.message || '操作失败')
        }
      }).finally(() => {
        this.fundSaving = false
      })
    },
    openArrears(row) {
      this.arrearsQuery = { tenantId: row.tenantId, pageNum: 1, pageSize: 10 }
      this.arrearsVisible = true
      this.loadArrears()
    },
    async loadArrears() {
      const res = await getArrearsPageAPI(this.arrearsQuery)
      if (res.code === 200) {
        this.arrearsList = (res.data && res.data.records) || []
        this.arrearsTotal = (res.data && res.data.total) || 0
      }
    }
  }
}
</script>

<style scoped>
.rule-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.sub { color: #667085; font-size: 12px; line-height: 18px; overflow-wrap: anywhere; }
.fee-cell { display: flex; align-items: center; flex-wrap: wrap; gap: 4px 8px; font-variant-numeric: tabular-nums; white-space: nowrap; }
.fee-cell em { margin-right: 3px; color: #667085; font-size: 12px; font-style: normal; }
.date-range { color: #3d4351; font-size: 12px; overflow-wrap: anywhere; }
.range-sep { margin: 0 8px; color: #667085; }
.fund-head { margin: 24px 0 10px; }
.fund-title { margin: 0; color: #1d2433; font-size: 15px; font-weight: 600; }
.fund-desc { margin: 4px 0 0; color: #667085; font-size: 12px; line-height: 18px; }
.money { font-variant-numeric: tabular-nums; }
.money.muted { color: #667085; }
.money.danger { color: #b42318; font-weight: 600; }
.fund-inline { margin-left: 12px; color: #667085; font-size: 12px; }
.fund-hint { margin-top: 4px; color: #667085; font-size: 12px; line-height: 18px; }
</style>

