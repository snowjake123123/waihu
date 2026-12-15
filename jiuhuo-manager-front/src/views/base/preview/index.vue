<template>
  <div v-if="previewType === '2' || currentDevice" :class="['pdf-box', { 'special-box': previewType === '2' }]">
    <div class="pdf-download" @click="downloadFile">下载</div>
  </div>
  <div v-if="previewType === '1' && !currentDevice" class="pdf-navbar">
    <div class="pdf-text" :title="fileRealName">{{ fileRealName }}</div>
    <div class="btn-flex">
      <div class="btn" @click="downloadFile">
        <svg-icon icon-class="download" class="svg" />
      </div>
      <div class="btn" @click="printFile">
        <svg-icon icon-class="print" class="svg" />
      </div>
    </div>
    <input ref="inputRef" v-model="test" type="text" style="display: none" />
  </div>
  <iframe ref="iframeRef" frameborder="0" scrolling="no" width="100%" height="100%" :src="filePath"></iframe>
</template>

<script setup name="BasePreview">
import { useRoute } from 'vue-router'
import { downloadFileLocal } from '@/utils/util'

const route = useRoute()
const filePath = ref(route.query && route.query.filePath)
const fileRealName = ref(route.query && route.query.fileRealName)
const previewType = ref(route.query && route.query.previewType)
const currentDevice = ref(false)
const iframeRef = ref()
const isBrowser = () => {
  const userAgent = navigator.userAgent
  // console.log(userAgent)
  if (!userAgent.includes('Chrome') && userAgent.includes('Safari')) {
    currentDevice.value = true
    return
  }
  currentDevice.value = false
}
onMounted(() => {
  isBrowser()
  document.title = fileRealName.value
})
const downloadFile = () => {
  const a = document.createElement('a')
  a.href = filePath.value
  if (previewType.value === '2') {
    const fileUrl = filePath.value.split('src=')[1]
    downloadFileLocal(fileUrl, fileRealName.value)
    return
  }
  a.download = fileRealName.value
  a.click()
  a.remove()
}
const printFile = () => {
  iframeRef.value.contentWindow.print()
}
</script>

<style lang="scss">
body {
  overflow: hidden;
}
.pdf-box {
  position: absolute;
  display: flex;
  top: 70px;
  right: 38px;
  &.special-box {
    top: 8px;
    right: 75px;
  }
}
.pdf-download {
  width: 100px;
  height: 34px;
  line-height: 34px;
  cursor: pointer;
  color: #2F3446;
  font-size: 12px;
  text-align: center;
  box-shadow: 2px 4px 10px 1px rgba(0,0,0,0.1608);
  border-radius: 3px 3px 3px 3px;
  border: 1px solid #BCC0D0;
  background: #FFFFFF;
  &:hover, &:focus {
    box-shadow: none;
  }
}
.iframe-box {
  print-color-adjust: exact;
  -webkit-print-color-adjust: exact;
}
.pdf-navbar {
  width: 100%;
  height: 55px;
  background-color: rgba(50, 54, 57);
  box-shadow: rgba(0, 0, 0, 0.09) 0px 2px 1px, rgba(0, 0, 0, 0.09) 0px 4px 2px, rgba(0, 0, 0, 0.09) 0px 8px 4px, rgba(0, 0, 0, 0.09) 0px 16px 8px, rgba(0, 0, 0, 0.09) 0px 32px 16px;
  padding: 0 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  .pdf-text {
    color: #fff;
    font-weight: bold;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    max-width: 50%;
  }
  .btn-flex {
    display: flex;
    margin-right: 5px;
    .btn {
      cursor: pointer;
      width: 33px;
      height: 33px;
      display: flex;
      justify-content: center;
      align-items: center;
      border-radius: 50%;
      margin-right: 5px;
      &:hover {
        background-color: rgba(255, 255, 255, .1);
      }
    }
  }
  .svg {
    color: #fff;
    font-size: 17px;
  }
}
</style>
