<!--
 * @Author: wenlong.ma
 * @Date: 2024-09-25 10:26:36
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2024-10-11 09:35:15
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\views\tenant\versionNumberManage\components\data.vue
-->
<template>
  <div>
    <el-drawer v-model="versionShow" class="jh-drawer" :close-on-click-modal="versionDisabled" :before-close="onClosePopup" size="60%">
      <template #header>
        <!-- 操作按钮 -->
        <ActionMenu v-if="!versionDisabled" :data="actionMenu" @action-click="menuClick" />
      </template>
      <el-form ref="versionFormRef" class="version-form" :model="versionForm" :rules="versionRules" label-width="110px" label-suffix="：" :disabled="versionDisabled">
        <div class="form-title"><span></span>ERP版本信息</div>
        <el-row>
          <el-col :span="8">
            <el-form-item label="ERP版本号" prop="erpVersion">
              <el-input v-model.trim="versionForm.erpVersion" placeholder="请输入版本号" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="版本更新内容">
              <span class="tips">（提示：内容格式说明【一级目录】新增/修复/优化内容；ERP版本更新时，新增/修复/优化内容任意一项必须有值）</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="新增">
              <el-input
                v-model.trim="versionForm.erpContentAdd"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="5000"
                show-word-limit
                type="textarea"
                resize="none"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="优化">
              <el-input
                v-model.trim="versionForm.erpContentUpdate"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="5000"
                show-word-limit
                type="textarea"
                resize="none"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="修复">
              <el-input
                v-model.trim="versionForm.erpContentFix"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="5000"
                show-word-limit
                type="textarea"
                resize="none"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-title"><span></span>APP版本信息</div>
        <el-row>
          <el-col :span="8">
            <el-form-item label="APP版本号" prop="appVersion" class="gw-select-wrap">
              <el-autocomplete
                v-model.trim="versionForm.appVersion"
                :fetch-suggestions="querySearch"
                style="width:100%"
                popper-class="my-autocomplete"
                value-key="appVersion"
                placeholder="请输入或选择版本号"
                maxlength="50"
                @blur="blurVersionNumber">
                <template #append>
                  <el-icon style="color: #a8abb2;">
                    <Search />
                  </el-icon>
                </template>
                <template #default="{ item }">
                  <div class="value">{{ item.appVersion }}</div>
                </template>
              </el-autocomplete>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="版本更新内容" label-suffix=" ">
              <span class="tips"></span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="新增">
              <el-input
                v-model.trim="versionForm.appContentAdd"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="500"
                show-word-limit
                type="textarea"
                resize="none"
                :disabled="versionForm.isNewApp === 0"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="优化">
              <el-input
                v-model.trim="versionForm.appContentUpdate"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="500"
                show-word-limit
                type="textarea"
                resize="none"
                :disabled="versionForm.isNewApp === 0"
              />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="修复">
              <el-input
                v-model.trim="versionForm.appContentFix"
                :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                maxlength="500"
                show-word-limit
                type="textarea"
                resize="none"
                :disabled="versionForm.isNewApp === 0"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <div class="form-title"><span></span>安装包附件</div>
        <UploadFile
          ref="uploadFileRef"
          :obj-id="isAdd"
          :file-tab-list="fileTabList"
          :attachments="versionForm.purchaseAttachmentList"
          :file-use="1"
          :type="isEdit"
          :obj-type="fileObjTypeEnum.TENANT_VERSION_MANAGE.value"
          :file-type-arr="['jpg', 'jpeg', 'png', 'apk']"
          @get-file-req="getFileReq" />
        <div class="form-title"><span></span>系统信息</div>
        <el-row>
          <el-col :span="8">
            <el-form-item label="创建人" prop="createName">
              <el-input v-model="versionForm.createName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="创建时间" prop="createTime">
              <el-input v-model="versionForm.createTime" disabled />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
    </el-drawer>
  </div>
</template>

<script setup>
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import UploadFile from '@/components/uploadFile'
// eslint-disable-next-line no-unused-vars
import { getCreateUserAndTime, deduplicate } from '@/utils/util.js'
import { getVersionNumberDetailApi, getVersionNumberListApi, insertVersionNumberApi, updatetVersionNumberApi } from '@/api/tenant/versionNumberManage'
import useUserStore from '@/store/modules/user'

const { proxy } = getCurrentInstance()
const emits = defineEmits(['refresh'])
const userStore = useUserStore()
const minRowsNum = 2
const maxRowsNum = 10
const uploadFileRef = ref()
const isAdd = ref(null)
const isEdit = ref('edit')

// 获取附件对象
const fileReq = ref([
  {
    deleteIdList: [],
    fileList: [],
    isRelated: true,
    objId: isAdd.value,
    objType: fileObjTypeEnum.TENANT_VERSION_MANAGE.value,
    updateFileList: []
  }
])

const actionMenu = ref([
  {
    id: 1,
    name: '保存',
  },
  {
    id: 2,
    name: '修改',
    disabled: true
  },
  {
    id: 3,
    name: '删除',
    disabled: true
  },
])

const fileTabList = ref([
  {
    name: '添加附件',
    id: 1,
    type: 'add',
    children: [],
    icon: 'DocumentAdd'
  },
  {
    name: '删除附件',
    id: 3,
    type: 'delect',
    children: [],
    icon: 'Delete'
  },
])

const versionShow = ref(false)
const versionForm = ref({})
const versionFormRef = ref()
const versionDisabled = ref(false)
const versionNumberList = ref([])
const versionRules = ref({
  erpVersion: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        const reg = /^[vV].*/
        if (!value) {
          callback(new Error('ERP版本号不能为空'))
        } else {
          if (value && !reg.test(value)) {
            callback(new Error('请输入v开头的版本号，如v2.2.2'))
          } else {
            callback()
          }
        }
      }
    }
  ],
  appVersion: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        const reg = /^[vV].*/
        if (!value) {
          callback(new Error('APP版本号不能为空'))
        } else {
          if (value && !reg.test(value)) {
            callback(new Error('请输入v开头的版本号，如v2.2.2'))
          } else {
            callback()
          }
        }
      }
    }
  ],
})
const isShow = (id, disabled = false) => {
  isAdd.value = id
  versionDisabled.value = disabled
  isEdit.value = versionDisabled.value ? 'detail' : 'edit'
  if (isAdd.value) {
    getVersionNumberDetailApi(isAdd.value).then(res => {
      nextTick(() => {
        versionForm.value = res.data
        versionForm.value.purchaseAttachmentList = res.data.fileReq
        versionForm.value.fileReq = []
        versionShow.value = true
      })
    })
  } else {
    nextTick(() => {
      versionForm.value.createName = getCreateUserAndTime().createName
      versionForm.value.createBy = userStore.userId
      versionForm.value.updateBy = userStore.userId
      versionShow.value = true
    })
  }
}

const onClosePopup = () => {
  versionShow.value = false
  versionForm.value = {}
  versionFormRef.value.resetFields()
  uploadFileRef.value.resetUploadFile()
  isAdd.value = null
  isEdit.value = 'edit'
  versionDisabled.value = false
  fileReq.value = [
    {
      deleteIdList: [],
      fileList: [],
      isRelated: true,
      objId: isAdd.value,
      objType: fileObjTypeEnum.TENANT_VERSION_MANAGE.value,
      updateFileList: []
    }
  ]
  versionForm.value.purchaseAttachmentList = []
}

const validateForm = () => {
  if (!versionForm.value.erpContentAdd && !versionForm.value.erpContentUpdate && !versionForm.value.erpContentFix) {
    return 'ERP内容必填'
  }
  return ''
}

// 操作栏点击
const menuClick = () => {
  versionFormRef.value.validate(valid => {
    if (valid) {
      const state = validateForm()
      if (state) {
        return proxy.$modal.msgWarning(state)
      }
      fileReq.value.forEach(item => {
        item.objId = isAdd.value
      })
      if (versionForm.value.createTime) {
        delete versionForm.value.createTime
      }
      if (versionForm.value.updateTime) {
        delete versionForm.value.updateTime
      }
      if (isAdd.value) {
        updatetVersionNumberApi({ ...versionForm.value, id: isAdd.value, fileReq: fileReq.value }).then(() => {
          proxy.$modal.msgSuccess('修改成功！')
          onClosePopup()
          emits('refresh')
        })
      } else {
        insertVersionNumberApi({ ...versionForm.value, fileReq: fileReq.value }).then(() => {
          proxy.$modal.msgSuccess('新增成功！')
          onClosePopup()
          emits('refresh')
        })
      }
    }
  })
}

const blurVersionNumber = () => {
  const list = versionNumberList.value.filter(item => item.appVersion === versionForm.value.appVersion)
  if (list.length > 0) {
    getVersionNumberDetailApi(list[0].id).then(res => {
      const data = res.data || {}
      versionForm.value.appContentAdd = data.appContentAdd
      versionForm.value.appContentUpdate = data.appContentUpdate
      versionForm.value.appContentFix = data.appContentFix
      if (list[0].id === isAdd.value) {
        versionForm.value.isNewApp = 1
        isEdit.value = 'edit'
      } else {
        versionForm.value.isNewApp = 0
        isEdit.value = 'detail'
      }
      uploadFileRef.value.resetUploadFile()
      if (versionForm.value.purchaseAttachmentList) {
        versionForm.value.purchaseAttachmentList.forEach(item => {
          if (item.id) {
            fileReq.value[0].deleteIdList.push(item.id)
          }
        })
      }
      fileReq.value[0].deleteIdList = [...new Set(fileReq.value[0].deleteIdList)]
      versionForm.value.purchaseAttachmentList = data.fileReq
      versionForm.value.fileReq = []
      if (data.fileReq && data.fileReq.length > 0) {
        fileReq.value[0].fileList = data.fileReq.map(item => {
          delete item.id
          return item
        })
        uploadFileRef.value.addUploadFile(fileReq.value[0].fileList)
      }
    })
  } else {
    if (versionForm.value.purchaseAttachmentList) {
      versionForm.value.purchaseAttachmentList.forEach(item => {
        if (item.id) {
          fileReq.value[0].deleteIdList.push(item.id)
        }
      })
    }
    fileReq.value[0].deleteIdList = [...new Set(fileReq.value[0].deleteIdList)]
    isEdit.value = 'edit'
    uploadFileRef.value.resetUploadFile()
    versionForm.value.appContentAdd = ''
    versionForm.value.appContentUpdate = ''
    versionForm.value.appContentFix = ''
    versionForm.value.purchaseAttachmentList = []
    versionForm.value.fileReq = []
    versionForm.value.isNewApp = 1
  }
}

function getFileReq(file) {
  if (file.fileReqList && file.fileReqList.length > 0) {
    fileReq.value[0].deleteIdList = [...fileReq.value[0].deleteIdList, ...file.fileReqList[0].deleteIdList]
    fileReq.value[0].fileList = file.fileReqList[0].fileList
  }
}

const querySearch = (queryString, cb) => {
  if (queryString === 'null') {
    queryString = ''
  }
  const p = {
    keyword: queryString
  }
  getVersionNumberListApi(p).then(res => {
    const { data = [] } = res
    versionNumberList.value = data.filter(item => item.isNewApp === 1)
    // versionNumberList.value = deduplicate(data, 'appVersion')
    cb(versionNumberList.value)
  })
}
defineExpose({ isShow })
</script>

<style lang="scss" scoped>
:deep(.jh-drawer) {
  .el-drawer__header {
    margin-bottom: 0;
  }
  .title {
    font-size: 14px;
    color: #333;
    font-weight: 600;
  }
  .bd {
    border-bottom: 0;
  }
}
.version-form {
  padding: 0 15px;
  .form-title {
    font-size: 14px;
    color: #333;
    font-weight: 600;
    display: flex;
    align-items: center;
    margin-bottom: 20px;
    span {
      display: block;
      width: 3px;
      height: 16px;
      float: left;
      background: #3481E3;
      margin-right: 10px
    }
  }
  .tips {
    color: var(--el-color-primary);
    display: block;
    line-height: 28px;
    height: 32px;
    margin-left: -8px;
  }
}
</style>
