<template>
  <div class="wh-shell">
    <aside class="wh-aside">
      <div class="brand">
        <span class="brand-mark">JH</span>
        <div class="brand-text">
          <strong>久火云呼</strong>
          <span>{{ mode === 'workbench' ? '坐席工作台' : '企业后台' }}</span>
        </div>
      </div>

      <nav class="wh-nav" aria-label="主导航">
        <div v-for="sec in menus" :key="sec.title" class="nav-sec" :class="{ 'nav-sec-admin': sec.admin }">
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
        <button v-if="user.platformAdmin" class="ops-entry" title="进入运营后台" @click="goOps">
          <span class="entry-dot"></span>
          <span>进入运营后台</span>
          <span class="entry-arrow">→</span>
        </button>
      </div>
    </aside>

    <div class="wh-right">
      <header class="wh-header">
        <div class="crumb">
          <span class="crumb-root">{{ crumbRoot }}</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-current">{{ currentTitle }}</span>
        </div>

        <div class="header-right">
          <SeatStatusBar v-if="mode === 'workbench'" />
          <ThemeSwitcher />
          <div class="user" :title="[user.realName, user.tenantName].filter(Boolean).join(' · ')">
            <span class="avatar">{{ avatarText }}</span>
            <div class="user-meta">
              <b>{{ user.realName || '未登录' }}</b>
              <span v-if="user.tenantName">{{ user.tenantName }}</span>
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
  Headset, Phone, Document, Odometer, MagicStick, Collection, Tickets,
  PieChart, Iphone, Grid, List, Wallet, Lock, CircleClose, Reading
} from '@element-plus/icons-vue'
import request from '@/utils/request'
import { setPlatformAdminFlag } from '@/utils/auth'
import { filterMenus, filterMenuItems, setPerms, getPerms, SCOPE_TENANT, WORKBENCH_MENU_KEYS } from '@/utils/perm'
import ThemeSwitcher from '@/components/ThemeSwitcher.vue'
import SeatStatusBar from '@/components/SeatStatusBar.vue'

/**
 * 工作台端：坐席日常业务（外呼、记录、任务、复盘），不出现任何配置项
 */
const WORKBENCH_MENUS = [
  {
    title: '业务处理',
    items: [
      { path: '/workbench/home', title: '坐席工作台', icon: Headset, permKey: WORKBENCH_MENU_KEYS.home },
      { path: '/workbench/task', title: '外呼任务', icon: Phone, permKey: WORKBENCH_MENU_KEYS.task },
      { path: '/workbench/record', title: '通话记录', icon: Document, permKey: WORKBENCH_MENU_KEYS.record },
      { path: '/workbench/script', title: '话术文档', icon: Reading, permKey: WORKBENCH_MENU_KEYS.script }
    ]
  },
  {
    title: '复盘与分析',
    items: [
      { path: '/workbench/dashboard', title: '管理看板', icon: Odometer, permKey: WORKBENCH_MENU_KEYS.dashboard },
      { path: '/workbench/analysis', title: '问题库', icon: MagicStick, permKey: WORKBENCH_MENU_KEYS.analysis },
      { path: '/workbench/requirement', title: '需求池', icon: Collection, permKey: WORKBENCH_MENU_KEYS.requirement },
      { path: '/workbench/summary', title: '外呼日小结', icon: Tickets, permKey: WORKBENCH_MENU_KEYS.summary }
    ]
  }
]

/**
 * 企业控制台：购买方的管理员使用，数据域锁死在本租户
 */
const TENANT_MENUS = [
  {
    title: '企业运营',
    admin: true,
    items: [
      { path: '/tenant/overview', title: '企业概览', icon: PieChart, permKey: 'menu.tenant.overview' },
      { path: '/tenant/auth', title: '坐席与授权', icon: Iphone, permKey: 'menu.tenant.auth' },
      { path: '/tenant/seat', title: '坐席管理', icon: Headset, permKey: 'menu.tenant.seat' },
      { path: '/tenant/app', title: '我的应用', icon: Grid, permKey: 'menu.tenant.app' },
      { path: '/tenant/access', title: '访问设置', icon: Lock, permKey: 'menu.tenant.access' },
      { path: '/tenant/restricted', title: '受限电话', icon: CircleClose, permKey: 'menu.tenant.restricted' }
    ]
  },
  {
    title: '费用中心',
    admin: true,
    items: [
      { path: '/tenant/usage', title: '用量流水', icon: List, permKey: 'menu.tenant.usage' },
      { path: '/tenant/invoice', title: '账单', icon: Wallet, permKey: 'menu.tenant.invoice' }
    ]
  }
]

export default {
  name: 'WhLayout',
  components: { ThemeSwitcher, SeatStatusBar },
  data() {
    return {
      user: {}
    }
  },
  computed: {
    mode() {
      const path = this.$route.path || ''
      return path.indexOf('/tenant') === 0 ? 'tenant' : 'workbench'
    },
    menus() {
      // 工作台菜单同样按权限过滤：无权限的页面不出现在侧栏（fail-close）
      return filterMenuItems(WORKBENCH_MENUS, SCOPE_TENANT).concat(this.enterpriseMenus)
    },
    enterpriseMenus() {
      const perm = getPerms(SCOPE_TENANT)
      if (!this.user.tenantAdmin && !perm) return []
      return filterMenus(TENANT_MENUS, SCOPE_TENANT)
    },
    canEnterTenant() {
      if (this.user.tenantAdmin) return true
      const perm = getPerms(SCOPE_TENANT)
      return !!(perm && perm.menus && perm.menus.length)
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
    crumbRoot() {
      for (const sec of this.menus) {
        if (sec.items.some(i => i.path === this.currentPath)) return sec.title
      }
      return '企业后台'
    },
    avatarText() {
      const name = this.user.realName || ''
      return name ? name.slice(0, 1) : '客'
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
        if (this.mode === 'tenant' && !this.canEnterTenant) {
          ElMessage.warning('当前账号没有企业管理权限，已返回坐席工作台')
          this.$router.push('/workbench/home')
        }
      } catch (e) {
        this.user = {}
      }
    },
    jump(path) {
      if (path !== this.$route.path) this.$router.push(path)
    },
    goOps() {
      this.$router.push('/platform/overview')
    }
  }
}
</script>

<style lang="scss" scoped>
$primary: var(--wh-brand);
$aside-w: 200px;

.wh-shell {
  display: flex;
  height: 100vh;
  background: var(--wh-bg);
  overflow: hidden;
}

.wh-aside {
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
    letter-spacing: 0.5px;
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

.wh-nav {
  flex: 1;
  min-height: 0;
  /* 底部留白，避免最后一项紧贴「进入运营后台」按钮 */
  padding: 0 0 56px;
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-gutter: stable;

  /* 让滚动可见，1366×768 下用户能发现菜单可继续滚动 */
  scrollbar-width: thin;
  scrollbar-color: #c8cdd6 transparent;

  &::-webkit-scrollbar {
    width: 6px;
  }

  &::-webkit-scrollbar-thumb {
    border-radius: 3px;
    background: #c8cdd6;
  }
}

.nav-sec-admin {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px solid var(--wh-border-light);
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

    /* 选中指示器：右侧小圆点，比左侧竖线更克制 */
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

  .ops-entry {
    display: flex;
    align-items: center;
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

    .entry-dot {
      width: 6px;
      height: 6px;
      flex: 0 0 6px;
      border-radius: 50%;
      background: $primary;
    }

    .entry-arrow {
      margin-left: auto;
    }
  }
}

.wh-right {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

/* 顶栏：毛玻璃 + 细底边，滚动时内容从下方透出 */
.wh-header {
  position: relative;
  // backdrop-filter 会创建层叠上下文：不给 z-index 的话，顶栏内的主题面板会被主区
  // 内容（.agent-console sticky z-index:20 等）盖住，看起来像「跑到下面去了」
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
  gap: 4px;
}

.user {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding: 4px 12px 4px 4px;
  border-radius: var(--wh-radius-pill);
  transition: background-color var(--wh-duration) var(--wh-ease);

  &:hover {
    background: rgba(var(--wh-brand-rgb), 0.06);
  }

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
      max-width: 260px;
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
  .wh-aside {
    width: 176px;
    flex-basis: 176px;
  }

  .brand {
    padding: 12px;
  }

  .nav-item {
    padding-left: 10px;
    padding-right: 10px;
  }
}

@media (max-width: 900px) {
  .wh-aside {
    width: 64px;
    flex-basis: 64px;
  }

  .brand {
    justify-content: center;
    padding: 12px 8px;
  }

  .brand-text,
  .nav-sec-title,
  .nav-item > span,
  .ops-entry .entry-dot,
  .ops-entry > span:not(.entry-arrow) {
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

  .ops-entry {
    justify-content: center;
  }

  .ops-entry .entry-arrow {
    margin-left: 0;
  }

  .wh-header {
    padding: 8px 12px;
  }

  .wh-main {
    padding: 14px 12px;
  }
}
/* 1366×768 等矮屏：压缩导航间距，保证 13 个菜单项一屏可见 */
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

