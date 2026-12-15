<template>
  <div class="wrap">
    <div class="design">
      <el-row style="margin-bottom: 10px;">
        <el-col :span="23">
          <el-button-group>
            <el-button v-for="(value, type) in paperTypes" :key="type" :type="curPaperType === type ? 'primary' : ''" @click="setPaper(type, value)">
              {{ type }}
            </el-button>
            <el-popover ref="popOver" placement="bottom-start" title="设置纸张宽高(单位：mm)" trigger="click" :width="300">
              <template #reference>
                <el-button :type="curPaperType === 'other' ? 'primary' : ''">自定义纸张</el-button>
              </template>
              <el-row>
                <el-col :span="11">
                  <el-input-number v-model="paperWidth" :min="0" controls-position="right" placeholder="宽" style="width: 100%;" />
                </el-col>
                <el-col :span="2">
                  <div style="line-height: 32px;text-align: center;">~</div>
                </el-col>
                <el-col :span="11">
                  <el-input-number v-model="paperHeight" :min="0" controls-position="right" placeholder="高" style="width: 100%;" />
                </el-col>
              </el-row>
              <el-button type="primary" style="margin-top: 15px;width: 100%" @click="customPaperOk">确定</el-button>
            </el-popover>
          </el-button-group>
          <el-button-group style="margin-left: 20px;">
            <el-button type="primary" :icon="RefreshLeft" @click="unDo">撤销</el-button>
            <el-button type="primary" @click="reDo">重做<el-icon class="el-icon--right"><RefreshRight /></el-icon></el-button>
            <el-button type="primary" :icon="View" @click="preview">预览</el-button>
            <!-- <el-button type="primary" :icon="Printer" @click="print">打印</el-button>
            <el-button type="primary" :icon="Document" @click="exportPDF">导出PDF</el-button> -->
            <el-popover ref="popoverClear" placement="bottom" trigger="click" :width="180">
              <p>确定清空所有的编辑？</p>
              <div style="text-align: center;">
                <el-button size="small" text @click="cancelClear">取消</el-button>
                <el-button size="small" type="danger" @click="clear">确定</el-button>
              </div>
              <template #reference>
                <el-button type="danger">清空<el-icon class="el-icon--right"><Close /></el-icon></el-button>
              </template>
            </el-popover>
          </el-button-group>
          <el-button-group style="margin-left: 20px;">
            <el-button type="primary" :disabled="disableBind" :icon="Link" @click="bindingField">绑定字段</el-button>
            <el-button type="primary" :disabled="tableDisableBind" :icon="Grid" @click="bindingTableField">绑定表格</el-button>
            <el-button type="primary" :disabled="imgDisableUpload" :icon="Link" @click="uploadImage">上传图片</el-button>
          </el-button-group>
          <el-button-group style="margin-left: 20px;">
            <el-button type="primary" :icon="Wallet" @click="saveDesign(0)">保存</el-button>
            <el-button type="primary" :icon="CircleClose" @click="saveDesign(1)">保存并关闭</el-button>
          </el-button-group>
          <input ref="fileInputRef" type="file" style="display: none;" :accept="getFileTypeSuggest(imgExts)" @change="fileChange" />
        </el-col>
        <el-col :span="1">
          <el-button :icon="Close" size="small" circle style="float: right;" @click="cancelDesign" />
        </el-col>
      </el-row>
      <el-row :gutter="10">
        <el-col :span="4">
          <el-card class="card" style="height: 100%;">
            <el-row>
              <el-col :span="24" class="rect-printElement-types hiprintEpContainer">
              </el-col>
            </el-row>
          </el-card>
        </el-col>
        <el-col :span="14">
          <el-scrollbar :height="height - 80">
            <el-card class="card" style="height: 100%;">
              <div id="hiprint-printTemplate" class="hiprint-printTemplate"></div>
            </el-card>
          </el-scrollbar>
        </el-col>
        <el-col :span="6" class="params_setting_container">
          <el-card class="card" style="height: 100%;">
            <el-row class="hinnn-layout-sider">
              <div id="PrintElementOptionSetting"></div>
            </el-row>
          </el-card>
        </el-col>
      </el-row>
    </div>
    <!-- 预览打印模板 -->
    <el-dialog
      v-model="previewShow"
      :width="curPaperType === 'other' ? paperWidth * 3.779 + 40 : paperTypes[curPaperType].width * 3.779 + 40"
      class="jh-dialog"
    >
      <template #header>
        <div class="title"><span />预览</div>
      </template>
      <el-scrollbar :height="height * 0.6">
        <div id="preview_content_custom"></div>
      </el-scrollbar>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="previewShow = false">取消</el-button>
          <el-button type="primary" @click="previewShow = false">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 打印模板绑定字段 -->
    <el-dialog v-model="showBind" width="45%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelBind">
      <template #header>
        <div class="title"><span />{{ bindType === 'table' ? '绑定表格' : '绑定字段' }}</div>
      </template>
      <div class="bindField">
        <el-tabs v-model="fieldParams.dataId" class="tab" style="width: 100%" @tab-click="handleTabClick">
          <el-tab-pane v-for="item in dataList" :key="item.templateDataId" :label="item.dataName" :name="item.templateDataId"></el-tab-pane>
        </el-tabs>
        <el-table ref="fieldTableRef" :data="fieldList" :height="500" row-key="dataColumnId" :tree-props="{ children: 'children'}" @cell-click="handleCellClick">
          <el-table-column type="index" label="行号" width="80">
            <template #default="scope">
              <el-radio v-model="bindValue" :label="`${scope.row.dataColumnId},${scope.row.columnCode},${scope.row.columnName}`" :disabled="(scope.row.isArray && bindType !== 'table') || scope.row.children && scope.row.children.length > 0">{{ scope.$index + 1 }}</el-radio>
            </template>
          </el-table-column>
          <el-table-column label="字段名称" prop="columnName" />
          <el-table-column label="字段值" prop="columnCode" :min-width="220" show-overflow-tooltip />
        </el-table>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelBind">取消</el-button>
          <el-button type="primary" @click="bindingConfrim">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { hiprint } from './hiprint'
import provide from './providers'
import printData from './print-data'
import {
  RefreshRight,
  RefreshLeft,
  View,
  Close,
  Link,
  // Document,
  // Printer,
  Wallet,
  CircleClose,
  Grid
} from '@element-plus/icons-vue'
import { useWindowSize } from '@vueuse/core'
import { useRoute } from 'vue-router'
import {
  updatePrint,
  queryPrintDetail,
  querySourceByBillId,
  queryFieldBySource,
} from '@/api/base/print'
import { uploadFile } from '@/api/file'
import { handleUploadFlie, getFileTypeSuggest } from '@/utils/fileUpload'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'

const handleFile = new FileHandle()
const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const route = useRoute()
const billId = ref('')
const templateInfo = ref({})
const templateId = route.params && route.params.templateId
const paperTypes = {
  'A3': {
    width: 420,
    height: 296.6
  },
  'A4': {
    width: 210,
    height: 296.6
  },
  'A5': {
    width: 210,
    height: 147.6
  },
  'B3': {
    width: 500,
    height: 352.6
  },
  'B4': {
    width: 250,
    height: 352.6
  },
  'B5': {
    width: 250,
    height: 175.6
  }
}
let hiprintTemplate = null
const curPaperType = ref('A4') // 纸张类型
const previewShow = ref(false) // 是否显示预览
const paperWidth = ref(210) // 自定义纸张宽
const paperHeight = ref(80) // 自定义纸张高
const currentElement = ref({})
const isSave = ref(false)
// 绑定字段
const fieldList = ref([]) // 全部字段
const disableBind = ref(true)
const showBind = ref(false)
const bindValue = ref('')
const dataList = ref([])
const fieldTableRef = ref()
const tableDisableBind = ref(true)
const fieldParams = reactive({
  type: 0,
  columnCode: null,
  dataId: ''
})
const bindType = ref('')
const imgDisableUpload = ref(true)
const fileInputRef = ref()
const bindFlag = ref(-1) // 1-绑定字段 2-绑定表格

onMounted(() => {
  window.addEventListener('beforeunload', function(event) {
    if (isSave.value) {
      return
    }
    event.preventDefault()
    event.returnValue = ''
  })

  if (templateId) {
    getTemplateDetail()
  }
})

onUnmounted(() => {
  window.removeEventListener('beforeunload')
})

// useEventListener(window, 'beforeunload', (event) => {
//   if (isSave.value) {
//     return
//   }
//   event.preventDefault()
//   event.returnValue = ''
// })

// 查询打印模板详情
const getTemplateDetail = () => {
  queryPrintDetail(templateId).then(res => {
    const { data } = res
    billId.value = data.billId
    templateInfo.value = data
    templateInfo.value.billName = data.billName || ''
    const templateContent = data.templateContent || '{}'
    isSave.value = false
    getAllSourceData()
    initPrint(templateContent)
    const jsonContent = JSON.parse(templateContent)
    if (jsonContent && jsonContent.panels) {
      const item = jsonContent.panels[0]
      const w = item.width
      const h = item.height
      let flag = false
      for (const key in paperTypes) {
        const i = paperTypes[key]
        if (w === i.width && h === i.height) {
          curPaperType.value = key
          flag = true
        }
      }
      if (!flag) {
        curPaperType.value = 'other'
        paperWidth.value = w
        paperHeight.value = h
      }
    }
  })
}

// 查询数据源
const getAllSourceData = () => {
  querySourceByBillId(billId.value).then(res => {
    const { data = [] } = res
    dataList.value = data
  })
}

// 初始化hiprint
const initPrint = (templateContent) => {
  hiprint.init({
    providers: [provide.f]
  })
  $('.hiprintEpContainer').empty()
  hiprint.PrintElementTypeManager.build('.hiprintEpContainer', 'bProviderModule')
  $('#hiprint-printTemplate').empty()
  hiprintTemplate = new hiprint.PrintTemplate({
    template: JSON.parse(templateContent),
    dataMode: 1, // 1:getJson 其他：getJsonTid
    history: true, // 是否需要撤销重做功能
    // onDataChanged: (type, json) => {
    // console.log(type); // 新增、移动、删除、修改(参数调整)、大小、旋转
    // console.log(json); // 返回 template
    // },
    settingContainer: '#PrintElementOptionSetting',
    paginationContainer: '.hiprint-printPagination'
  })
  hiprintTemplate.design('#hiprint-printTemplate')
  window.hinnn.event.on(hiprintTemplate.getPrintElementSelectEventKey(), function(t) {
    if (t) {
      currentElement.value = t
      bindType.value = t.printElement.printElementType.type
      if (bindType.value === 'hline' || bindType.value === 'vline' || bindType.value === 'rect' || bindType.value === 'oval') {
        disableBind.value = true
      } else {
        disableBind.value = false
      }
      if (bindType.value === 'table') {
        tableDisableBind.value = false
      } else {
        tableDisableBind.value = true
      }
      if (bindType.value === 'image' && !t.printElement.options.field) {
        imgDisableUpload.value = false
      } else {
        imgDisableUpload.value = true
      }
    }
  })
  $('#hiprint-printTemplate').click(() => {
    disableBind.value = true
    tableDisableBind.value = true
    imgDisableUpload.value = true
    $('td').removeClass('selected')
  })
}

/**
* 设置纸张大小
*/
const setPaper = (type, value) => {
  curPaperType.value = type
  hiprintTemplate.setPaper(value.width, value.height)
}

// 取消设计模板
const cancelDesign = () => {
  resetDesign()
}

// 保存模板设计
const saveDesign = (flag) => {
  const json = hiprintTemplate.getJson()
  if (json && json.panels[0].printElements.length === 0) {
    proxy.$modal.msgWarning('请先设计模板内容！')
    return
  }
  const designStr = JSON.stringify(json)
  setfileList(designStr)
  const d = {
    ...templateInfo.value,
    billId: billId.value,
    templateId,
    templateContent: designStr,
    fileReq: [handleFile.getFileData({ isRelated: true, objId: templateId, objType: fileObjTypeEnum.PRINT_TEMPLATE.value })]
  }
  fileInfo.value = []
  updatePrint(d).then(() => {
    handleFile.resetFile()
    proxy.$modal.msgSuccess('保存成功')
    isSave.value = true
    if (flag) {
      setTimeout(() => {
        resetDesign()
      }, 1000)
    }
  })
}

const setfileList = (data) => {
  const pathList = []
  const obj = JSON.parse(data)
  if (obj.panels.length <= 0) {
    return
  }
  obj.panels[0].printElements.forEach(item => {
    if (item.printElementType.type === 'image') {
      pathList.push(item.options.src)
    }
  })
  const list = fileInfo.value.filter(item => pathList.includes(item.filePath))
  handleFile.setAddFile(list)
}

// 重置模板设计
const resetDesign = () => {
  currentElement.value = {}
  disableBind.value = true
  tableDisableBind.value = true
  window.close()
}

// 撤销
const unDo = () => {
  hiprintTemplate.undo()
}

// 重做
const reDo = () => {
  hiprintTemplate.redo()
}

// 自定义纸张大小确定
const customPaperOk = () => {
  if (parseInt(paperWidth.value) <= 0) {
    proxy.$modal.msgWarning('请输入正确的宽')
    return
  }
  if (parseInt(paperHeight.value) <= 0) {
    proxy.$modal.msgWarning('请输入正确的高')
    return
  }
  setPaper('other', { width: paperWidth.value, height: paperHeight.value })
  proxy.$refs.popOver.hide()
}

// 清空
const clear = () => {
  hiprintTemplate.clear()
  currentElement.value = {}
  disableBind.value = true
  tableDisableBind.value = true
  proxy.$refs.popoverClear.hide()
}

// 取消清空
const cancelClear = () => {
  proxy.$refs.popoverClear.hide()
}

/** ******************************************绑定字段************************************/

// 绑定字段
const bindingField = () => {
  if (dataList.value.length === 0) {
    proxy.$modal.msgWarning('无可绑定字段！')
    return
  }
  const options = currentElement.value.printElement.options
  if (bindType.value === 'table') {
    if (options.field) { // 已绑定表格
      fieldParams.columnCode = options.field
      fieldParams.type = 0
    } else {
      fieldParams.columnCode = ''
      fieldParams.type = 2
      proxy.$modal.msgWarning('请先绑定表格！')
      return
    }
  } else {
    fieldParams.columnCode = ''
    fieldParams.type = 1
    if (options.field) {
      bindValue.value = `${options.fieldId},${options.field}`
    }
  }
  const item = dataList.value[0]
  fieldParams.dataId = item.templateDataId
  getFieldList()
  showBind.value = true
  bindFlag.value = 1
}

// 绑定表格
const bindingTableField = () => {
  if (bindType.value !== 'table') {
    return
  }
  if (dataList.value.length === 0) {
    proxy.$modal.msgWarning('无可绑定字段！')
    return
  }
  fieldParams.columnCode = ''
  fieldParams.type = 2
  const item = dataList.value[0]
  fieldParams.dataId = item.templateDataId
  getFieldList()
  showBind.value = true
  bindFlag.value = 2
}

// 上传图片
const uploadImage = () => {
  fileInputRef.value.click()
}

// 选择文件回调
const imgExts = ['png', 'jpg', 'jpeg', 'gif', 'bmp']
const fileInfo = ref([])
const fileChange = (event) => {
  const file = event.target.files[0]
  const fileName = file.name.split('.')
  const fileExt = fileName[fileName.length - 1]
  const isTypeOk = imgExts.indexOf(fileExt.toLowerCase()) >= 0
  if (!isTypeOk) {
    proxy.$modal.msgWarning(`附件格式不正确, 请上传${imgExts.join('/')}格式附件！`)
    return false
  }
  const isLt = file.size / 1024 / 1024 <= 100
  if (!isLt) {
    proxy.$modal.msgWarning(`上传文件大小不能超过 100MB!`)
    return false
  }
  const formData = new FormData()
  formData.append('file', file)
  formData.append('objType', fileObjTypeEnum.PRINT_TEMPLATE.value)
  handleUploadFlie([file], fileObjTypeEnum.PRINT_TEMPLATE.value).then(res => {
    const data = res[0]
    fileInfo.value.push(data)
    const options = currentElement.value.printElement.options
    options.src = data.filePath || ''
    const json = hiprintTemplate.getJson()
    hiprintTemplate.update(json)
    $('#PrintElementOptionSetting').html('')
    $('td').removeClass('selected')
  })
}

// 根据数据源查询字段列表
const getFieldList = () => {
  queryFieldBySource(fieldParams).then(res => {
    const { data = [] } = res
    fieldList.value = data
  })
}

// 数据源tab切换
const handleTabClick = (tab) => {
  fieldParams.dataId = tab.props.name
  getFieldList()
}

// 绑定字段取消
const cancelBind = () => {
  showBind.value = false
  bindValue.value = ''
  fieldParams.type = 0
  fieldParams.dataId = ''
  fieldParams.columnCode = null
  fieldList.value = []
  bindFlag.value = -1
}

// 绑定字段/绑定表格点击确定
const bindingConfrim = () => {
  if (!bindValue.value) {
    proxy.$modal.msgWarning('请选择字段')
    return
  }
  const array = bindValue.value.split(',')
  if (!array || array.length < 1) {
    return
  }
  const options = currentElement.value.printElement.options
  if (bindType.value === 'table') {
    if (options.field) {
      if (bindFlag.value === 2) {
        options.fieldId = array[0]
        options.field = array[1]
      }
      if (currentElement.value.customOptionsInput && currentElement.value.customOptionsInput.length > 0) {
        const inputs = currentElement.value.customOptionsInput
        inputs[0].options.fieldId = array[0]
        inputs[0].options.field = array[1]
      }
    } else {
      options.fieldId = array[0]
      options.field = array[1]
    }
  } else {
    options.fieldId = array[0]
    options.field = array[1]
    options.testData = array[2]
  }
  const json = hiprintTemplate.getJson()
  hiprintTemplate.update(json)
  $('#PrintElementOptionSetting').html('')
  $('td').removeClass('selected')
  disableBind.value = true
  tableDisableBind.value = true
  bindType.value = ''
  cancelBind()
}

// 绑定字段cell点击
const handleCellClick = (row, column) => {
  const arr = ['columnName', 'columnCode']
  if (arr.indexOf(column.property) !== -1) {
    fieldTableRef.value.toggleRowExpansion(row)
  }
}

// 预览
const preview = () => {
  const json = hiprintTemplate.getJson()
  if (json.panels[0].printElements.length === 0) {
    return
  }
  previewShow.value = true
  setTimeout(() => {
    $('#preview_content_custom').html(hiprintTemplate.getHtml(printData))
  }, 300)
}

// 打印
// const print = () => {
//   const json = hiprintTemplate.getJson()
//   if (json.panels[0].printElements.length === 0) {
//     return
//   }
//   hiprintTemplate.print(printData, {}, {
//     callback: () => {

//     }
//   })
// }

// 导出pdf
// const exportPDF = () => {
//   const json = hiprintTemplate.getJson()
//   if (json.panels[0].printElements.length === 0) {
//     return
//   }
//   hiprintTemplate.toPdf(printData, '模板打印')
// }
</script>
<style lang="scss" scoped>
  @import '@/assets/styles/variables.module.scss';
  .wrap {
    background-color: #fff;
    .card {
      border: none;
    }
    .design {
      position: fixed;
      top: 0;
      left: 0;
      // height: 100%;
      padding: 30px 20px 20px 20px;
      width: 100%;
      background-color: #fff;
      z-index: 2001;
      overflow-y: scroll;
    }
  }
	:deep(.hiprint-printElement-type > li > ul > li > a) {
		padding: 4px 4px;
		color: var(--el-color-primary);
		line-height: 1;
		height: auto;
		text-overflow: ellipsis;
		font-size: 14px;
		box-shadow: none;
	}

	// 默认图片
	// :deep(.hiprint-printElement-image-content) {
	// 	img {
	// 		// content: url("@/assets/logo/logo.jpg");
  //     background-color: #e8e8e8;
	// 	}
	// }

	//修改表格左上角拖动框颜色
	:deep(.hiprint-printElement-table-handle) {
		background: var(--el-color-primary);
	}

	// 修改 页眉/页脚线 样式
	// :deep(.hiprint-headerLine, .hiprint-footerLine) {
	// 	border-color: red !important;
	// }

	:deep(.hiprint-headerLine:hover) {
		border-top: 3px dashed red !important;
	}

	:deep(.hiprint-footerLine:hover) {
		border-top: 3px dashed red !important;
	}

	:deep(.hiprint-headerLine:hover:before) {
		content: "页眉线";
		left: calc(50% - 18px);
		position: relative;
		background: #FFFF;
		top: -12px;
		color: red;
		font-size: 12px;
	}

	:deep(.hiprint-footerLine:hover:before) {
		content: "页脚线";
		left: calc(50% - 18px);
		position: relative;
		color: red;
		background: #FFFF;
		top: -12px;
		font-size: 12px;
	}

  // 绑定字段
  .bindField {
    .tab {
      padding-bottom: 15px;
      :deep(.el-tabs__nav-wrap::after) {
        height: 1px;
        background: #dcdfe6;
      }
      :deep(.el-tabs__header) {
        margin-bottom: 0;
      }
      :deep(.el-tabs__item) {
        font-weight: 700;
        height: 40px;
        line-height: 40px;
      }
      :deep(.el-tabs__active-bar) {
        height: 2px;
      }
    }
  }
</style>
