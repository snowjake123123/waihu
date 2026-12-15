<template>
  <div class="mt10">
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <div class="query">
        <el-row>
          <el-col :span="8">
            <el-input
              v-model="queryParams.keyword"
              placeholder="物流公司名称、物流公司编码、快递100编码"
              class="input-with-search"
              @keyup.enter="handleQuery"
              @input="onSearchFilter">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="handleQuery" />
              </template>
            </el-input>
          </el-col>
        </el-row>
      </div>
      <el-table ref="tableRef" v-loading="loading" class="gw-table" :data="pageList" :height="getTableListHeight(tableRef)" row-key="id" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column type="index" label="行号" :width="55 + 8 * (`${queryParams.pageNum}`.length - 1)" fixed>
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="物流公司名称" prop="companyName" show-overflow-tooltip />
        <el-table-column label="物流公司编码" prop="companyCode" show-overflow-tooltip />
        <el-table-column label="快递100编码" prop="kuaidi100Code" show-overflow-tooltip>
          <template #default="scope">{{ scope.row.kuaidi100Code || '—' }}</template>
        </el-table-column>
        <el-table-column label="启用状态" prop="status">
          <!-- <template #header>
            启用状态
            <ColumnFilter
              v-model:selectValue="queryParams.status"
              :select-list="[
                {name:'启用', value: 1},
                {name:'禁用', value: 0}
              ]"
              @on-change="filterChange"
            />
          </template> -->
          <template #default="scope">
            <span>
              <common-tag
                :data="[
                  { name: '启用', value: 1, type: 'success' },
                  { name: '禁用', value: 0, type: 'danger' }
                ]"
                :value="scope.row.status"
              />
            </span>
          </template>
        </el-table-column>
        <el-table-column label="是否系统内置" prop="isSystem">
          <template #default="scope">
            <span v-if="scope.row.isSystem === 1">是</span>
            <span v-if="scope.row.isSystem === 0">否</span>
          </template>
        </el-table-column>
        <el-table-column label="创建人" prop="createName" />
        <el-table-column label="创建时间" prop="createTime" />
        <el-table-column width="85">
          <template #default>
            <el-icon class="icon C404041 pointer">
              <Sort />
            </el-icon>
          </template>
          <template #header>
            <span style="display: flex; align-items: center;">
              排序&nbsp;
              <el-tooltip content="拖动图标可进行上下排序" placement="top">
                <el-icon color="#3481e3"><QuestionFilled /></el-icon>
              </el-tooltip>
            </span>
          </template>
        </el-table-column>
      </el-table>
      <pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :page-sizes="[10, 20, 30, 50, 100]"
        :total="total"
        @pagination="getPageList" />
    </div>
    <!-- 新增/修改物流公司 -->
    <el-dialog v-model="editShow" width="40%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ editTitle }}</div>
      </template>
      <el-form ref="infoFormRef" :model="infoForm" label-width="120px" label-suffix="：">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="物流公司名称" prop="companyName" :rules="[{ required: true, trigger: 'blur', message: '请输入物流公司名称' }]">
              <el-input v-model="infoForm.companyName" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物流公司编码" prop="companyCode" :rules="[{ required: true, trigger: 'blur', message: '请输入物流公司编码' }]">
              <el-input v-model="infoForm.companyCode" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="快递100编码" prop="kuaidi100Code">
              <el-input v-model="infoForm.kuaidi100Code" maxlength="50" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="创建人" prop="createName">
              <el-input v-model.trim="infoForm.createName" disabled placeholder="请输入创建人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建时间" prop="createTime">
              <el-input v-model.trim="infoForm.createTime" disabled placeholder="请输入创建时间" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" :loading="isSubmit" @click="submitForm">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search, Sort } from '@element-plus/icons-vue'
import Sortable from 'sortablejs'
// eslint-disable-next-line no-unused-vars
import ColumnFilter from '@/components/ColumnFilter'
import { setSortApi } from '@/api/base/basic'
import {
  logisticsCompanyPageApi,
  logisticsCompanyInsertApi,
  logisticsCompanyUpdateApi,
  logisticsCompanyDeleteApi,
  logisticsCompanyEnableOrDisableApi,
  logisticsCompanyDetailApi,
} from '@/api/base/logisticsCompany'
import { getCreateUserAndTime, getTableListHeight } from '@/utils/util'
import { useWindowSize } from '@vueuse/core'
import CommonTag from '@/components/CommonTag'
import { useDebounceFn } from '@vueuse/core'

const { proxy } = getCurrentInstance()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:logistics:company:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:logistics:company:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:logistics:company:delete'],
  },
  {
    id: 4,
    name: '操作',
    permission: ['sys:logistics:company:buttons'],
    children: [
      {
        id: 5,
        name: '启用',
        permission: ['sys:logistics:company:enable'],
      },
      {
        id: 6,
        name: '禁用',
        permission: ['sys:logistics:company:disabled'],
      }
    ]
  },
])
const { height } = useWindowSize()
const editShow = ref(false)
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  status: null
})
const ids = ref([])
const pageList = ref([])
const tableRef = ref()
const loading = ref(false)
const total = ref(0)
const editTitle = ref('')
const infoForm = ref({})
const infoFormRef = ref()
const isSubmit = ref(false)

onMounted(() => {
  getPageList()
  nextTick(() => {
    initDropTable()
  })
})
function initDropTable() {
  // 获取到element-ui封装的表格标签
  const tbody = document.querySelector('.gw-table tbody')
  Sortable.create(tbody, {
    animation: 180,
    delay: 0,
    ghostClass: '',
    handle: '.icon',
    onEnd({ newIndex, oldIndex }) {
      const newArray = pageList.value
      const currRow = newArray.splice(oldIndex, 1)[0]
      newArray.splice(newIndex, 0, currRow)
      console.log(newArray, 147888)
      // tableData.value = []
      const sortVos = []
      newArray.forEach((item) => {
        sortVos.push({
          id: item.id,
          sort: item.sort
        })
      })
      nextTick(() => {
        setDataSort({ dataType: 3, sortVos })
      })
    }
  })
}

// 接口排序
function setDataSort(params) {
  setSortApi(params).then(res => {
    if (res.code === 200) {
      proxy.$modal.msgSuccess(`操作成功!`)
      getPageList()
    }
  }).catch(() => {})
}
// 查询数据
const getPageList = () => {
  loading.value = true
  pageList.value = []
  logisticsCompanyPageApi(queryParams).then(res => {
    const data = res.data
    pageList.value = data.records || []
    total.value = data.total
  }).finally(() => {
    loading.value = false
  })
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    editTitle.value = '新增物流公司'
    editShow.value = true
    infoForm.value.createTime = getCreateUserAndTime().createTime
    infoForm.value.createName = getCreateUserAndTime().createName
  } else if (id === 2) { // 修改
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('勾选一条数据')
      return
    }
    editUnit(ids.value[0])
  } else if (id === 3) { // 删除
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('勾选一条数据')
      return
    }
    proxy.$modal.confirm('确定删除物流公司？').then(() => {
      logisticsCompanyDeleteApi(ids.value).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        queryParams.pageNum = 1
        getPageList()
      })
    }).catch(() => { })
  } else if (id === 5) { // 启用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要启用的物流公司')
      return
    }
    enableOrDisable(1)
  } else if (id === 6) { // 禁用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要禁用的物流公司')
      return
    }
    enableOrDisable(0)
  }
}

const enableOrDisable = (status) => {
  const d = {
    idList: ids.value,
    status
  }
  logisticsCompanyEnableOrDisableApi(d).then(() => {
    const text = status === 1 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(`${text}成功!`)
    getPageList()
  })
}

// 确认状态筛选
// eslint-disable-next-line no-unused-vars
const filterChange = () => {
  queryParams.pageNum = 1
  getPageList()
}

/** 选择条数  */
const handleSelectionChange = (selection) => {
  ids.value = selection.map(item => item.id)
}

// 编辑物流公司
const editUnit = (id) => {
  logisticsCompanyDetailApi(id).then(res => {
    const data = res.data || {}
    editShow.value = true
    editTitle.value = '修改物流公司'
    nextTick(() => {
      infoForm.value = data
    })
  })
}

const onSearchFilter = useDebounceFn(() => {
  queryParams.keyword = queryParams.keyword.replace(/(^\s*)/g, '')
  handleQuery()
}, 300)

// 搜索
const handleQuery = () => {
  queryParams.pageNum = 1
  getPageList()
}

/** 新增/修改保存 */
const submitForm = () => {
  infoFormRef.value.validate(valid => {
    if (valid) {
      isSubmit.value = true
      if (!infoForm.value.id) {
        logisticsCompanyInsertApi(infoForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          queryParams.pageNum = 1
          getPageList()
          cancelSubmit()
        }).finally(() => {
          isSubmit.value = false
        })
      } else {
        logisticsCompanyUpdateApi(infoForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          queryParams.pageNum = 1
          getPageList()
          cancelSubmit()
        }).finally(() => {
          isSubmit.value = false
        })
      }
    }
  })
}

/** 取消保存 */
const cancelSubmit = () => {
  editShow.value = false
  infoFormRef.value.resetFields()
  infoForm.value = {}
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
</script>
<style lang="scss" scoped>
  .table {
    padding: 20px 0 20px 20px;
    background-color: #fff;
    .query {
      padding: 0 20px 20px 0;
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
</style>
