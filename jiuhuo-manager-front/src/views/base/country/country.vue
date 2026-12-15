<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <el-row>
      <el-col :span="3" class="country">
        <div class="top flex">
          <div class="flex">
            <div class="divide B3481E3"></div>
            <div class="text C404041">地理区域</div>
          </div>
        </div>
        <div class="content">
          <el-scrollbar :height="height - 290">
            <el-tree
              ref="treeRef"
              :data="treeList"
              node-key="id"
              :props="{ label: 'value', children: 'children' }"
              highlight-current
              @node-click="handleNodeClick">
              <template #default="{ node }">
                <span class="custom-tree-node">
                  <span class="label" :style="(node.level === 1 || !node.isLeaf) ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                </span>
              </template>
            </el-tree>
          </el-scrollbar>
        </div>
      </el-col>
      <el-col :span="21" class="right">
        <el-row class="search">
          <el-col :span="10">
            <el-input v-model="queryParams.keyword" placeholder="中文名称、英文名称" class="input-with-search" style="width: 100%;" @keyup.enter="handleSearch">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="handleSearch"></el-button>
              </template>
            </el-input>
          </el-col>
        </el-row>
        <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 350" @row-click="rowClick" @selection-change="onSelectionChange">
          <el-table-column type="selection" width="38" />
          <el-table-column type="index" label="行号" width="60">
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="code" label="国家代码" width="80"></el-table-column>
          <el-table-column prop="countryName" label="中文名称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="countryEnName" label="英文名称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="countryFullName" label="中文全称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="countryFullEnName" label="英文全称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="timeZone" label="时区" show-overflow-tooltip></el-table-column>
        </el-table>
        <pagination
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getList"
        />
      </el-col>
    </el-row>
    <!-- 新增/修改国家 -->
    <el-dialog v-model="editShow" width="40%" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="editCancel">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}国家</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="90px" label-suffix="：">
        <el-row>
          <el-col :span="12">
            <el-form-item
              label="所属区域"
              prop="continentId"
              :rules="[
                { required: true, message: '请选择所属区域', trigger: 'change' }
              ]"
            >
              <el-select v-model="editForm.continentId">
                <el-option
                  v-for="item in continentList"
                  :key="item.id"
                  :label="item.value"
                  :value="item.id">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="国家代码" prop="code">
              <el-input v-model="editForm.code" placeholder="请输入" maxlength="3" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="中文名称"
              prop="cname"
              :rules="[
                { required: true, message: '请输入中文名称', trigger: 'blur' }
              ]"
            >
              <el-input v-model="editForm.cname" placeholder="请输入" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="英文名称"
              prop="name"
              :rules="[
                { required: true, message: '请输入英文名称', trigger: 'blur' }
              ]"
            >
              <el-input v-model="editForm.name" placeholder="请输入" maxlength="50" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="中文全称" prop="fullCname">
              <el-input v-model="editForm.fullCname" placeholder="请输入" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文全称" prop="fullName">
              <el-input v-model="editForm.fullName" placeholder="请输入" maxlength="50" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="时区"
              prop="timeZone"
              :rules="[
                { required: true, message: '请选择时区', trigger: 'change' }
              ]"
            >
              <el-select v-model="editForm.timeZone" filterable placeholder="请选择时区" style="width: 100%">
                <el-option v-for="item in timeZoneList" :key="item.id" :label="item.value" :value="item.code"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="editCancel">取消</el-button>
          <el-button type="primary" :loading="editLoading" @click="editOk">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search } from '@element-plus/icons-vue'
import {
  queryCountryPage,
  queryContinentSelect,
  queryTimeZoneList,
  addCountryApi,
  updateCountryApi,
  delCountryApi,
} from '@/api/base/country'
import { scrollTo } from '@/utils/scroll-to'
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
  continentId: 0,
  keyword: '',
  pageNum: 1,
  pageSize: 20
})
const { height } = useWindowSize()
const treeList = ref([])
const treeRef = ref()
// 新增/修改国家
const isAdd = ref(false)
const editShow = ref(false)
const editForm = ref({})
const editLoading = ref(false)
const editFormRef = ref()
const continentList = ref([]) // 所属区域列表
const timeZoneList = ref([]) // 时区列表

onMounted(() => {
  getTreeList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 地理区域tree
const getTreeList = () => {
  queryContinentSelect().then(res => {
    const { data = [] } = res
    treeList.value = data
    if (data.length > 0) {
      const id = data[0].id
      queryParams.continentId = id
      getList()
      nextTick(() => {
        treeRef.value.setCurrentKey(id)
      })
    }
  })
}

// 筛选市
const getList = () => {
  loading.value = true
  queryCountryPage(queryParams).then(res => {
    loading.value = false
    scrollTo(0, 800)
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

// 分类点击
const handleNodeClick = (data) => {
  if (queryParams.continentId === data.id) {
    return
  }
  queryParams.continentId = data.id
  queryParams.pageNum = 1
  getList()
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAdd.value = true
    editShow.value = true
    editForm.value.id = 0
    getTimeZoneList()
    getContinentList()
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的国家！`)
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning(`不支持多选修改国家！`)
      return
    }
    const item = ids.value[0]
    isAdd.value = false
    editShow.value = true
    editForm.value = {
      continentId: item.continentId,
      name: item.countryEnName,
      cname: item.countryName,
      code: item.code,
      fullCname: item.countryFullName,
      fullName: item.countryFullEnName,
      timeZone: padTimeZone(item.timeZone),
      id: item.countryId
    }
    getTimeZoneList()
    getContinentList()
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的国家！`)
      return
    }
    proxy.$modal.confirm('确定删除已选择的国家？').then(() => {
      const arr = ids.value.map(i => i.countryId)
      delCountryApi(arr).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getList()
      })
    }).catch(() => { })
  }
}

// 查询大洲列表
const getContinentList = () => {
  queryContinentSelect().then(res => {
    const { data } = res
    continentList.value = data || []
  })
}

// 时区补零（UTC+3:00 → UTC+03:00），用于回显匹配下拉选项
const padTimeZone = (tz) => {
  if (!tz) return ''
  const m = tz.match(/^(UTC[+-])(\d{1,2}):(\d{2})$/)
  if (m) {
    return `${m[1]}${String(parseInt(m[2])).padStart(2, '0')}:${m[3]}`
  }
  return tz
}

// 查询时区列表
// 查询时区列表
const getTimeZoneList = () => {
  queryTimeZoneList().then(res => {
    const { data } = res
    // 同一时区code只保留一条，避免下拉同value多选项被同时选中
    const map = new Map()
    ;(data || []).forEach(item => {
      if (!map.has(item.code)) {
        map.set(item.code, item)
      }
    })
    timeZoneList.value = [...map.values()]
  })
}
// 新增/修改国家确定
const editOk = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      editLoading.value = true
      if (isAdd.value) {
        addCountryApi(editForm.value).then(() => {
          editLoading.value = false
          proxy.$modal.msgSuccess('新增成功！')
          getList()
          editCancel()
        }).catch(() => { editLoading.value = false })
      } else {
        updateCountryApi(editForm.value).then(() => {
          editLoading.value = false
          proxy.$modal.msgSuccess('修改成功！')
          getList()
          editCancel()
        }).catch(() => { editLoading.value = false })
      }
    }
  })
}

// 新增/修改国家取消
const editCancel = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value = {}
  isAdd.value = false
  editLoading.value = false
}

</script>
<style lang="scss" scoped>
	.country {
    background-color: #fff;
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
      .add {
        color: var(--el-color-primary);
      }
    }
    .content {
      padding: 10px 10px 20px 10px;
			.custom-tree-node {
				white-space: nowrap;
				overflow: hidden;
        text-overflow: ellipsis;
			}
    }
    .flex {
      display: flex;
      align-items: center;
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
	.right {
		padding-left: 20px;
		border-left: 1px solid #dcdfe6;
		background-color: #fff;
	}
	.search {
		padding: 15px 0 20px 0;
	}
</style>
