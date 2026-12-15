<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>我的应用</h2>
        <p>本企业在平台开通的外呼应用与坐席配额，配额由平台运营分配</p>
      </div>
    </div>

    <div v-if="apps.length" class="app-grid">
      <div v-for="app in apps" :key="app.id" class="app-card">
        <div class="app-top">
          <div class="app-name">{{ app.appName }}</div>
          <el-tag size="small" :type="app.status === 1 ? 'success' : 'info'">{{ app.status === 1 ? '启用' : '停用' }}</el-tag>
        </div>
        <div class="app-meta">
          <span>线路商：{{ providerText(app.provider) }}</span>
          <span>组织：{{ app.orgName || '本企业（不限组织）' }}</span>
        </div>
        <div class="seat-line">
          <span class="seat-label">坐席配额</span>
          <b>{{ app.seatUsed || 0 }}</b>
          <span class="seat-total">/ {{ app.seatQuota > 0 ? app.seatQuota : '不限' }}</span>
          <span class="seat-remain">剩余 {{ app.seatQuota > 0 ? Math.max(0, app.seatQuota - (app.seatUsed || 0)) : '不限' }} · 已用 {{ seatPercent(app) }}%</span>
        </div>
        <div class="bar" :class="{ 'is-empty': seatPercent(app) === 0 }"><div class="bar-fill" :style="{ width: seatPercent(app) + '%' }"></div></div>
      </div>
    </div>
    <el-empty v-else description="尚未开通外呼应用，请联系平台运营" />

    <div class="tip-box">
      坐席配额由平台运营统一分配。如需扩容或新增组织应用，请提交扩容申请或联系客户经理。
    </div>
  </div>
</template>

<script>
import { getWhTenantAppListAPI } from '@/api/wh'

export default {
  name: 'WhTenantApp',
  data() {
    return {
      apps: []
    }
  },
  created() {
    this.loadData()
  },
  methods: {
    async loadData() {
      const res = await getWhTenantAppListAPI()
      if (res.code === 200) {
        this.apps = res.data || []
      }
    },
    providerText(p) {
      if (!p) return '—'
      const map = { ALIYUN: '阿里云', TENCENT: '腾讯云', HUAWEI: '华为云' }
      return map[p] || p
    },
    seatPercent(app) {
      if (!app.seatQuota || app.seatQuota <= 0) return 0
      return Math.min(100, Math.round((app.seatUsed || 0) * 100 / app.seatQuota))
    }
  }
}
</script>

<style scoped>
.tenant-page { display: flex; flex-direction: column; min-height: 100%; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.app-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(min(320px, 100%), 1fr)); gap: 12px; align-items: stretch; }
.app-card { display: flex; flex-direction: column; height: 100%; min-width: 0; padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; }
.app-top { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.app-name { min-width: 0; color: #1d2433; font-size: 14px; font-weight: 600; line-height: 20px; overflow-wrap: anywhere; }
.app-meta { display: flex; flex-direction: column; gap: 4px; margin: 8px 0 12px; color: #667085; font-size: 12px; line-height: 18px; }
.app-meta span { overflow-wrap: anywhere; }
.seat-line { display: flex; align-items: baseline; flex-wrap: wrap; gap: 4px; margin-top: auto; color: #3d4351; font-size: 14px; }
.seat-line b { margin-left: 4px; color: #1d2433; font-size: 20px; }
.seat-total { color: #667085; }
.seat-remain { margin-left: auto; color: #106b3a; font-size: 12px; }
.bar { height: 4px; margin-top: 8px; border-radius: 2px; background: #edf0f3; overflow: hidden; }
.bar.is-empty { background: #f2f4f7; }
.bar.is-empty .bar-fill { display: none; }
.bar-fill { height: 100%; background: var(--wh-brand); }
.tip-box { margin-top: 12px; padding: 12px; border: 1px dashed #c8cdd6; border-radius: 8px; background: #ffffff; color: #667085; font-size: 12px; line-height: 18px; }
</style>
