<template>
  <div class="wrap mt10">
    <div>
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <div class="table">
        <div class="search">
          <CommonSearch ref="commonSearchRef" placeholder="员工工号、中文姓名、工作电话" @search="onSearch" @input-search="onSearchFilter" />
          <el-button class="reset" @click="resetSearchClick">重置</el-button>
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
          <el-table-column prop="userNo" label="员工工号" show-overflow-tooltip>
            <template #default="scope">
              <el-link :underline="false" type="primary" @click="lookDetail(scope.row.userId)">{{ scope.row.userNo }}</el-link>
            </template>
          </el-table-column>
          <el-table-column prop="nameCn" label="中文姓名" show-overflow-tooltip></el-table-column>
          <el-table-column prop="nameEn" label="英文名" show-overflow-tooltip></el-table-column>
          <el-table-column prop="roleNames" label="用户角色" show-overflow-tooltip></el-table-column>
          <el-table-column prop="phone" label="工作电话"></el-table-column>
          <el-table-column prop="" label="启用状态">
            <template #default="scope">
              <CommonTag
                :data="[
                  { name: '启用', value: true, type: 'success' },
                  { name: '禁用', value: false, type: 'danger' }
                ]"
                :value="scope.row.isEnabled"
              />
            </template>
          </el-table-column>
          <el-table-column prop="createName" label="创建人" show-overflow-tooltip></el-table-column>
          <el-table-column prop="createTime" label="创建时间"></el-table-column>
        </el-table>
        <pagination
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="pageTotal"
          @pagination="getPageList"
        />
      </div>
      <!-- 重置密码 -->
      <ResetPwd ref="resetPwdRef" />
    </div>
  </div>
</template>
<script setup name="SystemUser">
import { useWindowSize } from '@vueuse/core'
import CommonSearch from '@/components/CommonSearch'
import {
  queryUserPageApi,
  deleteUserApi,
  batchEnableDisableApi,
} from '@/api/system/user'
import CommonTag from '@/components/CommonTag'
import { useRouter } from 'vue-router'
import ResetPwd from './components/reset-pwd'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const router = useRouter()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['mgr:user:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['mgr:user:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['mgr:user:delete'],
  },
  {
    id: 4,
    name: '操作',
    permission: ['mgr:user:handle'],
    children: [
      {
        id: 40,
        name: '启用',
        permission: ['mgr:user:enable'],
      },
      {
        id: 41,
        name: '禁用',
        permission: ['mgr:user:disabled'],
      },
      {
        id: 42,
        name: '重置密码',
        permission: ['mgr:user:reset:pwd'],
      },
    ]
  }
])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  parentId: '',
})
const isLoading = ref(false)
const pageList = ref([])
const pageTotal = ref(0)
const selectIds = ref([])
const resetPwdRef = ref()
const commonSearchRef = ref()
const tableRef = ref()

onMounted(() => {
  getPageList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 分页查询数据
const getPageList = () => {
  isLoading.value = true
  queryUserPageApi(queryParams).then(res => {
    isLoading.value = false
    const { data } = res
    pageTotal.value = data.total
    pageList.value = data.records || []
  }).catch(() => {
    isLoading.value = false
  })
}

// 操作栏
const menuClick = (data) => {
  const { id } = data
  if (id === 1) { // 新增
    router.push({ name: 'SystemUserEdit', params: { userId: 0 }})
  } else if (id === 2) { // 修改
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的用户！')
      return
    }
    if (selectIds.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改！')
      return
    }
    router.push({ name: 'SystemUserEdit', params: { userId: selectIds.value[0].userId }})
  } else if (id === 3) { // 删除
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的用户！')
      return
    }
    proxy.$modal.confirm('确定要删除选中的用户？').then(() => {
      const ids = selectIds.value.map(i => i.userId)
      deleteUserApi(ids).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getPageList()
      }).catch(() => { })
    }).catch(() => { })
  } else if (id === 40) {
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要启用的用户！')
      return
    }
    batchEnableOrDisable(true)
  } else if (id === 41) {
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要禁用的用户！')
      return
    }
    batchEnableOrDisable(false)
  } else if (id === 42) { // 重置密码
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要重置密码的用户！')
      return
    }
    resetPwdRef.value.open({ ids: selectIds.value.map(i => i.userId) })
  }
}

// 批量启用禁用用户
const batchEnableOrDisable = (isEnabled = false) => {
  const msg = isEnabled ? '启用' : '禁用'
  proxy.$modal.confirm(`确定${msg}已选择的用户？`).then(() => {
    const d = {
      idList: selectIds.value.map(i => i.userId),
      isEnabled,
    }
    batchEnableDisableApi(d).then(() => {
      proxy.$modal.msgSuccess(`${msg}成功!`)
      getPageList()
    })
  }).catch(() => { })
}

// 输入框筛选
function onSearch(value) {
  queryParams.pageNum = 1
  queryParams.keyword = value ? value.trim() : ''
  getPageList()
}

// 重置搜索
const resetSearchClick = () => {
  queryParams.pageNum = 1
  commonSearchRef.value.searchValue = ''
  queryParams.keyword = ''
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

// 查看详情
const lookDetail = (id) => {
  router.push({ name: 'SystemUserDetail', params: { userId: id }})
}

</script>

<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';

.wrap {
  background-color: #fff;
  .table {
    padding: 10px 0 0 20px;
    .search {
      display: flex;
      :deep(.el-input__inner) {
        width: 100% !important;
      }
      .reset {
        margin-top: 5px;
        height: 30px;
        line-height: 30px;
      }
    }
  }
}
</style>
