<template>
  <span :class="filePath?['C3481E3','pointer']:[]" @click.stop="openDetail">{{ isState?props.text:props.text==='查看' ? '-' : props.text }}</span>
</template>
<script setup>
import { checkPermi } from '@/utils/permission'
// import { useFile } from '@/store/modules/fileHttpUrl'
import { copyAndGetApi, fileCopyAndGetApi } from '@/api/file'
// eslint-disable-next-line no-unused-vars
import { Base64 } from 'js-base64'
import router from '@/router'

const props = defineProps({
  permission: {
    type: String,
    default: '',
  },
  text: {
    type: String,
    default: '',
  },
  filePath: {
    type: String,
    default: '',
  },
  fileRealName: {
    type: String,
    default: '',
  },
  fileId: {
    type: String,
    default: ''
  },
  isNewWindow: {
    type: Boolean,
    default: false
  },
  item: {
    type: Object,
    default: () => {}
  }
})
// const emits = defineEmits(['LinkClick'])
const { proxy } = getCurrentInstance()
// const fileData = useFile()
const isState = ref(true)
const changeInit = () => {
  if (props.permission) isState.value = checkPermi([props.permission])
}
const openDetail = () => {
  console.log(props.item, 123456)
  if (!props.filePath || !isState.value || !props.fileId) return
  const arr = props.filePath.split('.') || []
  const ext = arr.pop() || ''
  const pdf = ['pdf']
  const image = ['png', 'jpg', 'jpeg', 'gif', 'webp', 'bmp']
  const excel = ['xls', 'xlsx']
  const word = ['doc', 'docx']
  const txt = ['txt']
  const ppt = ['ppt', 'pptx']
  const fileExt = ext.toLocaleLowerCase()
  if (pdf.indexOf(fileExt) !== -1) {
    getCopyAndGetPath('pdf')
  } else if (image.indexOf(fileExt) !== -1) {
    imagePreview()
  } else if (excel.indexOf(fileExt) !== -1 || word.indexOf(fileExt) !== -1 || ppt.indexOf(fileExt) !== -1) {
    getCopyAndGetPath('office')
  } else if (txt.indexOf(fileExt) !== -1) {
    txtPreview()
  } else {
    proxy.$modal.msgWarning('暂不支持预览')
  }
}

onMounted(() => {
  changeInit()
})

const getCopyAndGetPath = (state) => {
  let relatedId = ''
  if (props.item.id) {
    relatedId = props.item.id
  }
  if (props.item.relatedId) {
    relatedId = props.item.relatedId
  }
  if (relatedId) {
    copyAndGetApi(relatedId).then(res => {
      const path = res.data || ''
      if (state === 'pdf') {
        commonPreview(path)
      } else {
        wordPreview(path)
      }
    })
  } else {
    const fileRealName = props.fileRealName || props.text
    fileCopyAndGetApi(props.fileId, fileRealName).then(res => {
      const path = res.data || ''
      if (state === 'pdf') {
        commonPreview(path)
      } else {
        wordPreview(path)
      }
    })
  }
}

// 图片预览
const imagePreview = () => {
  const html = `
    <!DOCTYPE html>
      <html>
        <body
          style="display: flex;
          justify-content: center;
          align-items: center;"
        >
          <img src='${props.filePath}' style="max-width: 90%;" />
        </body>
      </html>`
  if (props.isNewWindow) {
    window.open('', '', getSpecs(), true).document.write(html)
  } else {
    window.open().document.write(html)
  }
}

// 常用预览
// eslint-disable-next-line no-unused-vars
const commonPreview = (path) => {
  if (props.isNewWindow) {
    window.open(path, '', getSpecs(), true)
  } else {
    window.open(path)
  }
}

// PDF预览
// eslint-disable-next-line no-unused-vars
const pdfPreview = (path) => {
  if (props.isNewWindow) {
    window.open(path, '', getSpecs(), true)
  } else {
    const config = { name: 'BasePreview', query: { filePath: path, fileRealName: props.fileRealName || props.text, previewType: '1' }}
    const routeUrl = router.resolve(config)
    window.open(routeUrl.href)
  }
}

// Word、Excel预览
const wordPreview = (path) => {
  if (props.isNewWindow) {
    window.open(`https://view.officeapps.live.com/op/view.aspx?src=${path}`, '', getSpecs(), true)
  } else {
    // window.open(`https://view.officeapps.live.com/op/view.aspx?src=${path}`)
    const previewPath = `https://view.officeapps.live.com/op/view.aspx?src=${path}`
    const config = { name: 'BasePreview', query: { filePath: previewPath, fileRealName: props.fileRealName || props.text, previewType: '2' }}
    const routeUrl = router.resolve(config)
    window.open(routeUrl.href)
  }
}

// txt预览
// eslint-disable-next-line no-unused-vars
const txtPreview = () => {
  documentPreview('text/plain;charset=utf-8')
}

// 文档本地预览
const documentPreview = (type) => {
  try {
    const x = new window.XMLHttpRequest()
    // const path = encodeURIComponent(props.filePath)
    // const url = props.filePath.replace('%3A%2F%2F', '://').replace('%2F', '/')
    x.open('GET', props.filePath, true)
    x.responseType = 'blob'
    x.onload = () => {
      const pdfFile = window.URL.createObjectURL(
        new Blob([x.response], { type })
      )
      if (props.isNewWindow) {
        window.open(pdfFile, '', getSpecs(), true)
      } else {
        window.open(pdfFile)
      }
    }
    x.send()
  } catch (error) {
    throw new Error(error)
  }
}

// 获取打开新窗口specs
const getSpecs = () => {
  const windowW = window.innerWidth || document.documentElement.clientWidth || document.body.clientWidth
  const windowH = window.innerHeight || document.documentElement.clientHeight || document.body.clientHeight
  const specs = `width=${windowW},height=${windowH},left=${windowW * 0.1},top=${windowH * 0.1}`
  return specs
}

defineExpose({
  openDetail
})
</script>
<style lang="scss" scoped></style>
