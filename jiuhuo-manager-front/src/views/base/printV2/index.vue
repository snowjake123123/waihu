<!--
  打印模板（新）：久火云印的预置模板（用户 2026-11-05 定）。
  - 点菜单进来就在新标签页打开久火云印设计器（浏览器拦截新窗口时，点页面上的按钮再开）；
  - 页面本身只是一个入口：说明正在哪里设计、几条要点，不放表格（用户 2026-11-05：原来的说明页太丑）。
  新标签页要在点击当下同步打开（浏览器才不拦）：先打开加载页 public/print-loading.html，拿到地址再跳转，失败时加载页显示原因。
-->
<template>
  <div class="pv2">
    <section class="pv2-hero">
      <div class="pv2-mark" aria-hidden="true">
        <svg viewBox="0 0 48 48" fill="none"><rect x="9" y="5" width="30" height="38" rx="4" fill="#fff" /><rect x="14" y="11" width="13" height="3" rx="1.5" fill="#bcd6fb" /><rect x="14" y="18" width="20" height="2" rx="1" fill="#e3edfb" /><rect x="14" y="23" width="20" height="8" rx="1.5" fill="#d6e6fd" /><rect x="14" y="34" width="11" height="2" rx="1" fill="#e3edfb" /><circle cx="31" cy="35" r="4.5" stroke="#e05a4f" stroke-width="1.6" /></svg>
      </div>
      <div class="pv2-main">
        <div class="pv2-eyebrow">久火云印 · 预置模板</div>
        <h2 class="pv2-title">打印模板<span class="pv2-badge">新</span></h2>
        <p class="pv2-lede">设计所有组织共用的标准打印模板。组织可以直接用它打印、设为默认，也可以复制一份再改。</p>
        <div class="pv2-actions">
          <el-button type="primary" size="large" :loading="opening" @click="openDesigner">
            {{ opened ? '再次打开设计器' : '打开设计器' }}
          </el-button>
          <a v-if="link" class="pv2-link" :href="link" target="_blank" rel="noopener" @click="linkUsed">在新标签页打开 →</a>
          <span v-if="status" class="pv2-status" :class="'is-' + status.type">{{ status.text }}</span>
        </div>
      </div>
    </section>

    <section class="pv2-points">
      <div v-for="p in points" :key="p.title" class="pv2-point">
        <div class="pv2-point-title">{{ p.title }}</div>
        <div class="pv2-point-text">{{ p.text }}</div>
      </div>
    </section>

    <p class="pv2-foot">设计器打开后空闲 2 小时、最长 12 小时失效，失效后回到这里重新打开。旧版模板仍在「打印模板（旧）」里维护。</p>
  </div>
</template>

<script setup name="BasePrintV2">
import { onMounted, ref } from 'vue'
import { printV2DesignerUrl } from '@/api/base/printV2'
import { openPrintTab } from '@/utils/printLoading'

const opening = ref(false)
const opened = ref(false)
const status = ref(null)
// 浏览器不让脚本开新窗口时，给一个真链接（点链接开新标签页不会被拦）；票据只能用一次，点过就收起
const link = ref('')

const points = [
  { title: '先草稿，后发布', text: '新建和修改都是草稿，组织看不到；发布后所有组织马上能用，组织复制出去的模板不受影响。' },
  { title: '示例数据预览', text: '这里没有业务单据，预览、打印测试和导出都用按字段生成的示例数据，只用来看版面。' },
  { title: '平台默认', text: '「设为默认」设的是平台默认：组织没设自己的默认模板时，打印就用它。' },
  { title: '环境之间搬模板', text: '设计器里「导出模板」下载文件，到另一个环境新建模板时选「导入模板文件」。' }
]

async function openDesigner() {
  if (opening.value) return
  // 点击当下先打开加载页（地址栏是正常地址），拿到设计器地址再跳转
  const tab = openPrintTab('design')
  opening.value = true
  status.value = null
  link.value = ''
  try {
    const res = await printV2DesignerUrl()
    const url = res?.data?.url
    if (!url) throw new Error(res?.msg || '没有拿到设计器地址')
    if (tab.blocked) {
      link.value = url
      status.value = { type: 'warn', text: '浏览器拦截了自动打开，请点左边的链接' }
    } else {
      tab.go(url)
      opened.value = true
      status.value = { type: 'ok', text: '已在新标签页打开' }
    }
  } catch (e) {
    // 接口报错时请求拦截器已经提示过；加载页里也显示原因
    const reason = e && typeof e === 'object' ? (e.msg || e.message) : undefined
    tab.fail(reason)
    status.value = { type: 'warn', text: reason || '打开失败，请稍后再试' }
  } finally {
    opening.value = false
  }
}

function linkUsed() {
  setTimeout(() => {
    link.value = ''
    opened.value = true
    status.value = { type: 'ok', text: '已在新标签页打开' }
  })
}

// 点菜单进来直接打开（点击后很短时间内浏览器允许打开新窗口；不允许时提示手动点按钮）
onMounted(openDesigner)
</script>

<style scoped>
/* 用户 2026-11-06：内容太小。铺满内容区，字号和间距按大屏放大 */
.pv2 { padding: 24px 28px 40px; }
.pv2-hero { display: flex; gap: 40px; align-items: center; padding: 48px 56px; border-radius: 16px; background: linear-gradient(135deg, #f1f7ff 0%, #ffffff 65%); border: 1px solid #e3ecf8; }
.pv2-mark { flex: none; width: 132px; height: 132px; border-radius: 30px; background: linear-gradient(160deg, #2f7cf6, #1557c9); display: grid; place-items: center; box-shadow: 0 14px 32px rgba(21, 87, 201, .22); }
.pv2-mark svg { width: 84px; height: 84px; }
.pv2-main { min-width: 0; flex: 1; }
.pv2-eyebrow { font-size: 15px; letter-spacing: .08em; color: #2f7cf6; font-weight: 600; }
.pv2-title { margin: 10px 0 14px; font-size: 34px; font-weight: 600; color: #1d2433; display: flex; align-items: center; gap: 12px; }
.pv2-badge { font-size: 15px; font-weight: 500; line-height: 24px; padding: 0 9px; border-radius: 5px; background: #409eff; color: #fff; }
.pv2-lede { margin: 0; color: #5b6475; font-size: 17px; line-height: 1.8; max-width: 860px; }
.pv2-actions { margin-top: 28px; display: flex; align-items: center; gap: 18px; flex-wrap: wrap; }
.pv2-actions :deep(.el-button) { height: 46px; padding: 0 28px; font-size: 16px; border-radius: 8px; }
.pv2-status { font-size: 15px; }
.pv2-link { font-size: 16px; font-weight: 600; color: #2f7cf6; text-decoration: none; }
.pv2-link:hover { text-decoration: underline; }
.pv2-status.is-ok { color: #2f9e64; }
.pv2-status.is-warn { color: #c27c0e; }
.pv2-points { margin-top: 24px; display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 20px; }
.pv2-point { padding: 26px 28px; border-radius: 14px; background: #fff; border: 1px solid #ebeef5; }
.pv2-point-title { font-size: 18px; font-weight: 600; color: #1d2433; margin-bottom: 10px; }
.pv2-point-text { font-size: 15px; color: #6b7385; line-height: 1.8; }
.pv2-foot { margin: 22px 4px 0; color: #9aa1ad; font-size: 14px; }
@media (max-width: 1280px) { .pv2-points { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 760px) { .pv2-hero { flex-direction: column; align-items: flex-start; padding: 28px; } .pv2-points { grid-template-columns: minmax(0, 1fr); } }
</style>
