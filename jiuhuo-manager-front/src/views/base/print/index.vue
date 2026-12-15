<template>
  <div class="wrap mt10">
    <el-row>
      <el-col :span="3" class="col-l">
        <div class="top flex" style="justify-content: space-between;">
          <div class="flex">
            <div class="divide B3481E3"></div>
            <div class="text C404041">单据</div>
          </div>
        </div>
        <div class="content">
          <el-scrollbar :height="height - 195">
            <el-tree
              ref="templateRef"
              :data="treeList"
              :props="{ label: 'tname', children: 'billList' }"
              node-key="tid"
              default-expand-all
              :expand-on-click-node="true"
              highlight-current
              @node-click="handleNodeClick">
              <template #default="{ node }">
                <span class="custom-tree-node">
                  <span :class="node.level === 1 ? 'tree-label' : ''" :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                </span>
              </template>
            </el-tree>
          </el-scrollbar>
        </div>
      </el-col>
      <el-col :span="21" class="col-r">
        <ActionMenu :data="actionMenus" @action-click="menuClick" />
        <div class="table">
          <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 260" @row-click="rowClick" @selection-change="handleSelectionChange">
            <el-table-column type="selection" width="50" />
            <el-table-column label="模板名称" prop="templateName" show-overflow-tooltip>
              <template #default="scope">
                <FileView :item="scope.row" :text="scope.row.templateName" :file-real-name="scope.row.fileName" :file-path="scope.row.filePath" :file-id="scope.row.fileId"></FileView>
              </template>
            </el-table-column>
            <el-table-column v-if="billCode === 'DECLARATION_DOCUMENTS'" label="模板类型" prop="templateDocumentType">
              <template #default="scope">
                <span>{{ tempTypeList.find(i => i.value === scope.row.templateDocumentType)?.label || '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="单据名称" prop="billName" />
            <el-table-column label="模板状态">
              <template #default="scope">
                <CommonTag
                  :data="[
                    { name: '启用', value: 0, type: 'success' },
                    { name: '禁用', value: 1, type: 'danger' },
                  ]"
                  :value="scope.row.templateStatus"
                />
              </template>
            </el-table-column>
            <el-table-column label="语言版本" prop="templateLanguage">
              <template #default="scope">
                <span>{{ scope.row.templateLanguage === 1 ? '中文' : scope.row.templateLanguage === 2 ? '英文' : '' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="默认模板" prop="isDefault">
              <template #default="scope">
                <span>{{ scope.row.isDefault ? '是' : '否' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="备注" prop="remarks" show-overflow-tooltip />
            <el-table-column label="操作">
              <template #default="scope">
                <el-link v-if="scope.row.filePath" type="primary" :underline="false" @click="downloadTemplate(scope.row)">下载模板</el-link>
              </template>
            </el-table-column>
          </el-table>
          <pagination
            v-model:page="params.pageNum"
            v-model:limit="params.pageSize"
            :total="total"
            @pagination="getList" />
        </div>
      </el-col>
    </el-row>
    <!-- 新增/修改打印模板 -->
    <el-dialog v-model="editShow" width="35%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ editTitle }}</div>
      </template>
      <el-form ref="editFormRef" :model="form" label-width="110px" label-suffix="：">
        <el-row :gutter="20">
          <el-col v-if="billCode === 'DECLARATION_DOCUMENTS'" :span="12">
            <el-form-item label="模板类型" prop="templateDocumentType" :rules="[{ required: true, trigger: 'change', message: '请选择模板类型'}]">
              <el-select
                v-model="form.templateDocumentType"
                :disabled="form.templateId ? true : false"
                :class="form.templateId ? 'gw-select-set-icon' : ''"
                @change="tempTypeChange"
              >
                <el-option
                  v-for="item in tempTypeList"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="语言版本" prop="templateLanguage">
              <el-radio-group v-model="form.templateLanguage">
                <el-radio :label="1">中文</el-radio>
                <el-radio :label="2">英文</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="模板名称" prop="templateName" :rules="[{ required: true, trigger: ['blur', 'change'], message: '请输入模板名称'}]">
              <el-input v-model="form.templateName" placeholder="请输入" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="模板文件" prop="fileRealName" :rules="[{ required: true, message: '请上传模板文件', trigger: 'change' }]">
              <template v-if="isUpdate">
                <el-input v-model="form.fileRealName" readonly>
                  <template #suffix>
                    <el-upload
                      v-model:file-list="uploadList"
                      :action="''"
                      accept=".xlsx,.xls"
                      :auto-upload="true"
                      :limit="1"
                      :show-file-list="false"
                      :before-upload="handleBeforeUpload"
                      :on-success="handleUploadSuccess"
                      :on-error="handleUploadError"
                      :data="{ 'objType': fileObjTypeEnum.PRINT_TEMPLATE.value, 'isRelated': false }"
                      :http-request="handleUpload">
                      <span v-if="uploadList.length < 1" style="color: #3481E3;cursor: pointer;">上传</span>
                      <span v-else style="color: #3481E3;cursor: pointer;" @click.stop="cancelFile">取消</span>
                    </el-upload>
                  </template>
                </el-input>
              </template>
              <template v-else>
                <el-input v-model="form.fileRealName" disabled></el-input>
              </template>
            </el-form-item>
          </el-col>
          <el-col :spna="24">
            <el-form-item label="备注" prop="remarks">
              <el-input
                v-model="form.remarks"
                type="textarea"
                placeholder="请输入"
                maxlength="100"
                resize="none"
                show-word-limit
                :autosize="{ minRows: 2 }"
              ></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="模板状态" prop="templateStatus">
              <el-radio-group v-model="form.templateStatus">
                <el-radio :label="0">启用</el-radio>
                <el-radio :label="1">禁用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item prop="isDefault" label-width="0">
              <el-checkbox v-model="form.isDefault">设为默认模板</el-checkbox>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="submitForm">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { useWindowSize } from '@vueuse/core'
import {
  queryPrintList,
  addPrint,
  updatePrint,
  deletePrint,
  queryPrintDetail,
} from '@/api/base/print'
import CommonTag from '@/components/CommonTag'
import { queryBillPrintTree } from '@/api/meta/bill'
import { handleUploadFlie } from '@/utils/fileUpload'
import { FileHandle } from '@/utils/fileHandle'
import FileView from '@/components/FileView'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import { downloadFileLocal } from '@/utils/util'

const handleFile = new FileHandle()
const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const actionMenus = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:print:template:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:print:template:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:print:template:delete'],
  },
  // {
  //   id: 4,
  //   name: '模板设计',
  //   permission: ['sys:print:template:design'],
  // },
])
const treeList = ref([])
const params = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 20,
})
const billId = ref('')
const billName = ref('')
const billCode = ref('')
const loading = ref(false)
const list = ref([])
const ids = ref([])
const total = ref(0)
const editShow = ref(false)
const editTitle = ref('')
const tableRef = ref()
const form = ref({
  templateLanguage: 1
})
const editFormRef = ref()
const uploadList = ref([])
const fileReq = ref([{
  deleteIdList: [],
  fileList: [],
  isRelated: true,
  objId: '',
  objType: fileObjTypeEnum.PRINT_TEMPLATE.value
}])
const isUpdate = ref(true)
const tempTypeList = ref([
  {
    label: '报关合同',
    value: 6,
    billCode: 'DECLARATION_CONTRACT',
  },
  {
    label: '商业发票',
    value: 4,
    billCode: 'COMMERCIAL_INVOICE',
  },
  {
    label: '装箱单',
    value: 3,
    billCode: 'BOXING_ORDER',
  },
  {
    label: '报关单',
    value: 5,
    billCode: 'DECLARATION_ORDER',
  },
  {
    label: '报关委托书',
    value: 2,
    billCode: 'DECLARATION_ENTRUST',
  },
  {
    label: '申报要素',
    value: 1,
    billCode: 'DECLARATION_ELEMENTS',
  }
])

onMounted(() => {
  getTreeList()
  // getList()
})

// 查询单据树结构
const getTreeList = () => {
  queryBillPrintTree().then(res => {
    const data = res.data || []
    const array = data.filter(i => i.moduleId !== '-1')
    array.forEach(item => {
      item.tid = item.moduleId
      item.tname = item.moduleName
      item?.billList.forEach(itm => {
        itm.tid = itm.id
        itm.tname = itm.billName
      })
    })
    treeList.value = array
  })
}

// 查询数据
const getList = () => {
  queryPrintList(params, { billId: billId.value }).then(res => {
    list.value = res.data.records
    total.value = res.data.total
  })
}

// 节点单击
const handleNodeClick = (data, node) => {
  if (node.isLeaf && node.level !== 1) {
    billId.value = data.tid
    billName.value = data.tname
    billCode.value = data.billCode
    getList()
  }
}
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 操作菜单点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    if (!billId.value) {
      proxy.$modal.msgWarning('请选择单据！')
      return
    }
    handleFile.resetFile()
    editTitle.value = '新增打印模板'
    form.value.templateStatus = 0
    form.value.isDefault = false
    editShow.value = true
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的打印模板')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改')
      return
    }
    getTemplateDetail(ids.value[0].templateId)
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的打印模板')
      return
    }
    handleFile.resetFile()
    proxy.$modal.confirm('确定删除打印模板？').then(() => {
      const arr = ids.value.map(i => i.templateId)
      deletePrint(arr).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        getList()
      })
    }).catch(() => { })
  }
}

// 重置筛选条件
// const resetQuery = () => {
//   params.keyword = ''
//   params.pageNum = 1
// }

// 选择条数
const handleSelectionChange = (selection) => {
  ids.value = selection
}

// 查询打印模板详情
const getTemplateDetail = (templateId) => {
  queryPrintDetail(templateId).then(res => {
    const { data } = res
    editShow.value = true
    editTitle.value = '修改打印模板'
    fileReq.value[0].fileList = []
    uploadList.value = []
    if (data.fileRealName && data.fileId) {
      uploadList.value.push({ name: data.fileRealName, fileId: data.fileId, id: data.id })
      fileReq.value[0].fileList.push({
        auxId: null,
        auxName: null,
        bizType: null,
        fileId: data.fileId,
        isMain: null,
        remarks: null
      })
    }
    nextTick(() => {
      form.value = data
      form.value.isDefault = data.isDefault || false
      fileInfo.value = handleFile.setFileData(data.files)
      if (fileInfo.value.length > 0) {
        form.value.fileRealName = fileInfo.value[0].fileRealName
        form.value.fileId = fileInfo.value[0].fileId
        form.value.filePath = fileInfo.value[0].filePath
        uploadList.value.push({ name: fileInfo.value[0].fileRealName, fileId: fileInfo.value[0].fileId, id: fileInfo.value[0].id })
      }
    })
  })
}

// 模板类型变更
const tempTypeChange = (val) => {
  if (val) {
    const obj = tempTypeList.value.find(i => i.value === val)
    if (obj) {
      form.value.billCode = obj.billCode
    }
  }
}

// 新增/修改保存
const submitForm = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      editShow.value = false
      form.value.isDefault = form.value.isDefault || false
      form.value.fileReq = [handleFile.getFileData({ isRelated: true, objId: form.value.templateId, objType: fileObjTypeEnum.PRINT_TEMPLATE.value })]
      delete form.value.files
      form.value.templateType = 2
      if (form.value.templateId) {
        updatePrint(form.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          cancelSubmit()
          getList()
        })
      } else {
        form.value.billId = billId.value
        form.value.billName = billName.value
        addPrint(form.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          cancelSubmit()
          getList()
        })
      }
    }
  })
}

/** 取消保存 */
const cancelSubmit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  form.value.templateId = ''
  form.value.fileReq = [{
    deleteIdList: [],
    fileList: [],
    isRelated: true,
    objId: '',
    objType: fileObjTypeEnum.PRINT_TEMPLATE.value
  }]
  form.value.fileRealName = ''
  form.value.fileId = ''
  uploadList.value = []
  handleFile.resetFile()
}

// 取消上传文件
function cancelFile() {
  form.value.fileRealName = ''
  form.value.fileId = ''
  fileReq.value[0].deleteIdList.push(uploadList.value[0].fileId)
  uploadList.value = []
  fileReq.value[0].fileList = []
  handleFile.delFile(fileInfo.value)
  fileInfo.value = []
}

// 上传前loading加载
function handleBeforeUpload(file) {
  const typeArr = ['xls', 'xlsx']
  const fileName = file.name.split('.')
  const fileExt = fileName[fileName.length - 1]
  const isTypeOk = typeArr.indexOf(fileExt.toLowerCase()) >= 0
  if (!isTypeOk) {
    proxy.$modal.msgWarning(`附件格式不正确, 请上传${typeArr.join('/')}格式附件！`)
    return false
  }
  const isLt = file.size / 1024 / 1024 < 100
  if (!isLt) {
    proxy.$modal.msgWarning(`上传文件大小不能超过 100MB!`)
    return false
  }
  proxy.$modal.loading('正在上传文件，请稍候...')
  return true
}

const fileInfo = ref([])
async function handleUpload(params) {
  const files = [params.file]
  fileInfo.value = await handleUploadFlie(files, fileObjTypeEnum.PRINT_TEMPLATE.value)
  let obj = {}
  if (fileInfo.value.length > 0) {
    handleFile.setAddFile(fileInfo.value)
    obj = {
      data: fileInfo.value[0],
      code: 200
    }
  } else {
    obj = {
      code: 500,
      msg: '上传失败！'
    }
  }
  return obj
}

// 上传成功回调
function handleUploadSuccess(res) {
  if (res.code === 200) {
    form.value.fileRealName = res.data.fileRealName
    form.value.fileId = res.data.fileId
    fileReq.value[0].fileList = []
    fileReq.value[0].fileList.push({
      auxId: res.data.auxId,
      auxName: res.data.auxName,
      bizType: res.data.bizType,
      fileId: res.data.fileId,
      isMain: res.data.isMain,
      remarks: res.data.remarks
    })
    uploadList.value = []
    uploadList.value.push({ name: res.data.fileRealName, url: res.data.filePath, fileId: res.data.fileId })
    proxy.$modal.closeLoading()
    if (!form.value.templateName) {
      form.value.templateName = res.data.fileRealName || ''
      form.value.templateName = form.value.templateName.replace(`.${res.data.fileExt}`, '')
    }
  } else {
    handleUploadError()
  }
}

// 上传失败
function handleUploadError() {
  proxy.$modal.msgError('上传文件失败！')
  proxy.$modal.closeLoading()
}

// 下载模版
const downloadTemplate = (row) => {
  downloadFileLocal(row.filePath, row.fileName)
}
</script>
<style lang="scss" scoped>
  @import '@/assets/styles/variables.module.scss';
  .wrap {
    background-color: #fff;
    .card {
      border: none;
    }
    .flex {
      display: flex;
      align-items: center;
    }
    .col-l {
      border-right: 1px solid #dcdfe6;
      max-width: 169px;
      .top {
        padding: 15px;
        border-bottom: 1px solid #dcdfe6;
        .divide {
          width: 3px;
          height: 16px;
        }
        .text {
          font-size: 14px;
          font-weight: 650;
          margin-left: 10px;
        }
      }
      .content {
        padding: 10px 0 20px 10px;
        .custom-tree-node {
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }
        .tree-label{
          color: #404041;
        }
        // 每行样式
        :deep(.el-tree-node__content) {
          height: 36px;
          font-size: 14px;
        }
        :deep(.el-tree-node__content:hover) {
          color: var(--el-color-primary);
        }
      }
    }
    .col-r {
      max-width: calc(100% - 169px);
      flex: 0 0 calc(100% - 169px);
      .top {
        line-height: 40px;
        border-bottom: 10px solid $bg-color;
        .btn {
          color: #333;
          width: 70px;
        }
        .btn:hover {
          color: var(--el-color-primary);;
        }
      }
      .table {
        padding: 20px 0 0 20px;
      }
    }
  }
</style>
