<template>
  <ActionBar v-if="type=='edit'" style="margin-left:-15px" :data="fileTabList" @on-add="onAdd" @on-delect="onDel" @on-relevance-file="emits('onRelevanceFile')" />
  <el-table ref="tableRef" :data="attachmentsList" style="width: 100%" class="pb20" :style="tableH > 0 ? 'height:'+tableH+'px' : ''" @selection-change="onSelectionConstChange" @row-click="rowClick">
    <el-table-column v-if="type=='edit'" type="selection" width="38" fixed />
    <el-table-column label="行号" type="index" width="55" fixed />
    <el-table-column prop="fileRealName" label="附件名称" show-overflow-tooltip>
      <template #default="scope">
        <FileView :text="scope.row.fileRealName" :file-path="scope.row.filePath" :file-id="scope.row.fileId"></FileView>
      </template>
    </el-table-column>
    <el-table-column prop="fileExt" label="附件类型" width="120" show-overflow-tooltip></el-table-column>
    <el-table-column prop="fileSize" label="附件大小" width="120" show-overflow-tooltip></el-table-column>
    <el-table-column prop="createTime" label="创建日期" width="150"></el-table-column>
    <el-table-column prop="createName" label="创建人" min-width="150"></el-table-column>
    <el-table-column v-if="showRemarks" prop="remarks" label="备注">
      <template #default="scope">
        <span>{{ scope.row.remarks||'-' }}</span>
      </template>
    </el-table-column>
  </el-table>

  <!-- 添加附件 -->
  <el-dialog
    v-model="fileShow"
    class="gw-dialog"
    width="500px"
    append-to-body
    :before-close="closeFile"
  >
    <template #header>
      <div class="title"><span></span>附件上传</div>
    </template>
    <el-form label-width="90px" label-suffix="：">
      <el-form-item label="上传附件" prop="fileUrl">
        <el-upload
          ref="uploadRef"
          v-model:file-list="beforeFileList"
          action=""
          :on-change="handleExceed"
          :on-exceed="handExceed"
          name="file"
          drag
          :limit="fileLimit"
          :multiple="fileMultiple"
          :auto-upload="false"
          :http-request="handleUpload"
        >
          <el-icon class="el-icon--upload"><upload-filled /></el-icon>
          <div class="el-upload__text">
            将附件拖拽到这里上传或 <em>点击上传</em>
          </div>
          <template #tip>
            <div class="el-upload__tip">附件格式：{{ conversion(fileTypeArr) }}</div>
            <div class="el-upload__tip">附件大小不超过{{ fileSize }}MB</div>
          </template>
        </el-upload>
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="closeFile">取消</el-button>
        <el-button type="primary" :loading="isSubmit" @click="FileSave">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script setup>
import ActionBar from '@/components/ActionBar'
import { getCreateUserAndTime } from '@/utils/util.js'
import FileView from '@/components/FileView'
import { handleUploadFlie } from '@/utils/fileUpload'
import { FileHandle } from '@/utils/fileHandle'

const handleFile = new FileHandle()
const props = defineProps({
  // tab按钮
  fileTabList: {
    type: Array,
    default() {
      return []
    }
  },
  // 附件列表
  attachments: {
    type: Array,
    default() {
      return []
    }
  },

  // 附件类型是否展示
  fileTypeShow: {
    type: Boolean,
    default: false
  },
  // 附件用途
  fileUse: {
    type: Number,
    default: 4
  },
  // 附件类型
  objType: {
    type: Number,
    default: 0
  },
  // 是否关联业务
  isRelated: {
    type: Boolean,
    default: false
  },
  // 附件类型是否展示
  objId: {
    type: [Number, String],
    default: undefined
  },
  // 添加类型
  type: {
    type: String,
    default: 'detail'
  },
  // 是否显示备注
  showRemarks: {
    type: Boolean,
    default: false
  },
  // 上传张数
  fileLimit: {
    type: Number,
    default: 1
  },
  // 是否多选
  fileMultiple: {
    type: Boolean,
    default: false
  },
  tableH: {
    type: Number,
    default: 0
  },
  // 列表条数
  itemNum: {
    type: [Number, String],
    default: ''
  },
  fileSize: {
    type: Number,
    default: 100
  },
  fileTypeArr: {
    type: Array,
    default: () => ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt']
  }
})
const emits = defineEmits(['getFileReq', 'onRelevanceFile'])
const { proxy } = getCurrentInstance()
const selectVals = ref([]) // table选中
const beforeFileList = ref([]) // 附件
const fileTypeList = ref([]) // 附件类型
const fileShow = ref(false)
const isSubmit = ref(false)
const uploadRef = ref()
const extension = ref({}) // 扩展数据      auxId: '', // 附件类型  auxName: ''// 附件名称
const selectIndex = ref()
const attachmentsList = ref([])
// 行单击事件
const tableRef = ref()
const rowClick = (row) => {
  tableRef.value.toggleRowSelection(row)
}
const selectList = ref([])

watch(() => props.attachments,
  val => {
    attachmentsList.value = handleFile.setFileData(val) || []
  }, { deep: true, immediate: true })
function onSelectionConstChange(val) {
  selectVals.value = val.map(i => i.fileId)
  selectList.value = val
}
// 添加附件
function onAdd() {
  if (props.itemNum > 0 && attachmentsList.value?.length >= props.itemNum) {
    proxy.$modal.msgWarning(`附件最多只能上传${props.itemNum}个！`)
    return
  }
  beforeFileList.value = []
  extension.value = {}
  fileShow.value = true
}
// 附件类型选择
function selectChange(val) {
  extension.value = {
    auxId: fileTypeList.value[val]?.id,
    auxName: fileTypeList.value[val]?.cnName
  }
  beforeFileList.value = []
  handleFile.resetFile()
}
function onDel() {
  if (selectVals.value.length === 0) {
    proxy.$modal.msgWarning('请选择要删除的附件！')
    return false
  }
  proxy.$modal.confirm('确定删除已选择的附件？').then(() => {
    attachmentsList.value = attachmentsList.value.filter(i => selectList.value.indexOf(i) === -1)
    const delList = JSON.parse(JSON.stringify(selectList.value)).map(i => { delete i.createName; return i })
    handleFile.delFile(delList)
    emits('getFileReq', { deleteIdList: delList, fileExtensions: [], fileReqList: [handleFile.getFileData({ isRelated: true, objType: props.objType, objId: props.objId })] })
  }).catch()

}
// 超出附件数量替换
function handleExceed(file, files) {
  if (!props.fileMultiple) {
    if (files.length > 1) {
      beforeFileList.value = [files[files.length - 1]]
    }
  }
}
// 超出限制个数提醒
const handExceed = () => {
  proxy.$modal.msgWarning(`当前限制选择${props.fileLimit}个文件`)
}
// 上传附件附件前类型检查
function handleBeforeUpload(file) {
  if (props.fileTypeShow && !extension.value?.auxId) {
    proxy.$modal.msgWarning(`请选择附件类型！`)
    return false
  }
  const fileName = file.name.split('.')
  const fileExt = fileName[fileName.length - 1]
  const isTypeOk = props.fileTypeArr.indexOf(fileExt.toLowerCase()) >= 0
  if (!isTypeOk) {
    proxy.$modal.msgWarning(`附件格式不正确, 请上传${props.fileTypeArr.join('/')}格式附件！`)
    return false
  }
  if (file.size > props.fileSize * 1024 * 1024) {
    proxy.$modal.msgWarning(`附件大小不超过${props.fileSize}MB！`)
    return false
  }
  return true
}

// 上传附件效验
function FileSave() {
  if (beforeFileList.value.length < 1) {
    proxy.$modal.msgWarning(`请先上传附件！`)
    return
  }
  if (!handleBeforeUpload(beforeFileList.value[0])) {
    return
  }
  uploadRef.value.submit()
}
const fileReqList = ref([])
// 上传附件
async function handleUpload(params) {
  // const file = params.file
  // const form = new FormData()
  // form.append('file', file)
  // form.append('isRelated', props.isRelated)
  // if (props.objId) {
  //   form.append('objId', props.objId)
  // }
  // form.append('objType', props.objType)
  // form.append('extension.auxId', extension.value.auxId || '')
  // form.append('extension.auxName', extension.value.auxName || '')
  if (isSubmit.value) return
  isSubmit.value = true
  // const { data } = await uploadApi(form)
  const files = [params.file]
  const fileInfo = await handleUploadFlie(files, props.objType)
  isSubmit.value = false
  if (!fileInfo) {
    proxy.$modal.msgSuccess('上传失败！')
    return
  }
  if (!props.fileMultiple) {
    proxy.$modal.msgSuccess('上传成功！')
  }
  fileTypeList.value.filter(item => item)
  attachmentsList.value.push({
    ...fileInfo[0], ...{ createName: getCreateUserAndTime().createName, auxName: extension.value.auxName, auxId: extension.value.auxId }
  })
  fileReqList.value = []
  fileReqList.value.push({
    ...fileInfo[0], ...{ createName: getCreateUserAndTime().createName, auxName: extension.value.auxName, auxId: extension.value.auxId }
  })
  const addList = JSON.parse(JSON.stringify(fileReqList.value)).map(i => { delete i.createName; return i })
  handleFile.setAddFile(addList)
  emits('getFileReq', { deleteIdList: [], fileExtensions: addList, fileReqList: [handleFile.getFileData({ isRelated: true, objType: props.objType, objId: props.objId })] })
  closeFile()
}

// 上传附件取消
function closeFile() {
  fileShow.value = false
  beforeFileList.value = []
  extension.value = {}
  selectIndex.value = undefined
}

const conversion = (arr) => {
  return arr.join(',')
}

const resetUploadFile = () => {
  handleFile.resetFile()
}

const addUploadFile = (data) => {
  const list = JSON.parse(JSON.stringify(data)).map(i => { delete i.createName; return i })
  handleFile.setAddFile(list)
}

const delUploadFile = (data) => {
  const list = JSON.parse(JSON.stringify(data)).map(i => { delete i.createName; return i })
  console.log(list)
  handleFile.delFile(list)
}

defineExpose({ resetUploadFile, addUploadFile, delUploadFile })
</script>

