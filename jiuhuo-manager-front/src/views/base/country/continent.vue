<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <el-row class="search">
        <el-col :span="8">
          <el-input v-model="queryParams.keyword" placeholder="中文名称、英文名称" @keyup.enter="handleSearch">
            <template #append>
              <el-button :icon="Search" class="search-btn" @click="handleSearch"></el-button>
            </template>
          </el-input>
        </el-col>
      </el-row>
      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 365" @row-click="rowClick" @selection-change="onSelectionChange">
        <el-table-column type="selection" width="38" />
        <el-table-column type="index" label="行号" width="80">
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="cname" label="中文名称"></el-table-column>
        <el-table-column prop="name" label="英文名称"></el-table-column>
      </el-table>
      <pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getList"
      />
    </div>
    <!-- 新增/修改大洲 -->
    <el-dialog v-model="continentShow" width="500px" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelContinent">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}地理区域</div>
      </template>
      <el-form ref="continentFormRef" :model="continentForm" label-width="90px" label-suffix="：">
        <el-row>
          <el-col :span="24">
            <el-form-item
              label="中文名称"
              prop="cname"
              :rules="[
                { required: true, message: '请输入中文名称', trigger: 'blur' }
              ]"
            >
              <el-input v-model="continentForm.cname" placeholder="请输入" maxlength="15" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="英文名称" prop="name">
              <el-input v-model="continentForm.name" placeholder="请输入" maxlength="15" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelContinent">取消</el-button>
          <el-button type="primary" @click="saveContinent">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search } from '@element-plus/icons-vue'
import {
  queryContinentPage,
  addContinentApi,
  updateContinentApi,
  delContinentApi,
} from '@/api/base/country'
import { useWindowSize } from '@vueuse/core'

const { proxy } = getCurrentInstance()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:country:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:country:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:country:delete'],
  },
])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const ids = ref([])
const tableRef = ref([])
const queryParams = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 20
})
const { height } = useWindowSize()
// 新增/修改地理区域
const continentShow = ref(false)
const continentForm = ref({})
const continentFormRef = ref()
const isAdd = ref(false)

onMounted(() => {
  getList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 查询数据
const getList = () => {
  loading.value = true
  queryContinentPage(queryParams).then(res => {
    loading.value = false
    const { data } = res
    list.value = data.list || []
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 搜索
const handleSearch = () => {
  queryParams.pageNum = 1
  getList()
}

// 多选
const onSelectionChange = (val) => {
  ids.value = val
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAdd.value = true
    continentShow.value = true
    continentForm.value.id = 0
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的地理区域！`)
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning(`不支持多选修改地理区域！`)
      return
    }
    isAdd.value = false
    const item = ids.value[0]
    continentShow.value = true
    continentForm.value.id = item.id
    continentForm.value.cname = item.cname
    continentForm.value.name = item.name
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的地理区域！`)
      return
    }
    proxy.$modal.confirm('确定删除已选择的地理区域？').then(() => {
      const arr = ids.value.map(i => i.id)
      delContinentApi(arr).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getList()
      })
    }).catch(() => { })
  }
}

// 取消新增/修改地理区域
const cancelContinent = () => {
  continentFormRef.value.resetFields()
  continentShow.value = false
  continentForm.value.id = ''
  isAdd.value = false
}

// 保存新增/修改地理区域
const saveContinent = () => {
  continentFormRef.value.validate((valid) => {
    if (valid) {
      if (continentForm.value.id) {
        updateContinentApi(continentForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功！')
          cancelContinent()
          getList()
        })
      } else {
        addContinentApi(continentForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功！')
          cancelContinent()
          getList()
        })
      }
    }
  })
}

</script>
<style lang="scss" scoped>
.table {
	padding: 0 0 20px 15px;
	background-color: #fff;
	.search {
		padding: 15px 0;
	}
}
</style>
