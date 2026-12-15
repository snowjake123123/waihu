import { createApp } from 'vue'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import './styles/index.scss'
import WhTenantSelect from './components/WhTenantSelect.vue'
import WhOrgSelect from './components/WhOrgSelect.vue'
import { loadDict } from './utils/wh-dict'
import { permDirective } from './utils/perm'
import { initTheme } from './theme/themes'

// 先挂上次选择的皮肤，避免刷新时先闪默认主题
initTheme()

const app = createApp(App)
app.use(ElementPlus, { locale: zhCn })
app.use(router)
app.component('WhTenantSelect', WhTenantSelect)
app.component('WhOrgSelect', WhOrgSelect)
app.directive('perm', permDirective)

// 图标全局注册：部分页面在模板中直接使用 <Phone /> 等组件却未局部注册，
// 不注册会被当成原生标签渲染成空白，这里统一兜底
for (const [name, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(name, component)
}

app.mount('#app')

// 租户与组织字典提前加载，保证纯展示页面也能按名称渲染
router.isReady().then(() => loadDict())
