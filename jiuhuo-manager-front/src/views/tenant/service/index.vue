<template>
  <div class="mt10">
    <ActionMenu :data="actionMenu"  @action-click="menuClick" />
    <div class="table">
      <!-- 查询行 -->
      <div class="query">
        <el-input v-model.trim="params.keyword" placeholder="租户编号、租户名称" style="width: 300px" @keyup.enter="handleQuery">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="handleQuery" />
          </template>
        </el-input>
        <el-date-picker
            v-model="params.billDateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="单据日期开始"
            end-placeholder="单据日期结束"
            style="width: 360px; margin-left: 15px"
            @change="handleQuery"
        />
        <div class="query-btns">
          <el-button @click="handleQuery">查询</el-button>
          <el-button @click="handleReset">重置</el-button>
        </div>
      </div>

      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 325" row-key="rowKey" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="38" align="center" :resizable="false" fixed/>
        <el-table-column label="订单编号" width="140"  show-overflow-tooltip fixed>
          <template #default="scope">
            <el-link :underline="false" type="primary" @click="lookDetail(scope.row)">{{ emptyToDash(scope.row.orderNo) }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="单据日期" prop="billDate" :min-width="100"  :formatter="dashFormatter" />
        <el-table-column label="创建人" width="120">
          <template #header>
            创建人
            <ColumnFilter
              v-model:selectValue="params.createUser"
              is-checkbox
              :select-list="creatorFilterList"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">{{ emptyToDash(scope.row.createUserName) }}</template>
        </el-table-column>
        <el-table-column label="租户名称" prop="tenantName" :min-width="120" show-overflow-tooltip :formatter="dashFormatter" />
        <el-table-column label="租户编码" prop="tenantCode" :min-width="100" show-overflow-tooltip :formatter="dashFormatter" />
        <el-table-column label="租户状态" width="100">
          <template #header>
            租户状态
            <ColumnFilter
              v-model:selectValue="params.tenantStatus"
              :select-list="tenantStatusList"
              is-checkbox
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag v-if="scope.row.tenantStatus !== null && scope.row.tenantStatus !== undefined" :data="tenantStatusEnum" :value="scope.row.tenantStatus" />
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="服务类型" width="120">
          <template #header>
            服务类型
            <ColumnFilter
              v-model:selectValue="params.serviceType"
              is-checkbox
              :select-list="serviceTypeList"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">{{ serviceTypeMap[scope.row.serviceType] || '—' }}</template>
        </el-table-column>
        <el-table-column label="商品名称" prop="productName" :min-width="130" show-overflow-tooltip :formatter="dashFormatter" />
        <el-table-column label="数量" prop="quantity" width="70" :formatter="dashFormatter" />
        <el-table-column label="订单原价" width="150">
          <template #default="scope">{{ formatMoneyCny(scope.row.originalAmount) }}</template>
        </el-table-column>
        <el-table-column label="实付金额" width="150">
          <template #default="scope">
            <span>{{ formatMoneyCny(scope.row.actualAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="订单状态" width="100">
          <template #header>
            订单状态
            <ColumnFilter
              v-model:selectValue="params.orderStatus"
              :select-list="orderStatusList"
              is-checkbox
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag v-if="scope.row.orderStatus !== null && scope.row.orderStatus !== undefined" :data="orderStatusEnum" :value="scope.row.orderStatus" />
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="付款状态" width="100" >
          <template #header>
            付款状态
            <ColumnFilter
              v-model:selectValue="params.payStatus"
              :select-list="payStatusList"
              is-checkbox
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag v-if="scope.row.payStatus !== null && scope.row.payStatus !== undefined" :data="payStatusEnum" :value="scope.row.payStatus" />
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" :min-width="100">
          <template #header>
            支付方式
            <ColumnFilter
              v-model:selectValue="params.payMethod"
              is-checkbox
              :select-list="payTypeList"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">{{ payMethodMap[scope.row.payMethod] || '—' }}</template>
        </el-table-column>
      </el-table>
      <pagination
        v-show="total > 0"
        v-model:page="params.pageNum"
        v-model:limit="params.pageSize"
        :total="total"
        @pagination="getList" />
    </div>
  </div>
</template>
<script setup>
import { Search } from '@element-plus/icons-vue'
import ActionMenu from '@/components/ActionMenu'
import CommonTag from '@/components/CommonTag'
import ColumnFilter from '@/components/ColumnFilter'
import { useWindowSize } from '@vueuse/core'
import {
  tenantStatusEnum,
  orderStatusEnum,
  payStatusEnum,
  serviceTypeOptions,
  payTypeOptions,
  serviceTypeMap,
  payMethodMap,
} from './recode'
import {
  pageServiceOrder,
  deleteServiceOrderDrafts,
  listServiceOrderCreators,
} from '@/api/tenant/serviceOrder'
import {useRoute, useRouter} from "vue-router";
import {getCurrentInstance, reactive, watch} from "vue";
import {formatMoney} from "../../../utils/util";
import dayjs from "dayjs";

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const router = useRouter()
const route = useRoute()
// 单据日期默认范围：今天往前推半年
const getDefaultDateRange = () => [
  dayjs().subtract(6, 'month').format('YYYY-MM-DD'),
  dayjs().format('YYYY-MM-DD'),
]
const params = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 20,
  billDateRange: getDefaultDateRange(),
  tenantStatus: [],
  serviceType: [],
  orderStatus: [],
  payStatus: [],
  payMethod: [],
  createUser: [],
})
const selectedRows = ref([]) // 勾选的明细行（同单多行）
const list = ref([])
const loading = ref(false)
const total = ref(0)
const tableRef = ref()

// 操作按钮
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:tenant:serviceOrder:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:tenant:serviceOrder:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:tenant:serviceOrder:delete'],
  },
])

// 筛选项：多选的带"全部"，单选的用清空按钮恢复"全部"
// 筛选项：后端均已支持多选数组，统一带"全部"多选框
const tenantStatusList = [{ name: '全部', value: 'all' }, ...tenantStatusEnum]
const orderStatusList = [{ name: '全部', value: 'all' }, ...orderStatusEnum]
const payStatusList = [{ name: '全部', value: 'all' }, ...payStatusEnum]
const serviceTypeList = [{ name: '全部', value: 'all' }, ...serviceTypeOptions]
const payTypeList = [{ name: '全部', value: 'all' }, ...payTypeOptions]

// 创建人动态筛选：选项取自订单表实际创建人（非全量用户），进入列表时刷新
const creators = ref([])
const creatorFilterList = computed(() => [
  { name: '全部', value: 'all' },
  ...creators.value.map(item => ({ name: item.createUserName, value: item.createUserId })),
])
const loadCreators = () => {
  listServiceOrderCreators().then(res => {
    creators.value = res.data || []
  }).catch(() => {})
}


// 行单击事件
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}

/** 选择条数（同单多行，按订单去重后操作） */
const handleSelectionChange = (selection) => {
  selectedRows.value = selection
}
// 勾选行对应的订单ID集合
const selectedOrderIds = () => [...new Set(selectedRows.value.map(item => item.orderId))]
// 勾选行是否全部为未完成单
const isAllUnfinished = () => selectedRows.value.every(item => item.orderStatus === 0)

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    router.push({ name: 'TenantServiceData', params: { id: '0' }})
  } else if (id === 2) { // 修改
    handleEdit()
  } else if (id === 3) { // 删除
    handleDelete()
  }
}

// 修改（仅未完成单，进编辑页回显详情）
const handleEdit = () => {
  if (selectedRows.value.length === 0) {
    proxy.$modal.msgWarning('请选择要修改的订单')
    return
  }
  const orderIds = selectedOrderIds()
  if (orderIds.length !== 1) {
    proxy.$modal.msgWarning('请选择单一订单')
    return
  }
  if (!isAllUnfinished()) {
    proxy.$modal.msgWarning('已完成的订单不允许修改')
    return
  }
  router.push({ name: 'TenantServiceData', params: { id: String(orderIds[0]) }})
}

// 删除（批量，含任一已完成则整批拦截）
const handleDelete = () => {
  if (selectedRows.value.length === 0) {
    proxy.$modal.msgWarning('请选择要删除的订单')
    return
  }
  if (!isAllUnfinished()) {
    proxy.$modal.msgWarning('已完成的订单不允许删除')
    return
  }
  const orderIds = selectedOrderIds()
  proxy.$modal.confirm('是否确认删除选中的订单？').then(() => {
    return deleteServiceOrderDrafts({ orderIds })
  }).then(() => {
    proxy.$modal.msgSuccess('删除成功！')
    getList()
  }).catch(() => {})
}

// 查看订单详情
const lookDetail = (row) => {
  router.push({ name: 'TenantServiceDetail', params: { id: String(row.orderId) }})
}

// 确认筛选
const filterChange = () => {
  params.pageNum = 1
  getList()
}

// 多选筛选项去掉"全部"
// 空值统一展示为 —（0 不算空）
const emptyToDash = (val) => (val === null || val === undefined || val === '' ? '—' : val)
// el-table-column formatter 形式的空值兜底
const dashFormatter = (row, column, cellValue) => emptyToDash(cellValue)
// 金额展示：有值带￥，空值展示 —
const formatMoneyCny = (val) => {
  const text = formatMoney(val)
  return text === '' ? '—' : `￥${text}`
}

const cleanList = (arr) => (arr || []).filter(v => v !== 'all')

// 一单多商品按明细行拍平展示（同单多行，单头字段相同；注意单头与行都有 originalAmount，需分开取）
const flattenOrders = (records) => {
  const rows = []
  records.forEach(order => {
    const base = {
      orderId: order.orderId,
      orderNo: order.orderNo,
      tenantCode: order.tenantCode,
      tenantName: order.tenantName,
      tenantStatus: order.tenantStatus,
      createUserName: order.createUserName,
      billDate: order.billDate,
      originalAmount: order.originalAmount,
      actualAmount: order.actualAmount,
      orderStatus: order.orderStatus,
      submitTime: order.submitTime,
      payStatus: order.payStatus,
      payMethod: order.payMethod,
      remark: order.remark,
    }
    const items = order.items && order.items.length ? order.items : [{}]
    items.forEach((item, index) => {
      rows.push({
        ...base,
        serviceType: item.serviceType,
        productName: item.productName,
        quantity: item.quantity,
        lineAmount: item.originalAmount,
        rowKey: `${order.orderId}_${item.itemId ?? index}`,
      })
    })
  })
  return rows
}

// 查询数据
const getList = () => {
  loading.value = true
  pageServiceOrder({
    pageNum: params.pageNum,
    pageSize: params.pageSize,
    keyword: params.keyword || undefined,
    tenantStatus: cleanList(params.tenantStatus),
    serviceType: cleanList(params.serviceType),
    orderStatus: cleanList(params.orderStatus),
    payStatus: cleanList(params.payStatus),
    payMethod: cleanList(params.payMethod),
    createUserIds: cleanList(params.createUser),
    billDateStart: params.billDateRange?.[0] || undefined,
    billDateEnd: params.billDateRange?.[1] || undefined,
  }).then(res => {
    const records = res.data?.records || []
    list.value = flattenOrders(records)
    total.value = res.data?.total || 0
    loading.value = false
  }).catch(() => {
    loading.value = false
  })
}

// 搜索
const handleQuery = () => {
  params.pageNum = 1
  getList()
}

// 重置
const handleReset = () => {
  params.pageNum = 1
  params.keyword = ''
  params.billDateRange = getDefaultDateRange()
  params.tenantStatus = []
  params.serviceType = []
  params.orderStatus = []
  params.payStatus = []
  params.payMethod = []
  params.createUser = []
  getList()
}

// 页面被 keep-alive 缓存，监听路由进入本页时刷新列表
// （详情页提交/确认收款、编辑页保存后返回都能看到最新状态）
watch(() => route.fullPath, () => {
  if (route.name !== 'TenantService') return
  getList()
  loadCreators()
}, { immediate: true })

</script>
<style lang="scss" scoped>
  .table {
    padding: 20px 20px 20px 20px;
    background-color: #fff;
    .query {
      display: flex;
      align-items: center;
      // justify-content: space-between;
      padding: 0 0 15px 0;
      :deep(.el-input__wrapper){
        flex-grow: initial;
        width: 100%;
      }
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
      .query-btns {
        margin-left: 15px;
        :deep(.el-button + .el-button) {
          margin-left: 15px;
        }
      }
    }
    .operate-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 0 0 10px 0;
      .tips {
        font-size: 12px;
        color: #9A9A9A;
      }
    }
  }

</style>
