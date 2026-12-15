<template>
  <div class="login-page" :class="{ 'ops': isOps }">
    <div class="login-card">
      <span class="logo" :class="{ 'ops-logo': isOps }">JH</span>
      <h1>久火云呼<span v-if="isOps" class="ops-title-tag">运营后台</span></h1>
      <p class="desc">久火云呼与 ERP 共用同一套账号体系，没有独立登录入口。</p>
      <p class="tip" v-if="isOps">运营后台与企业后台完全隔离，仅平台运营白名单账号可进入。</p>
      <p class="tip" v-else>企业后台包含坐席工作台与企业管理，按账号授权显示对应菜单。</p>
      <el-button type="primary" size="large" @click="openErp">
        {{ isOps ? '打开 ERP 管理端登录' : '打开 ERP 登录' }}
      </el-button>
      <p class="hint">若您已在 ERP 登录，也可以直接从 ERP 顶栏的「久火云呼」入口进入，系统会自动带上登录状态。</p>
    </div>
  </div>
</template>

<script>
import { getErpEntry } from '@/utils/auth'

export default {
  name: 'WhLogin',
  computed: {
    isOps() {
      return this.$route.query.scope === 'ops'
    }
  },
  methods: {
    openErp() {
      const url = getErpEntry()
      window.location.href = url || 'http://localhost:8082'
    }
  }
}
</script>

<style lang="scss" scoped>
.login-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 16px;
  background: var(--wh-bg);
}

.login-card {
  width: 420px;
  max-width: 100%;
  padding: 32px 32px 24px;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 8px 24px rgba(29, 36, 51, 0.08);
  text-align: center;

  .logo {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 40px;
    height: 40px;
    margin-bottom: 12px;
    border-radius: 8px;
    background: var(--wh-brand);
    color: #ffffff;
    font-size: 14px;
    font-weight: 700;
    letter-spacing: 1px;
  }

  h1 {
    display: flex;
    align-items: center;
    justify-content: center;
    flex-wrap: wrap;
    gap: 8px;
    margin: 0 0 12px;
    color: #1d2433;
    font-size: 20px;
    line-height: 28px;

    .ops-title-tag {
      padding: 2px 8px;
      border-radius: 6px;
      background: var(--wh-brand-soft);
      color: var(--wh-brand-dark);
      font-size: 12px;
      font-weight: 600;
    }
  }

  .desc {
    margin: 0 0 8px;
    color: #3d4351;
    font-size: 14px;
    line-height: 20px;
  }

  .tip {
    margin: 0 0 20px;
    color: var(--wh-brand-dark);
    font-size: 12px;
    line-height: 18px;
  }

  .hint {
    margin: 16px 0 0;
    color: #667085;
    font-size: 12px;
    line-height: 18px;
  }
}
</style>
