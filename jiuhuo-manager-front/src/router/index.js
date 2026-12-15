/*
 * @Author: wenlong.ma
 * @Date: 2024-10-17 09:31:53
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2025-09-04 09:37:02
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\router\index.js
 */
import { createWebHashHistory, createRouter } from 'vue-router'
import Layout from '@/layout'
// import Route from '@/components/Route'

export const homeRoute = [
  {
    path: '',
    component: Layout,
    redirect: '/index',
    children: [
      {
        path: '/index',
        component: () => import('@/views/index'),
        name: 'Index',
        meta: { title: '首页', icon: 'guide', affix: true }
      }
    ]
  }
]

// 公共路由
export const constantRoutes = [
  {
    path: '/login',
    component: () => import('@/views/login'),
    hidden: true
  },
  {
    path: '/:pathMatch(.*)*',
    component: () => import('@/views/error/404'),
    hidden: true
  },
  {
    path: '/401',
    component: () => import('@/views/error/401'),
    hidden: true
  },
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '/redirect/:path(.*)',
        component: () => import('@/views/redirect/index.vue')
      }
    ]
  },
  {
    path: '/preview',
    component: () => import('@/views/base/preview'),
    hidden: true,
    name: 'BasePreview',
    meta: { title: '文件预览' }
  },
  ...homeRoute,
]

// 动态路由，基于用户权限动态加载
export const dynamicRoutes = [
  {
    path: '/tenant',
    component: Layout,
    alwaysShow: true,
    meta: { title: '租户管理', icon: 'post' },
    children: [
      {
        path: 'index',
        component: () => import('@/views/tenant/index'),
        name: 'TenantIndex',
        meta: { title: '租户管理', icon: '', permissions: ['sys:tenant:page'] }
      },
      {
        path: 'version',
        component: () => import('@/views/tenant/version'),
        name: 'TenantVersion',
        meta: { title: '版本功能', icon: '', permissions: ['sys:tenant:pvmenu'] }
      },
      {
        path: 'service',
        component: () => import('@/views/tenant/service'),
        name: 'TenantService',
        meta: { title: '服务订单', icon: '', permissions: ['sys:tenant:serviceOrder'] }
      },
      {
        path: 'service/data:id(\\d+)',
        hidden: true,
        component: () => import('@/views/tenant/service/data.vue'),
        name: 'TenantServiceData',
        meta: { title: '服务订单', icon: '', permissions: ['sys:tenant:serviceOrder'] }
      },
      {
        path: 'service/detail:id(\\d+)',
        hidden: true,
        component: () => import('@/views/tenant/service/detail.vue'),
        name: 'TenantServiceDetail',
        meta: { title: '查看服务订单', icon: '', permissions: ['sys:tenant:serviceOrder'] }
      },
      {
        path: 'data/:tenantId(\\d+)',
        hidden: true,
        component: () => import('@/views/tenant/index/data'),
        name: 'TenantData',
        meta: { title: '租户', permissions: ['sys:tenant:page'] }
      },
      {
        path: 'detail/:tenantId(\\d+)',
        hidden: true,
        component: () => import('@/views/tenant/index/detail'),
        name: 'TenantDetail',
        meta: { title: '查看租户', permissions: ['sys:tenant:page'] }
      },
      {
        path: 'versionNumberManage',
        component: () => import('@/views/tenant/versionNumberManage'),
        name: 'VersionNumberManage',
        meta: { title: '版本号管理', icon: '', permissions: ['sys:tenant:versionNumberManage'] }
      },
      {
        path: 'apply',
        component: () => import('@/views/tenant/apply'),
        name: 'TenantApply',
        meta: { title: '试用申请', icon: '', permissions: ['sys:tenant:trialApply'] }
      },
      {
        path: 'account',
        component: () => import('@/views/tenant/account'),
        name: 'TenantAccount',
        meta: { title: '试用账号', icon: '', permissions: ['sys:tenant:trialAccount'] }
      },
    ]
  },
  {
    path: '/resource',
    component: Layout,
    alwaysShow: true,
    meta: { title: '资源管理', icon: 'resource' },
    children: [
      {
        path: 'communication',
        component: () => import('@/views/resource/communication'),
        name: 'ResourceCommunication',
        meta: { title: '智能沟通', icon: '', permissions: ['resource:chat'] }
      },
      {
        path: 'logistics',
        component: () => import('@/views/resource/logistics'),
        name: 'ResourceLogistics',
        meta: { title: '物流服务', icon: '', permissions: ['logistics:service'] }
      },
      {
        path: 'edm',
        component: () => import('@/views/resource/edm'),
        name: 'ResourceEdm',
        meta: { title: '邮件营销', icon: '', permissions: ['resource:edm:page'] }
      }
    ]
  },
  {
    path: '/website',
    component: Layout,
    alwaysShow: true,
    meta: { title: '官网管理', icon: 'international' },
    children: [
      {
        path: 'try',
        component: () => import('@/views/website/try'),
        name: 'WebsiteTry',
        meta: { title: '试用记录', icon: '', permissions: ['owm:try:out:page'] }
      },
      {
        path: 'contact',
        component: () => import('@/views/website/contact'),
        name: 'WebsiteContact',
        meta: { title: '联系记录', icon: '', permissions: ['owm:contact:page'] }
      },
      {
        path: 'content',
        component: () => import('@/views/website/content'),
        name: 'WebsiteContent',
        meta: { title: '内容管理', icon: '', permissions: ['owm:contact:content'] }
      },
    ]
  },
  {
    path: '/meta',
    component: Layout,
    alwaysShow: true,
    meta: { title: '元数据管理', icon: 'form' },
    children: [
      {
        path: 'dict',
        component: () => import('@/views/meta/dict'),
        name: 'MetaDict',
        meta: { title: '字典管理', icon: '', permissions: ['sys:dict:page'] }
      },
      {
        path: 'dict/data/:dictId(\\d+)',
        hidden: true,
        component: () => import('@/views/meta/dict/data'),
        name: 'MetaDictData',
        meta: { title: '字典数据', icon: '', permissions: ['sys:dict:page'] }
      },
      {
        path: 'menu',
        component: () => import('@/views/meta/menu'),
        name: 'MetaMenu',
        meta: { title: '菜单管理', icon: '', permissions: ['sys:menu:page'] }
      },
      {
        path: 'bill',
        component: () => import('@/views/meta/bill'),
        name: 'MetaBill',
        meta: { title: '单据管理', icon: '', permissions: ['sys:bill:page'] }
      },
      {
        path: 'field',
        component: () => import('@/views/meta/field'),
        name: 'MetaField',
        meta: { title: '字段管理', icon: '', permissions: ['sys:rule:field:page'] }
      },
      {
        path: 'print_data',
        component: () => import('@/views/meta/print_data'),
        name: 'MetaPrintTemplateData',
        meta: { title: '模板数据', icon: '', permissions: ['sys:rule:template:page'] }
      },
    ]
  },
  {
    path: '/base',
    component: Layout,
    alwaysShow: true,
    meta: { title: '基础数据', icon: 'base' },
    children: [
      {
        path: 'dept',
        component: () => import('@/views/base/dept'),
        name: 'BaseDept',
        meta: { title: '预置部门', icon: '', permissions: ['sys:buildin:dept:page'] }
      },
      {
        path: 'post',
        component: () => import('@/views/base/post'),
        name: 'BasePost',
        meta: { title: '预置岗位', icon: '', permissions: ['sys:buildin:post:page'] }
      },
      {
        path: 'role',
        component: () => import('@/views/base/role'),
        name: 'BaseRole',
        meta: { title: '预置角色', icon: '', permissions: ['sys:buildin:role:page'] }
      },
      // 分配/查看权限
      {
        path: 'role/permission/:roleId(\\d+)/:type(\\d+)?',
        hidden: true,
        component: () => import('@/views/base/role/permission'),
        name: 'BaseRolePermission',
        meta: { title: '分配权限', icon: '', permissions: ['sys:buildin:role:page'] }
      },
      {
        path: 'unit',
        component: () => import('@/views/base/unit'),
        name: 'BaseUnit',
        meta: { title: '计量单位', icon: '', permissions: ['sys:metering:unit:page'] }
      },
      {
        path: 'country',
        component: () => import('@/views/base/country'),
        name: 'BaseCountry',
        meta: { title: '国家地区', icon: '', permissions: ['sys:country:page'] }
      },
      {
        path: 'basic',
        component: () => import('@/views/base/basic'),
        name: 'BaseBasic',
        meta: { title: '基础资料', icon: '', permissions: ['sys:base:data:page'] }
      },
      {
        path: 'support',
        component: () => import('@/views/base/support'),
        name: 'BaseSupport',
        meta: { title: '辅助资料', icon: '', permissions: ['sys:auxiliary:page'] }
      },
      {
        path: 'code',
        component: () => import('@/views/base/code'),
        name: 'BaseCode',
        meta: { title: '编码规则', icon: '', permissions: ['sys:code:page'] }
      },
      {
        path: 'print',
        component: () => import('@/views/base/print'),
        name: 'BasePrint',
        meta: { title: '打印模板', tag: '旧', icon: '', permissions: ['sys:print:template:page'] }
      },
      // 新版打印（久火云印）的预置模板：点了在新标签页打开设计器，权限与旧版打印模板相同；
      // 菜单名与旧版相同，后面用「新」「旧」标签区分（用户 2026-11-05 定，tag 由侧边栏和页签显示）
      {
        path: 'print-v2',
        component: () => import('@/views/base/printV2'),
        name: 'BasePrintV2',
        meta: { title: '打印模板', tag: '新', icon: '', permissions: ['sys:print:template:page'] }
      },
      {
        path: 'print/design/:templateId(\\d+)',
        hidden: true,
        component: () => import('@/views/base/print/design'),
        name: 'BasePrintDesign',
        meta: { title: '模板设计', icon: '', permissions: ['sys:print:template:page'] }
      },
      {
        path: 'message',
        component: () => import('@/views/base/message'),
        name: 'BaseMessage',
        meta: { title: '消息模板', icon: '', permissions: ['sys:msg:template:page'] }
      },
      {
        path: 'message/data/:messageId(\\d+)',
        hidden: true,
        component: () => import('@/views/base/message/data.vue'),
        name: 'BaseMessageData',
        meta: { title: '新增消息模板', icon: '', permissions: ['sys:msg:template:page'] }
      },
      {
        path: 'message/detail/:messageId(\\d+)',
        hidden: true,
        component: () => import('@/views/base/message/detail.vue'),
        name: 'BaseMessageDetail',
        meta: { title: '查看消息模板', icon: '', permissions: ['sys:msg:template:page'] }
      },
      {
        path: 'email',
        component: () => import('@/views/base/email'),
        name: 'BaseEmail',
        meta: { title: '邮箱设置', icon: '', permissions: ['sys:mail:setting:page'] }
      },
      {
        path: 'logistics',
        component: () => import('@/views/base/logistics'),
        name: 'BaseLogistics',
        meta: { title: '物流公司', icon: '', permissions: ['sys:logistics:company'] }
      },
    ]
  },
  {
    path: '/process',
    component: Layout,
    alwaysShow: true,
    meta: { title: '流程管理', icon: 'list' },
    children: [
      {
        path: 'flow',
        component: () => import('@/views/base/process'),
        name: 'BaseProcess',
        meta: { title: '预置流程', icon: '', permissions: ['workflow:page'] }
      },
      {
        path: 'variable',
        component: () => import('@/views/base/variable'),
        name: 'BaseVariable',
        meta: { title: '变量管理', icon: '', permissions: ['workflow:variable:page'] }
      },
      {
        path: 'flow/data/:flowId(\\d+)',
        hidden: true,
        component: () => import('@/views/base/process/data.vue'),
        name: 'BaseProcessData',
        meta: { title: '流程', icon: '', permissions: ['workflow:page'] }
      },
    ]
  },
  {
    // AI 平台（jh-ai 管理前端），放在「系统设置」之前（侧边栏按这里的顺序，菜单管理的排序号不影响）：部署在管理后台同域 /ai/，共用登录令牌 Cookie，新页签打开。
    // 地址以 http 开头，侧边栏按外链处理、permission.js 不注册为路由。本地开发可用 VITE_AI_PLATFORM_URL 指定。
    path: import.meta.env.VITE_AI_PLATFORM_URL || `${window.location.origin}/ai/`,
    meta: { title: 'AI 平台', icon: 'resource', permissions: ['ai:platform:open'] }
  },
  {
    path: '/system',
    component: Layout,
    alwaysShow: true,
    meta: { title: '系统设置', icon: 'system' },
    children: [
      {
        path: 'user',
        component: () => import('@/views/system/user'),
        name: 'SystemUser',
        meta: { title: '用户管理', icon: '', permissions: ['mgr:user:page'] },
      },
      {
        path: 'user/edit/:userId(\\d+)',
        hidden: true,
        component: () => import('@/views/system/user/edit'),
        name: 'SystemUserEdit',
        meta: { title: '用户', icon: '', permissions: ['mgr:user:page'] },
      },
      {
        path: 'user/detail/:userId(\\d+)',
        hidden: true,
        component: () => import('@/views/system/user/detail'),
        name: 'SystemUserDetail',
        meta: { title: '查看用户', icon: '', permissions: ['mgr:user:page'] },
      },
      {
        path: 'role',
        component: () => import('@/views/system/role'),
        name: 'SystemRole',
        meta: { title: '角色管理', icon: '', permissions: ['mgr:role:page'] }
      },
      {
        path: 'menu',
        component: () => import('@/views/system/menu'),
        name: 'SystemMenu',
        meta: { title: '菜单管理', icon: '', permissions: ['mgr:menu:page'] }
      },
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes: constantRoutes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    } else {
      return { top: 0 }
    }
  },
})

export default router
