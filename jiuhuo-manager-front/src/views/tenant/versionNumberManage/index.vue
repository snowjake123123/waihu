<!--
 * @Author: wenlong.ma
 * @Date: 2024-09-24 15:02:33
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2024-10-15 16:33:59
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\views\tenant\versionNumberManage\index.vue
-->
<template>
  <div class="mt10">
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <div class="query">
        <el-input v-model.trim="params.keyword" placeholder="ERP版本号、APP版本号" input-style="width: 500px" @keyup.enter="handleQuery" @input="onSearchFilter">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="handleQuery" />
          </template>
        </el-input>
      </div>
      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 325" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="38" align="center" />
        <el-table-column type="index" label="行号" width="55" fixed>
          <template #default="scope">
            <span>{{ (params.pageNum - 1) * params.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="ERP版本号" prop="erpVersion" width="180" show-overflow-tooltip>
          <template #default="scope">
            <el-link :underline="false" type="primary" @click="lookDetail(scope.row.id)">{{ scope.row.erpVersion }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="ERP更新内容" prop="erpContentAdd" width="180" show-overflow-tooltip>
          <template #default="scope">
            <el-link :underline="false" type="primary" @click="lookSee(scope.row.id, 1)">查看</el-link>
          </template>
        </el-table-column>
        <el-table-column label="APP版本号" prop="appVersion" width="180" show-overflow-tooltip />
        <el-table-column label="APP更新内容" prop="appContentAdd" width="180" show-overflow-tooltip>
          <template #default="scope">
            <el-link :underline="false" type="primary" @click="lookSee(scope.row.id, 2)">查看</el-link>
          </template>
        </el-table-column>
        <el-table-column label="创建人" prop="createName" width="120" />
        <el-table-column label="创建时间" prop="createTime" width="180" />
        <el-table-column label="更新时间" prop="updateTime" min-width="180" />
      </el-table>
      <pagination
        v-show="total > 0"
        v-model:page="params.pageNum"
        v-model:limit="params.pageSize"
        :total="total"
        @pagination="getList" />
    </div>
    <versionData ref="versionDataRef" @refresh="getList" />
    <versionDetail ref="versionDetailRef" />
  </div>
</template>

<script setup>
import { Search } from '@element-plus/icons-vue'
import { getVersionNumberPageApi, deleteVersionNumberApi, syncVersionNumberApi } from '@/api/tenant/versionNumberManage'
import { useWindowSize } from '@vueuse/core'
import versionData from './components/data.vue'
import versionDetail from './components/detail.vue'
import { useDebounceFn } from '@vueuse/core'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度

const params = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 10,
})
const ids = ref([])
const list = ref([])
const loading = ref(false)
const total = ref(0)
const selectList = ref([])
const tableRef = ref()

const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:tenant:versionNumberManage:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:tenant:versionNumberManage:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:tenant:versionNumberManage:del'],
  },
  {
    id: 4,
    name: '同步',
    permission: ['sys:tenant:versionNumberManage:sync'],
  },
])
const versionDataRef = ref()
const versionDetailRef = ref()

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    versionDataRef.value.isShow(0)
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请勾选一条要修改的数据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('仅支持勾选一条要修改的数据')
      return
    }
    versionDataRef.value.isShow(ids.value[0])
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请勾选一条要删除的数据')
      return
    }
    proxy.$modal.confirm('确定要删除选中的数据？').then(() => {
      deleteVersionNumberApi(ids.value).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getList()
      }).catch(() => { })
    }).catch(() => { })
  } else if (id === 4) { // 同步
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请勾选一条要同步的数据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('仅支持勾选一条要同步的数据')
      return
    }
    proxy.$modal.confirm('确定要同步选中的数据？').then(() => {
      syncVersionNumberApi(selectList.value[0].erpVersion, selectList.value[0].appVersion).then(() => {
        proxy.$modal.msgSuccess('同步成功！')
        getList()
      })
    }).catch(() => { })
  }
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
const lookDetail = (id) => {
  versionDataRef.value.isShow(id, true)
}

const lookSee = (id, state) => {
  versionDetailRef.value.isShow(id, state)
}

/** 选择条数  */
const handleSelectionChange = (selection) => {
  ids.value = selection.map(item => item.id)
  selectList.value = selection.map(item => item)
}

// 查询数据
const getList = () => {
  loading.value = true
  getVersionNumberPageApi(params).then(res => {
    loading.value = false
    const data = res.data
    list.value = data.list
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 搜索
const handleQuery = () => {
  params.pageNum = 1
  getList()
}

const onSearchFilter = useDebounceFn(() => {
  const value = params.keyword.replace(/(^\s*)/g, '')
  if (!value) {
    params.pageNum = 1
    params.keyword = ''
    getList()
  }
}, 300)

onMounted(() => {
  getList()
})

</script>

<style lang="scss" scoped>
.table {
    padding: 20px 0 20px 20px;
    background-color: #fff;
    .query {
      padding: 0 20px 15px 0;
      :deep(.el-input__inner) {
        line-height: 28px;
        height: 28px;
      }
      :deep(.el-input-group__append){
        padding: 0 10px;
        .search-btn{
          height: 26px;
          padding: 0 0;
          margin: 0 0;
          display: block;
        }
      }
    }
  }
  .operate {
    padding-bottom: 15px;
    .btn {
      height: 26px;
      padding: 0 0;
      margin: 0 0;
      display: block;
    }
  }
</style>
