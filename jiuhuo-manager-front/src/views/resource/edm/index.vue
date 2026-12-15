<template>
  <div class="app-container mt10">
    <div>
      <!-- 操作按钮 -->
      <ActionMenu :data="actionList" @action-click="menuClick" />
      <div class="data-content">
        <div class="search">
          <el-input
            v-model="queryParams.keyword"
            oninput="value=value.replace(/(^\s*)/g, '')"
            placeholder="租户编号、租户简称、租户账号、默认组织"
            class="input-with-search"
            style="width:560px"
            @keyup.enter="onSearch"
            @input="onSearchFilter"
          >
            <template #append>
              <el-button :icon="Search" class="search-btn" @click="onSearch"></el-button>
            </template>
          </el-input>
        </div>
        <el-table
          ref="tableRef"
          v-loading="isLoading"
          :data="pageList"
          :height="height - 300"
          @sort-change="sortChange"
          @row-click="rowClick"
          @selection-change="onSelectionCodeChange">
          <el-table-column type="selection" width="55" />
          <el-table-column type="index" :width="55 + 8 * (`${queryParams.pageNum}`.length - 1)" label="行号" fixed>
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="billName" label="租户编号" width="180" show-overflow-tooltip>
            <template #default="scope">
              <span class="C3481E3 pointer" @click="onDetail(scope.row.tenantId)">{{ scope.row.tenantCode }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="tenantName" label="租户简称" width="180" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.tenantName || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="tenantAccount" label="租户账号" width="180" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.tenantAccount || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="isEnabled" label="租户状态" width="120">
            <template #default="scope">
              <CommonTag
                :data="[
                  { name: '启用', value: 0, type: 'success' },
                  { name: '禁用', value: 1, type: 'danger' },
                ]"
                :value="scope.row.isEnabled"
              />
            </template>
          </el-table-column>
          <el-table-column prop="orgNameDefault" label="默认组织" width="180" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.orgNameDefault || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="pvName" label="产品类型" width="120" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.pvName || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column
            prop="availableCount"
            label="可用余量"
            sortable="custom"
            :sort-orders="['descending', 'ascending', null]"
            width="120"
            show-overflow-tooltip></el-table-column>
          <el-table-column prop="operatorName" label="更新人" width="120" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.operatorName || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column
            prop="updateTime"
            label="更新时间"
            sortable="custom"
            :sort-orders="['descending', 'ascending', null]"
            min-width="180"
            show-overflow-tooltip>
            <template #default="scope">
              <span>{{ scope.row.updateTime || '—' }}</span>
            </template>
          </el-table-column>
        </el-table>
        <pagination
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getPageList"
        />
      </div>
    </div>
    <!-- 余量变更 -->
    <el-dialog
      v-model="isShow"
      class="gw-dialog"
      width="600"
      :close-on-click-modal="false"
      @close="onClosePopup"
    >
      <template #header>
        <div class="title"><span></span>余量变更</div>
      </template>
      <el-form
        ref="infoFormRef"
        :model="infoForm"
        :rules="rules"
        label-width="86px"
        label-suffix="："
        class="gw-form main form"
        @submit.prevent
      >
        <el-row>
          <el-col :span="14">
            <el-form-item label="租户简称" prop="tenantName">
              <span>{{ infoForm.tenantName }}</span>
            </el-form-item>
            <el-form-item label="可用余量" prop="availableCount">
              <span>{{ infoForm.availableCount }}</span>
            </el-form-item>
            <el-form-item label="变更类型" prop="logType">
              <el-radio-group v-model="infoForm.logType" @change="radiochange">
                <el-radio :label="0">增量</el-radio>
                <el-radio :label="1">减量</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="变更数量" prop="changeCount">
              <el-input v-model.trim="infoForm.changeCount" maxlength="7" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button type="primary" :loading="isSubmit" @click="onSubmitData">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 余量明细 -->
    <el-dialog
      v-model="detailShow"
      class="gw-dialog"
      width="900"
      :close-on-click-modal="false"
    >
      <template #header>
        <div class="title"><span></span>余量明细</div>
      </template>
      <div class="main">
        <el-table
          ref="tableDetailRef"
          v-loading="detailLoading"
          :data="detailList"
          :height="240"
          @sort-change="sortDetailChange">
          <el-table-column type="index" :width="55 + 8 * (`${detailParams.pageNum}`.length - 1)" label="行号" fixed>
            <template #default="scope">
              <span>{{ (detailParams.pageNum - 1) * detailParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="logTypeName" label="明细类型" width="120" show-overflow-tooltip>
            <template #header>
              明细类型
              <ColumnFilter
                v-model:selectValue="detailParams.logType"
                is-checkbox
                :select-list="[
                  { name:'全部', value: 'all' },
                  { name:'增量', value: 0 },
                  { name:'减量', value: 1 },
                  { name:'消耗', value: 2 },
                  { name:'冻结', value: 3 },
                  { name:'释放', value: 4 },
                  { name:'补扣', value: 5 }
                ]"
                @on-change="filterChange"
              />
            </template>
            <template #default="scope">
              <span v-if="scope.row.logType === 0">增量</span>
              <span v-else-if="scope.row.logType === 1">减量</span>
              <span v-else-if="scope.row.logType === 2">消耗</span>
              <span v-else-if="scope.row.logType === 3">冻结</span>
              <span v-else-if="scope.row.logType === 4">释放</span>
              <span v-else-if="scope.row.logType === 5">补扣</span>
            </template>
          </el-table-column>
          <el-table-column prop="changeCount" label="变更数量" width="120" show-overflow-tooltip />
          <el-table-column prop="beforeCount" label="历史余量" width="120" show-overflow-tooltip />
          <el-table-column prop="operatorName" label="操作人" width="120" show-overflow-tooltip />
          <el-table-column
            prop="operateTime"
            label="操作时间"
            sortable="custom"
            :sort-orders="['descending', 'ascending', null]"
            min-width="180"
            show-overflow-tooltip></el-table-column>
        </el-table>
        <pagination
          v-model:page="detailParams.pageNum"
          v-model:limit="detailParams.pageSize"
          :total="detailTotal"
          @pagination="getDetailList"
        />
      </div>
    </el-dialog>
  </div>
</template>
<script setup name="ResourceEdm">
import { Search } from '@element-plus/icons-vue'
import { useWindowSize } from '@vueuse/core'
import ColumnFilter from '@/components/ColumnFilter'
import { useRouter } from 'vue-router'
import { tenantQuotaPageApi, logsTenantQuotaApi, quantityChangeApi } from '@/api/resource/edm'
import CommonTag from '@/components/CommonTag'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const router = useRouter()
const actionList = [
  {
    name: '余量变更',
    type: 'update',
    id: 1,
    permission: ['resource:edm:query'],
  },
  {
    name: '余量明细',
    type: 'delect',
    id: 2,
    permission: ['resource:edm:detail'],
  }
]
const isSubmit = ref(false)
const isLoading = ref(false)
const detailLoading = ref(false)
const isShow = ref(false)
const detailShow = ref(false)
const pageList = ref([])
const selectList = ref([])
const detailList = ref([])
const tableRef = ref()
const tableDetailRef = ref()
const total = ref(0)
const detailTotal = ref(0)
const data = reactive({
  queryParams: {
    keyword: '',
    pageNum: 1,
    pageSize: 10,
    sortField: '',
    sortMark: ''
  },
  infoForm: {
    changeCount: '',
    logType: 0,
    quotaId: '',
    availableCount: '',
    tenantName: '',
  },
  detailParams: {
    keyword: '',
    pageNum: 1,
    pageSize: 20,
    sortField: '',
    sortMark: '',
    tenantId: '',
    logType: [],
  }
})
const infoFormRef = ref()
const { queryParams, infoForm, detailParams } = toRefs(data)
const rules = {
  changeCount: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        if (!value && value !== 0) {
          callback(new Error('请输入变更数量'))
        } else if (!/^[1-9]\d*$/.test(value)) {
          callback(new Error('请输入大于零的整数'))
        } else {
          callback()
        }
      }
    },
  ],
}
// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (selectList.value.length === 0) {
    proxy.$modal.msgWarning('请选择租户！')
    return
  }
  if (selectList.value.length !== 1) {
    proxy.$modal.msgWarning('仅支持勾选一条数据')
    return
  }
  if (id === 1) { // 余量变更
    if (selectList.value[0].isEnabled === 1) {
      proxy.$modal.msgWarning('该租户已被禁⽤，不可设置')
      return
    }
    onAdd()
  } else if (id === 2) { // 余量明细
    resetDetailParams()
    detailParams.value.tenantId = selectList.value[0].tenantId
    detailShow.value = true
    getDetailList()
  }
}

const resetDetailParams = () => {
  detailParams.value = {
    keyword: '',
    pageNum: 1,
    pageSize: 20,
    sortField: '',
    sortMark: '',
    tenantId: '',
    logType: [],
  }
  tableDetailRef.value?.clearSort()
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}

const sortChange = ({ prop, order }) => {
  const val = order === 'descending' ? 'desc' : order === 'ascending' ? 'asc' : ''
  queryParams.value.sortField = ''
  queryParams.value.sortMark = ''
  if (prop === 'availableCount') {
    queryParams.value.sortField = 'available_count'
    queryParams.value.sortMark = val
  } else if (prop === 'updateTime') {
    queryParams.value.sortField = 'update_time'
    queryParams.value.sortMark = val
  }
  getPageList()
}
const sortDetailChange = ({ prop, order }) => {
  const val = order === 'descending' ? 'desc' : order === 'ascending' ? 'asc' : ''
  detailParams.value.sortField = ''
  detailParams.value.sortMark = ''
  if (prop === 'operateTime') {
    detailParams.value.sortField = 'operate_time'
    detailParams.value.sortMark = val
  }
  getDetailList()
}

const getDetailList = () => {
  detailLoading.value = true
  logsTenantQuotaApi(detailParams.value).then(res => {
    detailLoading.value = false
    detailList.value = res.data.records || []
    detailTotal.value = res.data.total || 0
  }).catch(() => {
    detailLoading.value = false
  })
}

const filterChange = () => {
  detailParams.value.pageNum = 1
  getDetailList()
}

// 获取分页数据
function getPageList() {
  isLoading.value = true
  tenantQuotaPageApi(queryParams.value).then(res => {
    isLoading.value = false
    pageList.value = res.data.records
    total.value = res.data.total
  }).catch(() => {
    isLoading.value = false
  })
}

const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
})

// 搜索
function onSearch() {
  queryParams.value.pageNum = 1
  getPageList()
}
function onSearchFilter() {
  if (!queryParams.value.keyword) {
    onSearch()
  }
}

function onSelectionCodeChange(val) {
  selectList.value = val
}

// 查看租户详情
function onDetail(tenantId) {
  router.push({ name: 'TenantDetail', params: { tenantId }})
}

const radiochange = () => {
  infoForm.value.changeCount = ''
  infoFormRef.value.clearValidate()
}

function onSubmitData() {
  infoFormRef.value.validate(valid => {
    if (valid) {
      if (isSubmit.value) return
      isSubmit.value = true
      const params = JSON.parse(JSON.stringify(infoForm.value))
      delete params.availableCount
      delete params.tenantName
      quantityChangeApi(params).then(() => {
        proxy.$modal.msgSuccess('操作成功')
        onClosePopup()
        getPageList()
      }).finally(() => {
        isSubmit.value = false
      })
    } else {
      console.log('error submit')
    }
  })
}
// 新增
function onAdd() {
  // reset()
  infoForm.value.quotaId = selectList.value[0].quotaId
  infoForm.value.availableCount = selectList.value[0].availableCount
  infoForm.value.tenantName = selectList.value[0].tenantName
  isShow.value = true
}

// 关闭弹窗
function onClosePopup() {
  reset()
  isShow.value = false
}
// 重置表单
function reset() {
  infoForm.value = {
    changeCount: '',
    logType: 0,
    quotaId: '',
    availableCount: '',
    tenantName: '',
  }
  infoFormRef.value.resetFields()
}

onMounted(() => {
  getPageList()
})
</script>

<style lang="scss" scoped>
  .app-container {
    background: #fff;

    .data-content{
      padding: 15px 20px 0 20px;

      .search {
        padding-bottom: 15px;
      }
    }
  }
</style>
