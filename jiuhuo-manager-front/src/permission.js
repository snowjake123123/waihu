import router from './router'
// import { ElMessage } from 'element-plus'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { isRelogin } from '@/utils/request'
import useUserStore from '@/store/modules/user'
import { isHttp } from '@/utils/validate'

NProgress.configure({ showSpinner: false })

const whiteList = ['/login']

router.beforeEach((to, from, next) => {
  NProgress.start()
  if (getToken()) {
    // 动态处理meta.title
    handleMetaTitle(to)

    // 动态设置title
    document.title = `${to.meta.title} - 久火运营后台`
    /* has token*/
    if (to.path === '/login') {
      next({ path: '/' })
      NProgress.done()
    } else {
      if (useUserStore().roleList.length === 0) {
        isRelogin.show = true
        useUserStore().getInfo().then(() => {
          isRelogin.show = false
          useUserStore().generateRoutes().then(accessRoutes => {
            accessRoutes.forEach(route => {
              if (!isHttp(route.path)) {
                router.addRoute(route) // 动态添加可访问路由表
              }
            })
            next({ ...to, replace: true }) // 解决第一次访问被添加的路由白屏问题
          })
        }).catch(err => {
          console.log(err)
          useUserStore().logOut().then(() => {
            next({ path: '/' })
          })
        })
      } else {
        next()
      }
    }
  } else {
    // 没有token
    if (whiteList.indexOf(to.path) !== -1) {
      // 在免登录白名单，直接进入
      next()
    } else {
      next(`/login?redirect=${to.fullPath}`) // 否则全部重定向到登录页
      NProgress.done()
    }
  }
})

router.afterEach(() => {
  NProgress.done()
})

// 处理动态title
const handleMetaTitle = (to) => {
  const { name, params } = to
  if (name === 'TenantData') { // 租户
    to.meta.title = `${dealText(params.tenantId)}租户`
  }if (name === 'TenantServiceData') { // 租户
    to.meta.title = `${dealText(params.id)}服务订单`
  } else if (name === 'BaseProcessData') { // 流程
    to.meta.title = `${dealText(params.flowId)}流程`
  } else if (name === 'BaseMessageData') { // 消息模板
    to.meta.title = `${dealText(params.messageId)}消息模板`
  } else if (name === 'SystemUserEdit') { // 用户管理
    to.meta.title = `${dealText(params.userId)}用户`
  }
}

const dealText = (id) => {
  const dealId = parseInt(id)
  if (dealId > 0) {
    return '修改'
  } else if (dealId === 0) {
    return '新增'
  }
  return ''
}
