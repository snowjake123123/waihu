import { createApp } from 'vue'
import Cookies from 'js-cookie'
import ElementPlus from 'element-plus'
import locale from 'element-plus/lib/locale/lang/zh-cn' // 中文语言
import 'element-plus/theme-chalk/index.css'
import '@/assets/styles/index.scss' // global css
import App from './App'
import store from './store'
import router from './router'
import directive from './directive' // directive

// 注册指令
import plugins from './plugins' // plugins

// svg图标
import 'virtual:svg-icons-register'
import SvgIcon from '@/components/SvgIcon'
import elementIcons from '@/components/SvgIcon/svgicon'

import { resetForm, formatMoney, moneyToNumber } from '@/utils/util'

import './permission' // permission control

import { useDict } from '@/utils/dict'

// 分页组件
import Pagination from '@/components/Pagination'
// 顶部操作按钮
import ActionMenu from '@/components/ActionMenu'
// 金额/小数输入框
import AmountInput from '@/components/AmountInput'
// 表格下拉选择
import TableSelect from '@/components/TableSelect'

const app = createApp(App)

// 全局方法挂载
app.config.globalProperties.useDict = useDict
app.config.globalProperties.resetForm = resetForm
// 金额格式化
app.config.globalProperties.formatMoney = formatMoney
app.config.globalProperties.moneyToNumber = moneyToNumber

// 全局组件挂载
app.component('Pagination', Pagination)
app.component('svg-icon', SvgIcon)
app.component('ActionMenu', ActionMenu)
app.component('AmountInput', AmountInput)
app.component('TableSelect', TableSelect)

app.use(router)
app.use(store)
app.use(plugins)
app.use(elementIcons)

directive(app)

// 使用element-plus 并且设置全局的大小
app.use(ElementPlus, {
  locale: locale,
  // 支持 large、default、small
  size: Cookies.get('size') || 'default'
})

app.mount('#app')
