<template>
  <div class="wrap mt10">
    <div>
      <div class="table">
        <el-space :size="20" class="search">
          <el-date-picker
            v-model="searchTimes"
            type="daterange"
            range-separator="-"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            unlink-panels
            style="width: 400px;"
            @change="datePickerChange"
          />
          <el-button class="reset" @click="resetSearchClick">重置</el-button>
        </el-space>
        <el-table
          ref="tableRef"
          v-loading="isLoading"
          row-key="id"
          :data="pageList"
          :height="height - 240"
          @row-click="rowClick"
          @selection-change="onSelectionChange"
        >
          <el-table-column type="selection" width="55" />
          <el-table-column type="index" width="55" label="行号" fixed :resizable="false">
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="companyName" label="企业名称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="employeesNum" label="员工数量" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ trialUserList.find(i => i.value === scope.row.employeesNum)?.label }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="姓名" show-overflow-tooltip></el-table-column>
          <el-table-column prop="sex" label="性别" show-overflow-tooltip>
            <template #default="scope">
              <span v-if="scope.row.sex === 0">男</span>
              <span v-else-if="scope.row.sex === 1">女</span>
              <span v-else>未知</span>
            </template>
          </el-table-column>
          <el-table-column prop="post" label="职位" show-overflow-tooltip></el-table-column>
          <el-table-column prop="phone" label="手机号" show-overflow-tooltip></el-table-column>
          <el-table-column prop="email" label="邮箱" show-overflow-tooltip></el-table-column>
          <el-table-column prop="pvId" label="申请版本" show-overflow-tooltip>
            <template #header>
              申请版本
              <ColumnFilter
                v-model:selectValue="queryParams.pvIds"
                is-checkbox
                :select-list="[
                  { name:'全部', value: 'all' },
                  ...pvList,
                ]"
                @on-change="filterChange"
              />
            </template>
            <template #default="scope">
              <span>{{ pvList.find(i => `${i.value}` === scope.row.pvId)?.name || '' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="申请时间" show-overflow-tooltip></el-table-column>
          <el-table-column prop="auditStatus" label="审核状态" show-overflow-tooltip>
            <template #header>
              审核状态
              <ColumnFilter
                v-model:selectValue="queryParams.auditStatusList"
                is-checkbox
                :select-list="[
                  { name:'全部', value: 'all' },
                  { name: '待审核', value: 1 },
                  { name: '拒绝', value: 2 },
                  { name: '同意', value: 3 },
                ]"
                @on-change="filterChange"
              />
            </template>
            <template #default="scope">
              <CommonTag
                :data="[
                  { name: '待审核', value: 1, type: '' },
                  { name: '拒绝', value: 2, type: 'danger' },
                  { name: '同意', value: 3, type: 'success' },
                ]"
                :value="scope.row.auditStatus"
              />
            </template>
          </el-table-column>
          <el-table-column prop="" label="操作" width="130">
            <template #default="scope">
              <el-space :size="20">
                <el-link v-hasPermi="['sys:tenant:trialApply:audit']" v-debounce="() => handleAgree(scope.row)" type="primary" :underline="false" :disabled="scope.row.auditStatus !== 1">同意</el-link>
                <el-link v-hasPermi="['sys:tenant:trialApply:audit']" v-debounce="() => handleReject(scope.row)" type="danger" :underline="false" :disabled="scope.row.auditStatus !== 1">拒绝</el-link>
              </el-space>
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
    </div>
  </div>
</template>
<script setup name="TenantApply">
import { useWindowSize } from '@vueuse/core'
import {
  queryApplyPageApi,
  applyAuditApi,
} from '@/api/tenant/apply'
import ColumnFilter from '@/components/ColumnFilter'
import CommonTag from '@/components/CommonTag'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  startTime: '',
  endTime: '',
  pvIds: [],
  auditStatusList: [],
})
const searchTimes = ref([])
const isLoading = ref(false)
const pageList = ref([])
const pageTotal = ref(0)
const selectIds = ref([])
// const commonSearchRef = ref()
const tableRef = ref()
const pvList = ref([
  {
    name: '基础版',
    value: 1,
  },
  {
    name: '专业版',
    value: 8,
  },
  {
    name: '企业版',
    value: 2,
  },
  {
    name: '旗舰版',
    value: 3,
  },
])
const trialUserList = ref([
  {
    label: '1~10人',
    value: 1,
  },
  {
    label: '10~30人',
    value: 2,
  },
  {
    label: '30~50人',
    value: 3,
  },
  {
    label: '50人以上',
    value: 4,
  }
])

onMounted(() => {
  getPageList()
})

const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
})

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 分页查询数据
const getPageList = () => {
  isLoading.value = true
  queryApplyPageApi(queryParams).then(res => {
    isLoading.value = false
    const { data } = res
    pageTotal.value = data.total
    pageList.value = data.records || []
  }).catch(() => {
    isLoading.value = false
  })
}

// 日期筛选变更
const datePickerChange = (val) => {
  if (val) {
    queryParams.startTime = val[0]
    queryParams.endTime = val[1]
  } else {
    queryParams.startTime = ''
    queryParams.endTime = ''
  }
  queryParams.pageNum = 1
  getPageList()
}

// 输入框筛选
// function onSearch(value) {
//   queryParams.pageNum = 1
//   queryParams.keyword = value ? value.trim() : ''
//   getPageList()
// }

// 重置搜索
const resetSearchClick = () => {
  queryParams.pageNum = 1
  // commonSearchRef.value.searchValue = ''
  queryParams.keyword = ''
  queryParams.startTime = ''
  queryParams.endTime = ''
  queryParams.pvIds = []
  queryParams.auditStatusList = []
  searchTimes.value = []
  getPageList()
}

// 输入框输入
// function onSearchFilter(value) {
//   if (!value) {
//     queryParams.keyword = ''
//     onSearch()
//   }
// }

// 表格多选
const onSelectionChange = (val) => {
  selectIds.value = val
}

// 状态筛选
const filterChange = () => {
  queryParams.pageNum = 1
  getPageList()
}

// 同意
const handleAgree = (row) => {
  if (row.auditStatus !== 1) {
    return
  }
  const d = {
    id: row.id,
    type: 3
  }
  applyAuditApi(d).then(() => {
    proxy.$modal.msgSuccess('已同意！')
    getPageList()
  })
}

// 拒绝
const handleReject = (row) => {
  if (row.auditStatus !== 1) {
    return
  }
  const d = {
    id: row.id,
    type: 2
  }
  applyAuditApi(d).then(() => {
    proxy.$modal.msgSuccess('已拒绝！')
    getPageList()
  })
}

</script>

<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';

.wrap {
  background-color: #fff;
  .table {
    padding: 10px 0 0 20px;
    .search {
      padding-bottom: 10px;
    }
  }
}
</style>
