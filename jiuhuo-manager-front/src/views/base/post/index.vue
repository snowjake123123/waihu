<template>
  <div class="wrap">
    <div class="mt10">
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <el-row>
        <el-col :span="3" class="col-l">
          <div class="top flex" @click="getAll">
            <div class="flex">
              <div class="divide B3481E3"></div>
              <div class="text C404041">部门</div>
            </div>
          </div>
          <div class="content">
            <el-scrollbar :height="height - 245">
              <el-tree
                ref="treeRef"
                :data="treeList"
                draggable
                :props="{label: 'deptName', children: 'children'}"
                highlight-current
                node-key="deptId"
                :expand-on-click-node="false"
                :indent="10"
                default-expand-all
                @node-click="treeNodeClick"
              >
                <template #default="{ node }">
                  <span class="custom-tree-node">
                    <span
                      :class="node.level === 1 ? 'tree-label' : ''"
                      :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                    <span class="divider"></span>
                  </span>
                </template>
              </el-tree>
            </el-scrollbar>
          </div>
        </el-col>
        <el-col :span="21" class="col-r">
          <div class="table">
            <div class="search">
              <CommonSearch ref="commonSearchRef" placeholder="岗位名称" @search="onSearch" @input-search="onSearchFilter" />
            </div>
            <el-table
              ref="tableRef"
              v-loading="isLoading"
              :data="pageList"
              :height="height - 300"
              @row-click="rowClick"
              @selection-change="onSelectionhange"
            >
              <el-table-column type="selection" width="55" />
              <el-table-column type="index" width="55" label="行号" fixed :resizable="false">
                <template #default="scope">
                  <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="postName" label="岗位名称" show-overflow-tooltip></el-table-column>
              <el-table-column prop="postEnName" label="英文名称" show-overflow-tooltip></el-table-column>
              <el-table-column prop="deptNames" label="所属部门" show-overflow-tooltip></el-table-column>
              <el-table-column prop="parentName" label="上级岗位" show-overflow-tooltip></el-table-column>
              <el-table-column prop="createName" label="创建人" show-overflow-tooltip></el-table-column>
              <el-table-column prop="createTime" label="创建时间" min-width="120" show-overflow-tooltip></el-table-column>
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
    <!-- 新增/修改岗位-->
    <el-dialog v-model="editShow" class="jh-dialog" :width="'760px'" :close-on-click-modal="false">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}岗位</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" :rules="editRules" label-width="100px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="岗位名称：" prop="postName">
              <el-input v-model="editForm.postName" placeholder="请输入" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称：" prop="postEnName">
              <el-input v-model="editForm.postEnName" placeholder="请输入" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门：" prop="deptIds" class="gw-select-wrap">
              <CommonSelect
                v-model="editForm.deptIds"
                :data="allDeptList"
                multiple
                :columns="[
                  { label: '部门名称', value: 'deptName' },
                  { label: '英文名称', value: 'deptEnName' },
                ]"
                value="deptId"
                label="deptName"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="上级岗位：" prop="parentId" class="gw-select-wrap">
              <CommonSelect
                v-model="editForm.parentId"
                :data="editPostComputed(editForm.postId)"
                :columns="[
                  { label: '部门名称', value: 'postName' },
                  { label: '英文名称', value: 'postEnName' },
                ]"
                value="postId"
                label="postName"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人：">
              <el-input v-model="editForm.createName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建时间：">
              <el-input v-model="editForm.createTime" disabled />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="onClosePopup">取消</el-button>
          <el-button v-debounce="onSubmitData" type="primary" style="margin-left: 30px;">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="BasePost">
import { useWindowSize } from '@vueuse/core'
import CommonSearch from '@/components/CommonSearch'
import CommonSelect from '@/components/CommonSelect'
import { getCreateUserAndTime, handleTree } from '@/utils/util'
import {
  queryPostListApi,
  insertPostApi,
  updatePostApi,
  queryPostDetailApi,
  deletePostApi,
  queryAllPostApi,
} from '@/api/base/post'
import { queryAllDeptApi } from '@/api/base/dept'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:buildin:post:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:buildin:post:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:buildin:post:delete'],
  },
])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  deptId: '',
})
const isLoading = ref(false)
const pageList = ref([])
const pageTotal = ref(0)
const treeList = ref([])
const treeRef = ref()
const tableRef = ref()
const selectIds = ref([])
const editShow = ref(false)
const isAdd = ref(false)
const editForm = ref({
  deptIds: [],
})
const editFormRef = ref()
const editRules = {
  postName: [{ required: true, trigger: 'blur', message: '请输入岗位名称' }],
  deptIds: [{ required: true, trigger: 'blur', message: '请选择所属部门' }]
}
const allDeptList = ref([])
const allPostList = ref([])
const editPostComputed = computed(() => {
  return function(postId) {
    if (isAdd.value) {
      return allPostList.value
    }
    return allPostList.value.filter(i => i.postId !== postId)
  }
})

onMounted(() => {
  getDeptTree()
  getPageList()
})

// 查询部门组织树
const getDeptTree = () => {
  queryAllDeptApi().then(res => {
    const data = res.data || []
    allDeptList.value = data
    treeList.value = handleTree(data, 'deptId', 'parentId', 'children')
  })
}

// 分页查询数据
const getPageList = () => {
  isLoading.value = true
  queryPostListApi(queryParams).then(res => {
    isLoading.value = false
    const { data } = res
    pageTotal.value = data.total
    pageList.value = data.list || []
    pageList.value.forEach(i => {
      if (i.deptList && i.deptList.length > 0) {
        const names = i.deptList.map(i => i.deptName)
        i.deptNames = names.join('、')
      }
    })
  }).catch(() => {
    isLoading.value = false
  })
}

// 操作栏
const menuClick = (data) => {
  const { id } = data
  if (id === 1) { // 新增
    editShow.value = true
    isAdd.value = true
    editForm.value.createTime = getCreateUserAndTime().createTime
    editForm.value.createName = getCreateUserAndTime().createName
    if (queryParams.deptId) {
      editForm.value.deptIds = [queryParams.deptId]
    }
    getAllPost()
  } else if (id === 2) { // 修改
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的岗位！')
      return
    }
    if (selectIds.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改！')
      return
    }
    isAdd.value = false
    getAllPost()
    getPostDetail()
  } else if (id === 3) { // 删除
    if (selectIds.value.length <= 0) {
      proxy.$modal.msgWarning('请选择要删除的岗位！')
      return
    }
    proxy.$modal.confirm('确定要删除选中的岗位？').then(() => {
      const ids = selectIds.value.map(i => i.postId)
      deletePostApi(ids).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getPageList()
      }).catch(() => { })
    }).catch(() => { })
  }
}

// 查询全部岗位
const getAllPost = () => {
  queryAllPostApi().then(res => {
    const data = res.data || []
    allPostList.value = data
  })
}

// 部门树点击
const treeNodeClick = (data) => {
  queryParams.deptId = data.deptId
  getPageList()
}

// 查询全部
const getAll = () => {
  queryParams.deptId = ''
  treeRef.value.setCurrentKey()
  getPageList()
}

// 输入框筛选
function onSearch(value) {
  queryParams.pageNum = 1
  queryParams.keyword = value
  queryParams.deptId = ''
  treeRef.value.setCurrentKey()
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

// 查询岗位详情
const getPostDetail = () => {
  const postId = selectIds.value[0].postId
  queryPostDetailApi(postId).then(res => {
    const data = res.data || {}
    editShow.value = true
    const deptList = data.deptList || []
    nextTick(() => {
      editForm.value = {
        postId: data.postId,
        deptIds: deptList.map(i => i.deptId),
        postName: data.postName,
        parentId: data.parentId === '0' ? undefined : data.parentId,
        postEnName: data.postEnName,
        createName: data.createName,
        createTime: data.createTime,
      }
    })
  })
}

// 取消新增/修改岗位
const onClosePopup = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  isAdd.value = false
  editForm.value.deptId = ''
}

// 保存岗位
const onSubmitData = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      if (isAdd.value) {
        insertPostApi(editForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          onClosePopup()
          getPageList()
        })
      } else {
        updatePostApi(editForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          onClosePopup()
          getPageList()
        })
      }
    }
  })
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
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
      cursor: pointer;
      justify-content: space-between;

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
</style>
