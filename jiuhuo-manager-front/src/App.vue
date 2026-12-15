<template>
  <router-view v-if="isRouterAlive" />
</template>

<script setup>
import useSettingsStore from '@/store/modules/settings'
import { handleThemeStyle } from '@/utils/theme'
import { provide } from 'vue'
const isRouterAlive = ref(true)
provide('reload', () => {
  isRouterAlive.value = false
  nextTick(() => {
    isRouterAlive.value = true
  })
})
onMounted(() => {
  nextTick(() => {
    document.documentElement.style.setProperty('--el-menu-item-height', '40px')
    document.documentElement.style.setProperty('--el-menu-sub-item-height', '40px')
    // 初始化主题样式
    handleThemeStyle(useSettingsStore().theme)
  })
})
</script>
