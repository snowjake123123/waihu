<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <el-row>
      <el-col :span="3" class="country">
        <div class="top flex">
          <div class="flex">
            <div class="divide B3481E3"></div>
            <div class="text C404041">省/州</div>
          </div>
        </div>
        <div class="content">
          <el-scrollbar :height="height - 290">
            <el-tree
              ref="treeRef"
              :data="treeList"
              :props="{ label: 'cname', children: 'children' }"
              highlight-current
              node-key="name"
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
            <el-input v-model="searchText" placeholder="中文名称、英文名称、所在时区、省/洲、所属国家" class="input-with-search" style="width: 100%;" @keyup.enter="handleSearch">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="handleSearch"></el-button>
              </template>
            </el-input>
          </el-col>
        </el-row>
        <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 350" @row-click="rowClick" @selection-change="onSelectionChange">
          <el-table-column type="selection" width="38" />
          <el-table-column type="index" label="行号" width="80">
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="cname" label="中文名称"></el-table-column>
          <el-table-column prop="name" label="英文名称"></el-table-column>
          <el-table-column prop="timeZone" label="所在时区" show-overflow-tooltip></el-table-column>
          <el-table-column prop="state" label="省/州"></el-table-column>
          <el-table-column prop="country" label="所属国家"></el-table-column>
        </el-table>
        <pagination
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getList"
        />
      </el-col>
    </el-row>
    <!-- 新增/修改城市 -->
    <el-dialog v-model="editShow" width="40%" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="editCancel">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}城市</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="90px" label-suffix="：">
        <el-row>
          <el-col :span="12">
            <el-form-item
              label="所属区域"
              prop="continentId"
              :rules="[
                { required: true, message: '', trigger: 'change' }
              ]"
            >
              <el-select v-model="editForm.continentId" @change="continentChange">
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
            <el-form-item
              label="所属国家"
              prop="countryId"
              :rules="[
                { required: true, message: '', trigger: 'change' }
              ]"
            >
              <el-select v-model="editForm.countryId" @change="countryChange">
                <el-option
                  v-for="item in countryList"
                  :key="item.id"
                  :label="item.value"
                  :value="item.id">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="省/洲"
              prop="stateId"
              :rules="[
                { required: true, message: '', trigger: 'change' }
              ]"
            >
              <el-select v-model="editForm.stateId">
                <el-option
                  v-for="item in provinceList"
                  :key="item.id"
                  :label="item.value"
                  :value="item.id">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所在时区" prop="timeZone">
              <el-select v-model="editForm.timeZone">
                <el-option
                  v-for="item in timeZoneList"
                  :key="item.id"
                  :label="item.value"
                  :value="item.id">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item
              label="中文名称"
              prop="cname"
              :rules="[
                { required: true, message: '', trigger: 'blur' }
              ]"
            >
              <el-input v-model="editForm.cname" placeholder="请输入" maxlength="15" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称" prop="name">
              <el-input v-model="editForm.name" placeholder="请输入" maxlength="15" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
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
  getAreaTree,
  queryCityList,
  queryContinentSelect,
  queryCountrySelect,
  queryProvinceSelect,
  queryTimeZoneList,
  queryAreaDetail,
  addArea,
  updateArea,
  deleteArea,
  queryChinaList,
} from '@/api/base/country'
import { scrollTo } from '@/utils/scroll-to'
import { useWindowSize } from '@vueuse/core'

const { proxy } = getCurrentInstance()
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
  // {
  //   id: 4,
  //   name: '工具',
  //   children: [
  //     {
  //       id: 5,
  //       name: '导入',
  //     },
  //     {
  //       id: 6,
  //       name: '导出',
  //     }
  //   ]
  // }
])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const ids = ref([])
const tableRef = ref([])
const searchText = ref('')
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20
})
const { height } = useWindowSize()
const treeList = ref([])
const treeId = ref(0)
const treeLevel = ref(0)
// 新增/修改城市
const isAdd = ref(false)
const editShow = ref(false)
const originData = {
  continentId: '',
  countryId: '',
  stateId: '',
  timeZone: '',
  cname: '',
  name: '',
  id: 0
}
const editForm = ref({ ...originData })
const editLoading = ref(false)
const editFormRef = ref()
const treeRef = ref()
const chinaList = ref([]) // 中国城市
const continentList = ref([]) // 所属区域列表
const countryList = ref([]) // 所属国家列表
const provinceList = ref([]) // 所属省/洲列表
const timeZoneList = ref([]) // 所在时区列表

onMounted(() => {
  getTreeList()
  // getChinaList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 地理区域tree
const getTreeList = () => {
  getAreaTree().then(res => {
    const { data } = res
    handleData(data)
    treeList.value = chinaList.value.concat(data)
    treeId.value = treeList.value[0].id
    treeLevel.value = 1
    getList()
    nextTick(() => {
      treeRef.value.setCurrentKey(treeList.value[0].name)
    })
  })
}

const handleData = (list = []) => {
  if (list && list.length > 0) {
    list.forEach(item => {
      let flag = false
      if (item.children) {
        item.children.forEach(itm => {
          if (!itm.cname && item.children.length === 1) {
            flag = true
          }
        })
      }
      if (flag) {
        delete item.children
      }
      handleData(item.children)
    })
  }
}

// 中国城市tree
const getChinaList = () => {
  queryChinaList().then(res => {
    const { data } = res
    if (data.statesVoList && data.statesVoList.length > 0) {
      data.statesVoList.forEach(item => {
        item.type = '1'
      })
    }
    data.children = data.statesVoList
    data.type = '1'
    chinaList.value = [data]
    treeList.value = chinaList.value.concat(treeList.value)
  })
}

// 筛选市
const getList = () => {
  if (treeId.value === 0) {
    return
  }
  const d = {
    tier: treeLevel.value,
    tierId: treeId.value,
    keyword: searchText.value
  }
  loading.value = true
  queryCityList(queryParams, d).then(res => {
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
  ids.value = val.map(item => item.areaId)
}

// 分类点击
const handleNodeClick = (data, node) => {
  if (treeLevel.value === node.level && treeId.value === data.id) {
    return
  }
  if (data.type && data.type === '1') {
    treeLevel.value = node.level + 1
  } else {
    treeLevel.value = node.level
  }
  treeId.value = data.id
  queryParams.pageNum = 1
  getList()
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAdd.value = true
    editShow.value = true
    getContinentList()
    getTimeZoneList()
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的城市！`)
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning(`不支持多选修改城市！`)
      return
    }
    isAdd.value = false
    getDetail(ids.value[0])
    getContinentList()
    getTimeZoneList()
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的城市！`)
      return
    }
    proxy.$modal.confirm('确定删除已选择的城市？').then(() => {
      deleteArea(ids.value).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getList()
      })
    }).catch(() => { })
  }
}

// 查询地理区域详情
const getDetail = (id) => {
  queryAreaDetail(id).then(res => {
    const { data } = res
    editShow.value = true
    nextTick(() => {
      editForm.value = data
      editForm.value.id = id
    })
    getCountryList(data.continentId)
    getProvinceList(data.countryId)
  })
}

// 查询大洲列表
const getContinentList = () => {
  queryContinentSelect().then(res => {
    const { data } = res
    continentList.value = data || []
  })
}

// 查询国家列表
const getCountryList = (id) => {
  queryCountrySelect({ id }).then(res => {
    const { data } = res
    countryList.value = data || []
  })
}

// 查询省/洲列表
const getProvinceList = (id) => {
  queryProvinceSelect({ id }).then(res => {
    const { data } = res
    provinceList.value = data || []
    if (data && data.length === 1) {
      editForm.value.stateId = data[0].id
    }
  })
}

// 查询时区列表
const getTimeZoneList = () => {
  queryTimeZoneList().then(res => {
    if (res.code === 200) {
      const { data } = res
      timeZoneList.value = data
    }
  })
}

// 大洲选中
const continentChange = (val) => {
  if (val) {
    provinceList.value = []
    editFormRef.value.resetFields(['countryId', 'stateId'])
    getCountryList(val)
  }
}

// 国家选中
const countryChange = (val) => {
  if (val) {
    editFormRef.value.resetFields(['stateId'])
    getProvinceList(val)
  }
}

// 新增/修改城市确定
const editOk = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      editLoading.value = true
      if (editForm.value.id) {
        updateArea(editForm.value).then(res => {
          editLoading.value = false
          if (res.code === 200) {
            proxy.$modal.msgSuccess('修改成功！')
            getList()
            editCancel()
          }
        })
      } else {
        addArea(editForm.value).then(res => {
          editLoading.value = false
          if (res.code === 200) {
            proxy.$modal.msgSuccess('新增成功！')
            getList()
            editCancel()
          }
        })
      }
    }
  })
}

// 新增/修改城市取消
const editCancel = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value = { ...originData }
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
