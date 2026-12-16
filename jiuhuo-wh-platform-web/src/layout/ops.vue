<template>
  <div class="ops-shell">
    <aside class="ops-aside">
      <div class="brand">
        <span class="brand-mark">JH</span>
        <div class="brand-text">
          <strong>久火云呼</strong>
          <span>运营后台</span>
        </div>
      </div>

      <div class="scope-bar">
        <span class="scope-dot"></span>
        <span>平台运营 · 跨租户</span>
      </div>

      <nav class="wh-nav" aria-label="运营后台导航">
        <div v-for="sec in menus" :key="sec.title" class="nav-sec">
          <div class="nav-sec-title">{{ sec.title }}</div>
          <button
            v-for="item in sec.items"
            :key="item.path"
            class="nav-item"
            :class="{ active: currentPath === item.path }"
            :title="item.title"
            :aria-label="item.title"
            :aria-current="currentPath === item.path ? 'page' : null"
            @click="jump(item.path)"
          >
            <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
            <span>{{ item.title }}</span>
          </button>
        </div>
      </nav>

      <div class="aside-foot">
        <button class="back-entry" title="返回企业后台" @click="backToBiz">
          <span class="entry-arrow">←</span>
          <span>返回企业后台</span>
        </button>
      </div>
    </aside>

    <div class="wh-right">
      <header class="wh-header">
        <div class="crumb">
          <span class="crumb-root">运营后台</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-current">{{ currentTitle }}</span>
        </div>

        <div class="header-right">
          <ThemeSwitcher />
          <span class="ops-badge">运营后台</span>
          <div class="user" :title="[user.realName, user.tenantName || '平台运营'].filter(Boolean).join(' · ')">
            <span class="avatar">{{ avatarText }}</span>
            <div class="user-meta">
              <b>{{ user.realName || '未登录' }}</b>
              <span>{{ user.tenantName || '平台运营' }}</span>
            </div>
          </div>
        </div>
      </header>

      <main class="wh-main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script>
import { ElMessage } from 'element-plus'
import {
  PieChart, OfficeBuilding, Cloudy, Grid, Iphone, PriceTag, List, Wallet, Setting, Monitor, UserFilled, Connection
} from '@element-plus/icons-vue'
import request from '@/utils/request'
import { setPlatformAdminFlag } from '@/utils/auth'
import { filterMenus, setPerms, SCOPE_PLATFORM } from '@/utils/perm'
import ThemeSwitcher from '@/components/ThemeSwitcher.vue'

const OPS_MENUS = [
  {
    title: '平台运营',
    items: [
      { path: '/platform/overview', title: '运营概览', icon: PieChart, permKey: 'menu.platform.overview' },
      { path: '/platform/tenant', title: '租户管理', icon: OfficeBuilding, permKey: 'menu.platform.tenant' },
      { path: '/platform/account', title: '云账号与线路', icon: Cloudy, permKey: 'menu.platform.account' },
      { path: '/platform/line', title: '线路管理', icon: Connection, permKey: 'menu.platform.line' },
      { path: '/platform/app', title: '应用与坐席分配', icon: Grid, permKey: 'menu.platform.app' },
      { path: '/platform/seat', title: '坐席总览', icon: UserFilled, permKey: 'menu.platform.seat' },
      { path: '/platform/auth', title: '跨租户授权', icon: Iphone, permKey: 'menu.platform.auth' }
    ]
  },
  {
    title: '自动化与运维',
    items: [
      { path: '/platform/postcall', title: '后处理队列', icon: List, permKey: 'menu.platform.postcall' }
    ]
  },
  {
    title: '计费与收入',
    items: [
      { path: '/platform/rule', title: '计费规则', icon: PriceTag, permKey: 'menu.platform.rule' },
      { path: '/platform/usage', title: '用量与对账', icon: List, permKey: 'menu.platform.usage' },
      { path: '/platform/recharge', title: '充值管理', icon: Wallet, permKey: 'menu.platform.recharge' },
      { path: '/platform/invoice', title: '账单', icon: Wallet, permKey: 'menu.platform.invoice' }
    ]
  },
  {
    title: '产品与配置',
    items: [
      { path: '/platform/config', title: '系统配置', icon: Setting, permKey: 'menu.platform.config' },
      { path: '/platform/access', title: '角色管理', icon: UserFilled, permKey: 'menu.platform.access' },
      { path: '/platform/cli', title: 'CLI 分析通道', icon: Monitor, permKey: 'menu.platform.cli' }
    ]
  }
]

export default {
  name: 'WhOpsLayout',
  components: { ThemeSwitcher },
  data() {
    return { user: {} }
  },
  computed: {
    menus() {
      return filterMenus(OPS_MENUS, SCOPE_PLATFORM)
    },
    currentPath() {
      return this.$route.path
    },
    currentTitle() {
      for (const sec of this.menus) {
        const hit = sec.items.find(i => i.path === this.currentPath)
        if (hit) return hit.title
      }
      return ''
    },
    avatarText() {
      const name = this.user.realName || ''
      return name ? name.slice(0, 1) : '运'
    }
  },
  created() {
    this.loadUser()
  },
  methods: {
    async loadUser() {
      try {
        const res = await request.get('/wh/auth/userinfo')
        this.user = res.data || {}
        setPerms(this.user.perms)
        setPlatformAdminFlag(!!this.user.platformAdmin)
        if (!this.user.platformAdmin) {
          ElMessage.warning('当前账号不在平台运营白名单内，无法进入运营后台')
          this.$router.push('/workbench/home')
        }
      } catch (e) {
        this.user = {}
      }
    },
    jump(path) {
      if (path !== this.$route.path) this.$router.push(path)
    },
    backToBiz() {
      this.$router.push('/workbench/home')
    }
  }
}
</script>

<style lang="scss" scoped>
$primary: var(--wh-brand);
$aside-w: 200px;

.ops-shell {
  display: flex;
  height: 100vh;
  background: var(--wh-bg);
  overflow: hidden;
}

.ops-aside {
  width: $aside-w;
  flex: 0 0 $aside-w;
  display: flex;
  flex-direction: column;
  min-height: 0;
  background: linear-gradient(180deg, #ffffff 0%, #fcfdff 100%);
  border-right: 1px solid var(--wh-border-light);
  overflow: hidden;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 72px;
  padding: 16px;

  .brand-mark {
    width: 36px;
    height: 36px;
    flex: 0 0 36px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 11px;
    background: linear-gradient(135deg, var(--wh-brand) 0%, var(--wh-brand-dark) 100%);
    box-shadow:
      0 2px 4px rgba(var(--wh-brand-rgb), 0.28),
      0 6px 14px -4px rgba(var(--wh-brand-rgb), 0.34);
    color: #ffffff;
    font-size: 14px;
    font-weight: 700;
  }

  .brand-text {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;

    strong {
      color: var(--wh-text);
      font-size: 15px;
      font-weight: 650;
      letter-spacing: -0.01em;
      line-height: 20px;
    }

    span {
      color: var(--wh-text-secondary);
      font-size: 12px;
      line-height: 18px;
    }
  }
}

.scope-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0 12px 10px;
  padding: 9px 12px;
  border: 1px solid var(--wh-border-light);
  border-radius: 10px;
  background: var(--wh-surface-subtle);
  color: var(--wh-text-secondary);
  font-size: 12px;
  line-height: 18px;

  .scope-dot {
    width: 6px;
    height: 6px;
    flex: 0 0 6px;
    border-radius: 50%;
    background: $primary;
  }
}

.wh-nav {
  flex: 1;
  min-height: 0;
  padding: 0 0 24px;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;
  scrollbar-width: thin;
  scrollbar-color: rgba(100, 116, 139, 0.3) transparent;

  &::-webkit-scrollbar {
    width: 6px;
  }

  &::-webkit-scrollbar-thumb {
    border-radius: 3px;
    background: rgba(100, 116, 139, 0.3);
  }
}

.nav-sec-title {
  padding: 12px 18px 6px;
  color: var(--wh-text-tertiary);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.06em;
  line-height: 16px;
  text-transform: uppercase;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  width: calc(100% - 16px);
  min-height: 38px;
  margin: 2px 8px;
  padding: 7px 12px;
  border: none;
  border-radius: 10px;
  background: transparent;
  color: var(--wh-text-regular);
  font-size: 14px;
  line-height: 20px;
  text-align: left;
  cursor: pointer;
  transition:
    background-color var(--wh-duration) var(--wh-ease),
    color var(--wh-duration) var(--wh-ease);

  .nav-icon {
    flex: 0 0 18px;
    color: var(--wh-text-tertiary);
    font-size: 18px;
    transition: color var(--wh-duration) var(--wh-ease);
  }

  &:hover {
    background: rgba(var(--wh-brand-rgb), 0.06);
    color: var(--wh-text);

    .nav-icon {
      color: var(--wh-text-secondary);
    }
  }

  &.active {
    background: var(--wh-brand-soft);
    color: var(--wh-brand-dark);
    font-weight: 600;

    &::after {
      content: '';
      position: absolute;
      right: 10px;
      top: 50%;
      width: 5px;
      height: 5px;
      margin-top: -2.5px;
      border-radius: 50%;
      background: var(--wh-brand);
    }

    .nav-icon {
      color: var(--wh-brand-dark);
    }
  }
}

.aside-foot {
  flex: 0 0 auto;
  padding: 12px;
  border-top: 1px solid var(--wh-border-light);

  .back-entry {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    width: 100%;
    min-height: 38px;
    padding: 8px 12px;
    border: 1px solid rgba(var(--wh-brand-rgb), 0.16);
    border-radius: 10px;
    background: var(--wh-brand-soft);
    color: var(--wh-brand-dark);
    font-size: 12px;
    font-weight: 500;
    cursor: pointer;
    transition:
      box-shadow var(--wh-duration) var(--wh-ease),
      border-color var(--wh-duration) var(--wh-ease);

    &:hover {
      border-color: rgba(var(--wh-brand-rgb), 0.3);
      box-shadow: var(--wh-shadow-xs);
    }
  }
}

.wh-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.wh-header {
  position: relative;
  // backdrop-filter 会创建层叠上下文：不给 z-index 的话，顶栏内的主题面板会被主区
  // 内容（sticky 元素等）盖住，看起来像「跑到下面去了」
  z-index: 40;
  min-height: 60px;
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 8px 20px;
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: saturate(180%) blur(14px);
  -webkit-backdrop-filter: saturate(180%) blur(14px);
  border-bottom: 1px solid var(--wh-border-light);
}

.crumb {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 4px 8px;
  min-width: 0;
  font-size: 14px;
  line-height: 20px;

  .crumb-root,
  .crumb-sep {
    color: var(--wh-text-tertiary);
  }

  .crumb-sep {
    opacity: 0.7;
  }

  .crumb-current {
    color: var(--wh-text);
    font-weight: 600;
    letter-spacing: -0.005em;
    overflow-wrap: anywhere;
  }
}

.header-right {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 12px;
}

.ops-badge {
  padding: 5px 12px;
  border-radius: var(--wh-radius-pill);
  background: var(--wh-brand-soft);
  color: var(--wh-brand-dark);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}

.user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;

  .avatar {
    width: 34px;
    height: 34px;
    flex: 0 0 34px;
    display: flex;
    align-items: center;
    justify-content: center;
    border-radius: 50%;
    background: linear-gradient(135deg, var(--wh-brand) 0%, var(--wh-brand-dark) 100%);
    box-shadow: 0 2px 8px -2px rgba(var(--wh-brand-rgb), 0.4);
    color: #ffffff;
    font-size: 14px;
    font-weight: 600;
  }

  .user-meta {
    display: flex;
    flex-direction: column;
    min-width: 0;
    line-height: 18px;

    b {
      color: var(--wh-text);
      font-size: 13px;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    span {
      max-width: 240px;
      color: var(--wh-text-secondary);
      font-size: 12px;
      overflow-wrap: anywhere;
    }
  }
}

.wh-main {
  flex: 1;
  min-height: 0;
  padding: 20px 24px;
  overflow: auto;
  overscroll-behavior: contain;
}

@media (max-width: 1100px) {
  .ops-aside {
    width: 176px;
    flex-basis: 176px;
  }

  .brand {
    padding: 12px;
  }

  .ops-badge {
    display: none;
  }
}

@media (max-width: 900px) {
  .ops-aside {
    width: 64px;
    flex-basis: 64px;
  }

  .brand {
    justify-content: center;
    padding: 12px 8px;
  }

  .brand-text,
  .scope-bar,
  .nav-sec-title,
  .nav-item > span,
  .back-entry > span:not(.entry-arrow) {
    display: none;
  }

  .nav-item {
    justify-content: center;
    width: calc(100% - 12px);
    margin: 4px 6px;
    padding: 8px;
  }

  .nav-item.active::after {
    display: none;
  }

  .aside-foot {
    padding: 8px 6px;
  }

  .wh-header {
    padding: 8px 12px;
  }

  .wh-main {
    padding: 14px 12px;
  }
}
/* 1366×768 等矮屏：压缩导航间距，减少菜单滚动 */
@media (max-height: 800px) {
  .brand {
    min-height: 62px;
    padding: 10px 16px;
  }

  .nav-sec-title {
    padding: 9px 18px 3px;
  }

  .nav-item {
    min-height: 34px;
    padding: 5px 12px;
    font-size: 13px;
  }

  .aside-foot {
    padding: 8px;
  }

  .wh-header {
    min-height: 54px;
  }

  .wh-main {
    padding: 16px 20px;
  }
}
</style>
