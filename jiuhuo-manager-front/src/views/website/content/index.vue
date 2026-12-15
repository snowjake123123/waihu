<template>
  <div class="wrap">
    <div class="mt10">
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <el-row>
        <el-col :span="3" class="col-l">
          <div class="top flex" style="justify-content: space-between;">
            <div class="flex">
              <div class="divide B3481E3"></div>
              <div class="text C404041">分类</div>
            </div>
            <el-icon
              :size="16"
              color="#9f9fa0fe"
              title="分类设置"
              style="transform: rotate(90deg); cursor: pointer"
              @click="classifyEdit">
              <MoreFilled />
            </el-icon>
          </div>
          <div class="content">
            <el-scrollbar :height="height - 245">
              <ul class="nav-ul">
                <li
                  v-for="(item, index) in classifyList"
                  :key="item.categoryId"
                  class="C404041"
                  :class="activeIndex === index ? 'selectedItem' : ''"
                  @click="onSelectItem(item, index)"
                >
                  {{ item.categoryName }}
                </li>
              </ul>
            </el-scrollbar>
          </div>
        </el-col>
        <el-col :span="21" class="col-r">
          <div class="table">
            <!-- <div class="search">
              <CommonSearch ref="commonSearchRef" placeholder="请输入" @search="onSearch" @input-search="onSearchFilter" />
            </div> -->
            <el-table
              ref="tableRef"
              v-loading="isLoading"
              :data="pageList"
              :height="height - 300"
              @selection-change="onSelectionhange"
            >
              <el-table-column type="selection" width="55" />
              <el-table-column type="index" width="55" label="行号" fixed :resizable="false">
                <template #default="scope">
                  <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="title" label="文章标题" show-overflow-tooltip></el-table-column>
              <el-table-column prop="categoryName" label="文章分类" show-overflow-tooltip></el-table-column>
              <el-table-column prop="url" label="url" show-overflow-tooltip></el-table-column>
              <el-table-column prop="publishTime" label="发布时间" show-overflow-tooltip></el-table-column>
              <el-table-column>
                <template #header>
                  状态
                  <ColumnFilter
                    v-model:selectValue="queryParams.status"
                    :select-list="[
                      {name:'草稿', value: 0},
                      {name:'发布', value: 1},
                    ]"
                    @on-change="filterChange"
                  />
                </template>
                <template #default="scope">
                  <span>
                    <common-tag
                      :data="[
                        { name: '发布', value: 1, type: 'success' },
                        { name: '草稿', value: 0, type: 'danger' }
                      ]"
                      :value="scope.row.status"
                    />
                  </span>
                </template>
              </el-table-column>
            </el-table>
            <pagination
              v-model:page="queryParams.pageNum"
              v-model:limit="queryParams.pageSize"
              :total="pageTotal"
              @pagination="getPageList"
            />
          </div>
        </el-col>
      </el-row>
    </div>
    <!-- 新增/修改文章-->
    <el-dialog v-model="editShow" class="jh-dialog" :width="'860px'" :close-on-click-modal="false" :before-close="onClosePopup">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}文章</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px" label-suffix="：">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="文章标题" prop="title">
              <el-input v-model="editForm.title" placeholder="请输入" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="url" prop="url">
              <el-input v-model="editForm.url" placeholder="请输入" maxlength="150" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="文章分类" prop="categoryId" class="gw-select-wrap">
              <CommonSelect
                v-model="editForm.categoryId"
                v-model:text="editForm.categoryName"
                :data="classifyList"
                :teleported="false"
                clearable
                :columns="[
                  { label: '分类名称', value: 'categoryName' },
                  { label: '别名', value: 'aliasName' },
                ]"
                value="categoryId"
                label="categoryName"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="文章封面" prop="userAvatarList">
              <template #label>
                <span style="color: #f56c6c;margin-right: 4px;">*</span>文章封面
              </template>
              <ImageUpload
                v-model="editForm.userAvatarList"
                :limit="1"
                :is-show-tip="true"
                :data="{
                  'objType': fileObjTypeEnum.ARTICLE_COVER.value,
                  'isRelated': false
                }"
                @set-file-id="setFileId"
                @get-del-filed-id="getDelFiledId"
              />
              <div v-if="businessLicenseFileError" class="el-form-item__error" style=" top: 100%;position: absolute;left: 10px">{{ businessLicenseFileError }}</div>
            </el-form-item>
          </el-col>
          <el-col>
            <el-form-item label="文章内容">
              <WangEditor ref="wangeditorRef" @getWangEditorValue="getWangEditorValue"></WangEditor>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button v-debounce="draftData">草稿</el-button>
          <el-button v-debounce="onSubmitData" type="primary" style="margin-left: 30px;">发布</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 设置分类 -->
    <Classify ref="classifyRef" @getClassify="getClassifyList" />
  </div>
</template>
<script setup name="WebsiteContent">
import { useWindowSize } from '@vueuse/core'
import CommonSearch from '@/components/CommonSearch'
import CommonSelect from '@/components/CommonSelect'
import WangEditor from '@/components/WangEditor'
import ColumnFilter from '@/components/ColumnFilter'
import ImageUpload from '@/components/ImageUpload'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import Classify from './classify.vue'
import { FileHandle } from '@/utils/fileHandle'
import CommonTag from '@/components/CommonTag'
import {
  getClassifyListApi,
  getContentPageApi,
  publishContentApi,
  draftContentApi,
  delContentApi,
  getContentDetailApi,
} from '@/api/website/content'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const handleFile = new FileHandle()
const classifyRef = ref()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
  },
  {
    id: 2,
    name: '修改',
  },
  {
    id: 3,
    name: '删除',
  },
])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  categoryId: '',
  status: '',
})
const isLoading = ref(false)
const pageList = ref([])
const pageTotal = ref(0)
const classifyList = ref([])
const treeRef = ref()
const selectIds = ref([])
const editShow = ref(false)
const isAdd = ref(false)
const wangeditorRef = ref()
const businessLicenseFileError = ref('')
const editForm = ref({
  userAvatarList: [],
  id: 0,
  categoryId: '',
  categoryName: '',
  content: '',
  title: '',
})
const editFormRef = ref()
const activeIndex = ref(-1)
const editRules = {
  deptName: [{ required: true, trigger: 'blur', message: '请输入部门名称' }],
  categoryId: [{ required: true, trigger: ['blur', 'change'], message: '请选择分类' }],
  url: [{ required: true, trigger: ['blur', 'change'], message: '请输入url' }],
  title: [{ required: true, trigger: ['blur', 'change'], message: '请输入标题' }],
}

onMounted(() => {
  getClassifyList()
  getPageList()
})
function onSelectItem(item, index) {
  if (index === activeIndex.value) {
    activeIndex.value = -1
    queryParams.categoryId = null
    getPageList()
    return
  }
  activeIndex.value = index
  queryParams.categoryId = item.categoryId
  getPageList()
}
// 获取分类列表
function getClassifyList() {
  getClassifyListApi().then(res => {
    classifyList.value = res.data || []
  })
}
// 分页查询数据
const getPageList = () => {
  isLoading.value = true
  getContentPageApi(queryParams).then(res => {
    isLoading.value = false
    pageTotal.value = res.data.total
    pageList.value = res.data.records || []
  }).catch(() => {
    isLoading.value = false
  })
}
// 确认状态筛选
const filterChange = () => {
  queryParams.pageNum = 1
  getPageList()
}
// 操作栏
const menuClick = (data) => {
  const { id } = data
  if (id === 1) { // 新增
    editForm.value.userAvatarList = []
    businessLicenseFileError.value = ''
    handleFile.resetFile()
    editShow.value = true
    isAdd.value = true
  } else if (id === 2) { // 修改
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的文章！')
      return
    }
    if (selectIds.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改！')
      return
    }
    editForm.value.userAvatarList = []
    handleFile.resetFile()
    isAdd.value = false
    editShow.value = true
    getDetail(selectIds.value[0].id)
  } else if (id === 3) { // 删除
    if (selectIds.value.length <= 0) {
      proxy.$modal.msgWarning('请选择要删除的文章！')
      return
    }
    proxy.$modal.confirm('确定要删除选中的文章？').then(() => {
      const ids = selectIds.value.map(i => i.id)
      delContentApi(ids).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getPageList()
      }).catch(() => { })
    }).catch(() => { })
  }
}

// 输入框筛选
function onSearch(value) {
  queryParams.pageNum = 1
  queryParams.keyword = value
  getPageList()
}

// 输入框输入
function onSearchFilter(value) {
  if (!value) {
    queryParams.keyword = ''
    onSearch()
  }
}

// 表格多选
const onSelectionhange = (val) => {
  selectIds.value = val
}


// 取消新增/修改部门
const onClosePopup = () => {
  editShow.value = false
  editForm.value.userAvatarList = []
  editForm.value.id = 0
  editForm.value.categoryId = ''
  editForm.value.categoryName = ''
  editForm.value.content = ''
  editForm.value.title = ''
  wangeditorRef.value.setHtml('')
  editFormRef.value.resetFields()
  isAdd.value = false
}

// 获取详情
function getDetail(id) {
  getContentDetailApi(id).then(res => {
    const { data } = res
    editForm.value = data
    wangeditorRef.value.setHtml(data.content)
    const list = data.fileResps ? [data.fileResps] : []
    editForm.value.userAvatarList = handleFile.setFileData(list, fileObjTypeEnum.ARTICLE_COVER.value, 'objType', 1)
  })
}

// 分类--------------------------------------------
function classifyEdit() {
  classifyRef.value.open()
}
// 新增文章--------------------------------
// 获取新增的id
function setFileId(id, path, file) {
  editForm.value.userAvatarList = [file]
  businessLicenseFileError.value = ''
  handleFile.setAddFile([file])
}
// 获取删除的id
function getDelFiledId(id, file) {
  editForm.value.userAvatarList = []
  businessLicenseFileError.value = '请上传文章封面'
  handleFile.delFile([file])
}
// 获取文本框内容
function getWangEditorValue(val) {
  editForm.value.content = val
}
const setFile = () => {
  let isTrue = true
  if (editForm.value.userAvatarList.length <= 0) {
    isTrue = false
    businessLicenseFileError.value = '请上传文章封面'
  }
  return isTrue
}
// 发布
const onSubmitData = () => {
  setFile()
  editFormRef.value.validate(valid => {
    if (valid && setFile()) {
      editForm.value.fileReqs = [
        handleFile.getFileData({ isRelated: true, objId: editForm.value.id, objType: fileObjTypeEnum.ARTICLE_COVER.value }),
      ]
      publishContentApi(editForm.value).then(() => {
        proxy.$modal.msgSuccess(isAdd.value ? '新增成功' : '修改成功')
        onClosePopup()
        getPageList()
      })
    }
  })
}
// 草稿
const draftData = () => {
  setFile()
  editFormRef.value.validate(valid => {
    if (valid && setFile()) {
      editForm.value.fileReqs = [
        handleFile.getFileData({ isRelated: true, objId: editForm.value.id, objType: fileObjTypeEnum.ARTICLE_COVER.value }),
      ]
      draftContentApi(editForm.value).then(() => {
        proxy.$modal.msgSuccess('保存成功')
        onClosePopup()
        getPageList()
      })
    }
  })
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

      .tree-label {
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
    }

    .table {
      padding: 10px 0 0 20px;
    }
  }
}
.nav-ul {
  padding: 5px 0 0;
  margin: 0 0;
  overflow: hidden;

  li {
    height: 36px;
    line-height: 36px;
    margin-bottom: 0;
    padding-left: 35px;
    font-size: 14px;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
    display: block;
    &:hover {
      color: #008FF4;
      cursor: pointer;
    }
  }

  .selectedItem {
    color: #fff;
    background-color: var(--el-color-primary);

    &:hover {
      color: #fff;
    }
  }
}
</style>
