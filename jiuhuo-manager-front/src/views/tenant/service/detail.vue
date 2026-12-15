<template>
  <div>
    <el-form
        ref="basicFormRef"
        v-loading="isLoading"
        :model="infoForm"
        label-width="90px"
        class="gw-form C404041"
        label-suffix="："
    >
      <!-- 操作按钮 -->
      <ActionMenu class="action_menu_sticky" :data="actionMenu" @action-click="menuClick" />
      <div>
        <!-- 基本信息 -->
        <div class="basic-info mb10">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="订单编号" prop="orderNo">
                <el-input :model-value="emptyToDash(infoForm.orderNo)" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="单据状态" prop="orderStatus">
                <el-input :model-value="orderStatusMap[infoForm.orderStatus] || '—'" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户名称" prop="tenantName">
                <el-input :model-value="emptyToDash(infoForm.tenantName)" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户编码" prop="tenantCode">
                <el-input :model-value="emptyToDash(infoForm.tenantCode)" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="单据日期" prop="billDate">
                <el-input :model-value="emptyToDash(infoForm.billDate)" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建人" prop="createUserName">
                <el-input :model-value="emptyToDash(infoForm.createUserName)" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注" prop="remark">
                <el-input
                    :model-value="emptyToDash(infoForm.remark)"
                    type="textarea"
                    style="width: 100%"
                    disabled
                    :autosize="{ minRows: 1, maxRows: 3 }"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <!-- 产品信息 -->
        <div class="basic-info mb10">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            产品信息
          </div>
          <el-table :data="infoForm.items" >
            <el-table-column label="服务类型" width="150">
              <template #default="scope">{{ serviceTypeMap[scope.row.serviceType] || '—' }}</template>
            </el-table-column>
            <el-table-column label="商品名称" min-width="160" show-overflow-tooltip>
              <template #default="scope">{{ emptyToDash(scope.row.productName) }}</template>
            </el-table-column>
            <el-table-column label="类型" width="120">
              <template #default="scope">{{ orderTypeMap[scope.row.orderType] || '—' }}</template>
            </el-table-column>
            <el-table-column label="数量" width="120">
              <template #default="scope">{{ emptyToDash(scope.row.quantity) }}</template>
            </el-table-column>
            <el-table-column label="单价（元）" width="150">
              <template #default="scope">{{ emptyToDash(formatMoney(scope.row.unitPrice)) }}</template>
            </el-table-column>
          </el-table>
        </div>
        <!-- 金额信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            金额信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="订单原价" prop="originalAmount">
                <el-input :model-value="emptyToDash(formatMoney(infoForm.originalAmount))" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="实付金额" prop="actualAmount">
                <el-input :model-value="emptyToDash(formatMoney(infoForm.actualAmount))" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="付款方式" prop="payMethod">
                <el-input :model-value="payMethodMap[infoForm.payMethod] || '—'" disabled />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup name="TenantServiceDetail">
import {computed, getCurrentInstance, ref, watch} from "vue";
import { useRoute, useRouter } from "vue-router";
import { formatMoney } from "@/utils/util";
import { serviceTypeOptions, orderTypeOptions, payTypeOptions, orderStatusMap } from "@/views/tenant/service/recode";
import { getServiceOrderDetail, serviceOrderPayConfirm, submitServiceOrder } from "@/api/tenant/serviceOrder";

const { proxy } = getCurrentInstance()
const route = useRoute()
const router = useRouter()

const isLoading = ref(false)
const orderId = computed(() => route.params.id)
// 按钮状态依赖单据状态
const orderStatus = ref(null)
const payStatus = ref(null)

const infoForm = ref({
  orderNo: '',
  orderStatus: null,
  tenantName: '',
  tenantCode: '',
  billDate: '',
  createUserName: '',
  remark: '',
  items: [],
  originalAmount: null,
  actualAmount: null,
  payMethod: null,
})

const serviceTypeMap = Object.fromEntries(serviceTypeOptions.map(item => [item.value, item.name]))
const orderTypeMap = Object.fromEntries(orderTypeOptions.map(item => [item.value, item.name]))
const payMethodMap = Object.fromEntries(payTypeOptions.map(item => [item.value, item.name]))

// 空值统一展示为 —（0 不算空）
const emptyToDash = (val) => (val === null || val === undefined || val === '' ? '—' : val)
const getSpan = () => ({ xs: 24, sm: 12, lg: 8, xl: 6 })

// 操作按钮：保存恒置灰；修改仅未完成单可用；确认收款仅已完成且未付款可用（收款后不可逆）
const actionMenu = computed(() => ([
  {
    id: 1,
    name: '保存',
    disabled: true,
  },
  {
    id: 2,
    name: '修改',
    disabled: orderStatus.value !== 0,
    permission: ['sys:tenant:serviceOrder:edit'],
  },
  {
    id: 4,
    name: '提交订单',
    disabled: orderStatus.value !== 0,
    permission: ['sys:tenant:serviceOrder:submit'],
  },
  {
    id: 3,
    name: '确认收款',
    disabled: !(orderStatus.value === 1 && payStatus.value === 0),
    permission: ['sys:tenant:serviceOrder:payConfirm'],
  },
]))

// 操作按钮点击
const menuClick = (item) => {
  const { id } = item
  if (id === 2) { // 修改：跳编辑页
    router.push({ name: 'TenantServiceData', params: { id: String(orderId.value) }})
  } else if (id === 4) { // 提交订单（草稿提交，仅未完成单，服务端无幂等依赖确认弹窗+防抖）
    proxy.$modal.confirm('提交后将立即变更该租户服务余量，已完成订单不可修改或删除').then(() => {
      return submitServiceOrder({ orderId: orderId.value })
    }).then(() => {
      proxy.$modal.msgSuccess('提交成功')
      backToList()
    }).catch(() => {})
  } else if (id === 3) { // 确认收款（不触发资源联动，仅改付款状态）
    proxy.$modal.confirm('确认已收到该笔订单款项？确认后不可逆').then(() => {
      return serviceOrderPayConfirm({ orderId: orderId.value })
    }).then(() => {
      proxy.$modal.msgSuccess('操作成功')
      backToList()
    }).catch(() => {})
  }
}

// 提交/收款成功后关闭当前详情页标签并回列表
const backToList = () => {
  proxy.$tab.closeOpenPage({ name: 'TenantService' })
}

// 加载详情
const initPage = () => {
  isLoading.value = true
  getServiceOrderDetail(orderId.value).then(res => {
    const detail = res.data || {}
    orderStatus.value = detail.orderStatus
    payStatus.value = detail.payStatus
    infoForm.value = {
      orderNo: detail.orderNo || '',
      orderStatus: detail.orderStatus ?? null,
      tenantName: detail.tenantName || '',
      tenantCode: detail.tenantCode || '',
      billDate: detail.billDate || '',
      createUserName: detail.createUserName || '',
      remark: detail.remark || '',
      items: detail.items || [],
      originalAmount: detail.originalAmount,
      actualAmount: detail.actualAmount,
      payMethod: detail.payMethod,
    }
  }).catch(() => {}).finally(() => {
    isLoading.value = false
  })
}

// 页面被 keep-alive 缓存，监听路由进入本页时重新加载最新数据
watch(() => route.fullPath, () => {
  if (route.name !== 'TenantServiceDetail') return
  initPage()
}, { immediate: true })
</script>
<style scoped lang="scss">
.el-form-item--default{
  margin-bottom: 20px;
  .el-form-item__error{
    padding-top: 4px;
  }
}
</style>
