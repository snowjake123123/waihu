<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>企业概览</h2>
        <p>{{ tenantName }} · 本月坐席使用、外呼情况与账单状态</p>
      </div>
      <div class="head-actions">
        <el-button v-perm="'btn.tenant.overview.auth'" @click="go('/tenant/auth')">坐席与授权</el-button>
        <el-button type="primary" v-perm="'btn.tenant.overview.invoice'" @click="go('/tenant/invoice')">查看账单</el-button>
      </div>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">坐席使用</div>
        <div class="stat-value">
          <b>{{ seat.authorized || 0 }}</b>
          <span class="stat-unit">/ {{ quotaText }}</span>
        </div>
        <div class="bar"><div class="bar-fill" :style="{ width: seatPercent + '%' }"></div></div>
        <div class="stat-foot">剩余 {{ remainText }}，停用 {{ seat.disabled || 0 }} 个 · 已用按授权实时统计</div>
      </div>

      <div class="stat-card">
        <div class="stat-label">本月外呼</div>
        <div class="stat-value"><b>{{ overview.monthCallCount || 0 }}</b><span class="stat-unit">通</span></div>
        <div class="stat-foot">接通 {{ overview.monthConnectedCount || 0 }} 通 · 接通率 {{ overview.monthConnectRate || 0 }}%</div>
      </div>

      <div class="stat-card">
        <div class="stat-label">本月话费</div>
        <div class="stat-value"><b>¥{{ money(overview.monthFee) }}</b></div>
        <div class="stat-foot">按实际通话计费，账期出账</div>
      </div>

      <div class="stat-card" :class="{ warn: Number(overview.unpaidAmount || 0) > 0 }">
        <div class="stat-label">待付账单</div>
        <div class="stat-value"><b>¥{{ money(overview.unpaidAmount) }}</b></div>
        <div class="stat-foot">{{ overview.unpaidInvoiceCount || 0 }} 张待付账单</div>
      </div>
    </div>

    <el-card shadow="never" class="info-card">
      <template #header><div class="card-head">当前租户 / 组织线路绑定</div></template>
      <el-descriptions v-if="bindingReady" :column="3" border class="binding-desc">
        <el-descriptions-item label="租户">{{ tenantLabel(bindingInfo.tenantId) || '-' }}</el-descriptions-item>
        <el-descriptions-item label="组织">{{ orgText(bindingInfo.orgId) }}</el-descriptions-item>
        <el-descriptions-item label="绑定层级">{{ levelText }}</el-descriptions-item>
        <el-descriptions-item label="线路商">
          <el-tag :type="bindingTagType" effect="light">{{ providerLabel(bindingInfo.provider) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="绑定状态">
          <el-tag :type="bindingInfo.bound ? 'success' : 'warning'" effect="plain">
            {{ bindingInfo.bound ? '已绑定应用' : '未绑定' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="应用名称">{{ bindingInfo.appName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="应用标识">{{ bindingInfo.appId || '-' }}</el-descriptions-item>
        <el-descriptions-item label="云账号">{{ bindingInfo.accountName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="本应用坐席配额">{{ bindingInfo.seatQuota == null ? '-' : bindingInfo.seatQuota }}</el-descriptions-item>
      </el-descriptions>
      <el-skeleton v-else :rows="2" animated />
      <div class="tip">线路、云账号与坐席配额由平台运营统一分配；如发现「未绑定」或配额不足，请联系运营人员调整。</div>
    </el-card>

    <el-card shadow="never" class="info-card">
      <template #header><div class="card-head">已开通能力</div></template>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="应用数量">{{ overview.appCount || 0 }} 个</el-descriptions-item>
        <el-descriptions-item label="坐席配额合计">{{ overview.seatQuotaTotal > 0 ? overview.seatQuotaTotal + ' 个' : '不限' }}</el-descriptions-item>
        <el-descriptions-item label="绑定应用">{{ bindAppText }}</el-descriptions-item>
      </el-descriptions>
      <div class="tip">如需扩容坐席或开通新线路，请联系平台运营人员。</div>
    </el-card>
  </div>
</template>

<script>
import { getWhTenantOverviewAPI, getWhTenantBindingAPI } from '@/api/wh'
import { tenantLabel, orgText } from '@/utils/wh-dict'
import request from '@/utils/request'

export default {
  name: 'WhTenantOverview',
  data() {
    return {
      tenantName: '',
      bindingInfo: {},
      bindingReady: false,
      overview: { seat: {}, monthCallCount: 0, monthConnectedCount: 0, monthConnectRate: 0, monthFee: 0, unpaidAmount: 0, unpaidInvoiceCount: 0, appCount: 0, seatQuotaTotal: 0 }
    }
  },
  computed: {
    seat() {
      return this.overview.seat || {}
    },
    // 租户级有效配额：应用级配额优先（单应用精确匹配），否则用该租户所有应用配额合计
    effectiveQuota() {
      if (this.seat.quota > 0) {
        return this.seat.quota
      }
      return Number(this.overview.seatQuotaTotal) || 0
    },
    quotaText() {
      if (this.effectiveQuota <= 0) {
        return '不限'
      }
      // 明确口径：多应用时标注为合计，避免与「本应用坐席配额」数字打架
      const appCount = Number(this.overview.appCount) || 0
      if (appCount > 1) {
        return this.effectiveQuota + ' 个（' + appCount + ' 个应用合计）'
      }
      return this.effectiveQuota + ' 个'
    },
    remainText() {
      if (this.effectiveQuota <= 0) {
        return '不限'
      }
      return Math.max(this.effectiveQuota - (this.seat.authorized || 0), 0) + ' 个'
    },
    seatPercent() {
      if (this.effectiveQuota <= 0) {
        return 0
      }
      return Math.min(Math.round((this.seat.authorized || 0) * 100 / this.effectiveQuota), 100)
    },
    bindAppText() {
      if (this.seat.appName) {
        return this.seat.appName
      }
      return this.overview.appCount > 1 ? '按组织区分（' + this.overview.appCount + ' 个应用）' : '—'
    },
    levelText() {
      if (!this.bindingInfo.bound) {
        return '未绑定'
      }
      return Number(this.bindingInfo.appOrgId) === 0 ? '租户级' : '组织级'
    },
    bindingTagType() {
      const p = this.bindingInfo.provider
      if (p === 'TENCENT_TCCC' || p === 'ALI_CCC') return 'success'
      if (p === 'GENERIC_HTTP') return 'primary'
      return 'info'
    }
  },
  created() {
    this.loadUser()
    this.loadData()
    this.loadBinding()
  },
  methods: {
    tenantLabel,
    orgText,
    async loadUser() {
      const res = await request.get('/wh/auth/userinfo')
      this.tenantName = (res.data && res.data.tenantName) || ''
    },
    async loadData() {
      const res = await getWhTenantOverviewAPI()
      if (res.code === 200) {
        this.overview = res.data || {}
      }
    },
    async loadBinding() {
      try {
        const res = await getWhTenantBindingAPI()
        if (res.code === 200) {
          this.bindingInfo = res.data || {}
        }
      } finally {
        this.bindingReady = true
      }
    },
    providerLabel(v) {
      const map = { TENCENT_TCCC: '腾讯云 TCCC', ALI_CCC: '阿里云 CCC', GENERIC_HTTP: '通用 HTTP 网关', MOCK: '本地联调 MOCK' }
      return map[v] || v || 'MOCK'
    },
    money(v) {
      return Number(v || 0).toFixed(2)
    },
    go(path) {
      this.$router.push(path)
    }
  }
}
</script>

<style scoped>
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.head-actions { display: flex; flex-wrap: wrap; gap: 8px; }
.stat-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; }
.stat-card { min-width: 0; padding: 12px 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.stat-card.warn { border-color: #efc5c0; background: #fff8f7; }
.stat-label { margin-bottom: 8px; color: #667085; font-size: 12px; }
.stat-value { color: #3d4351; font-size: 14px; overflow-wrap: anywhere; }
.stat-value b { color: #1d2433; font-size: 20px; font-weight: 600; }
.stat-unit { margin-left: 4px; color: #667085; }
.bar { height: 4px; margin: 8px 0; border-radius: 2px; background: #edf0f3; overflow: hidden; }
.bar-fill { height: 100%; background: var(--wh-brand); }
.stat-foot { color: #667085; font-size: 12px; line-height: 18px; }
.info-card { margin-top: 12px; }
.card-head { color: #1d2433; font-size: 14px; font-weight: 600; }
.tip { margin-top: 12px; color: #667085; font-size: 12px; line-height: 18px; }
:deep(.el-descriptions__label) { color: #667085; }
:deep(.el-descriptions__content) { color: #1d2433; overflow-wrap: anywhere; }
@media (max-width: 1100px) {
  .stat-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 640px) {
  .stat-grid { grid-template-columns: minmax(0, 1fr); }
}
</style>


