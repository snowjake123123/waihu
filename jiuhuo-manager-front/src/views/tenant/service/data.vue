<template>
  <div>
    <el-form
        ref="basicFormRef"
        v-loading="isSubmit"
        :model="infoForm"
        :rules="infoFormRules"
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
                <el-input v-model.trim="infoForm.orderNo" disabled placeholder="保存时自动生成"></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="单据状态" prop="orderStatus">
                <el-input :model-value="orderStatusMap[infoForm.orderStatus] ?? ''" disabled></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户名称" prop="tenantId" class="gw-select-wrap">
                <TableSelect
                  v-model="infoForm.tenantId"
                  :is-search="true"
                  :data="tenantList"
                  table-title="租户"
                  placeholder="租户编号、租户名称"
                  :columns="tenantColumns"
                  :tablecolumn="tenantColumns"
                  :query-params="tenantParams"
                  :total="tenantsTotal"
                  :disable-ids="tenantDisableIds"
                  :alias="tenantAlias"
                  value="tenantId"
                  label="tenantName"
                  @get-popup-page-list="getTenantPageList"
                  @on-change="onTenantChange"
                />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户编码" prop="tenantCode">
                <el-input v-model.trim="infoForm.tenantCode" disabled></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="单据日期" prop="billDate">
                <el-date-picker
                    v-model="infoForm.billDate"
                    type="date"
                    format="YYYY-MM-DD"
                    value-format="YYYY-MM-DD"
                    placeholder="选择日期"
                >
                </el-date-picker>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建人" prop="createUserName">
                <el-input v-model.trim="infoForm.createUserName" disabled/>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="备注" prop="remark">
                <el-input
                    v-model="infoForm.remark"
                    type="textarea"
                    style="width: 100%"
                    :maxlength="REMARK_MAX_LENGTH"
                    :autosize="{ minRows: 1, maxRows: 3 }"
                />
                <div class="remake">
                  <span class="remake-btn" @click="handleInsertText('赠送')">赠送</span>
                  <span class="remake-btn" @click="handleInsertText('套餐附赠')">套餐附赠</span>
                </div>
              </el-form-item>
            </el-col>
          </el-row>

        </div>
        <div class="basic-info  mb10">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            产品信息
          </div>
          <el-table ref="tableRef" :data="infoForm.items" >
            <el-table-column label="服务类型" width="150">
              <template #default="scope">
                <el-form-item label-width="0" :prop="`items.${scope.$index}.serviceType`" :rules="rowRules.serviceType">
                  <el-select v-model="scope.row.serviceType" placeholder="请选择" @change="onServiceTypeChange(scope.row)">
                    <el-option v-for="item in serviceTypeOptions" :key="item.value" :label="item.name" :value="item.value"></el-option>
                  </el-select>
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="商品名称" min-width="160">
              <template #default="scope">
                <el-form-item label-width="0" :prop="`items.${scope.$index}.productId`" :rules="rowRules.productId">
                  <el-select v-model="scope.row.productId" :disabled="!scope.row.serviceType" placeholder="请先选择服务类型" @change="onProductChange(scope.row)">
                    <el-option v-for="item in productsOfType(scope.row.serviceType)" :key="item.productId" :label="item.productName" :value="item.productId"></el-option>
                  </el-select>
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="类型" width="120">
              <template #default="scope">
                <el-form-item label-width="0" :prop="`items.${scope.$index}.orderType`">
                  <el-select v-model="scope.row.orderType" placeholder="请选择">
                    <el-option v-for="item in orderTypeOptions" :key="item.value" :label="item.name" :value="item.value"></el-option>
                  </el-select>
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="数量" width="120">
              <template #default="scope">
                <el-form-item label-width="0" :prop="`items.${scope.$index}.quantity`" :rules="rowRules.quantity">
                  <el-input-number
                      v-model="scope.row.quantity"
                      class="quantity-input"
                      :min="1"
                      :precision="0"
                      :step="1"
                      :controls="false"
                      :disabled="isQuantityLocked(scope.row)"
                      style="width: 100%"
                  />
                </el-form-item>
              </template>
            </el-table-column>
            <el-table-column label="单价（元）" width="150">
              <template #default="scope">
                <el-form-item label-width="0" :prop="`items.${scope.$index}.unitPrice`" :rules="rowRules.unitPrice">
                  <AmountInput v-model="scope.row.unitPrice" :min="0" :max="999999999999" placeholder="请输入" clearable/>
                </el-form-item>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            金额信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="订单原价" prop="originalAmount">
                <el-input :model-value="formatMoney(originalAmount)" disabled />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="实付金额" prop="actualAmount">
                <AmountInput
                  v-model="infoForm.actualAmount"
                  :min="0"
                  :max="99999999"
                  placeholder="请输入"
                  clearable
                />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="付款方式" prop="payMethod">
                <el-select v-model="infoForm.payMethod" placeholder="请选择">
                  <el-option
                      v-for="item in payTypeOptions"
                      :key="item.value"
                      :label="item.name"
                      :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup name="TenantServiceData">
import {computed, getCurrentInstance, nextTick, ref, watch} from "vue";
import { useRoute } from "vue-router";
import dayjs from "dayjs";
import { getCreateUserAndTime, formatMoney, moneyToNumber } from "@/utils/util";
import { payTypeOptions, serviceTypeOptions, orderTypeOptions, orderStatusMap } from "@/views/tenant/service/recode";
import {
  saveServiceOrderDraft,
  updateServiceOrderDraft,
  submitServiceOrder,
  getServiceOrderDetail,
  getServiceProductList,
  pageServiceTenant,
} from "@/api/tenant/serviceOrder";

const { proxy } = getCurrentInstance()
const route = useRoute()

const basicFormRef = ref(null)
const tableRef = ref(null)
const isSubmit = ref(false) // 提交/保存中（防重复点击）
// 备注最大长度
const REMARK_MAX_LENGTH = 200

// 路由带 orderId = 编辑草稿，否则新增
const orderId = computed(() => (route.params.id && route.params.id !== '0' ? route.params.id : null))

const infoForm = ref({
  orderNo: '',
  // 单据状态：新增默认未完成，编辑从详情获取（仅展示不提交）
  orderStatus: 0,
  tenantId: '',
  // 租户编码：选择租户带出 / 编辑从详情回显（仅展示不提交）
  tenantCode: '',
  billDate: '',
  createUserName: '',
  remark: '',
  items: [],
  // 订单原价 = Σ行小计（前端实时展示，服务端为准），不需要提交
  actualAmount: '',
  payMethod: '',
})

// 必填校验
const infoFormRules = {
  tenantId: [
    { required: true, trigger: 'change', message: '请选择租户' },
  ],
  actualAmount: [
    { required: true, trigger: 'change', message: '请输入实付金额' },
  ],
  payMethod: [
    { required: true, trigger: 'change', message: '请选择付款方式' },
  ],
}

// 明细行必填校验（行 prop 带 index，需在 el-form-item 上内联 rules）
const rowRules = {
  serviceType: [
    { required: true, trigger: 'change', message: '请选择服务类型' },
  ],
  productId: [
    { required: true, trigger: 'change', message: '请选择商品' },
  ],
  quantity: [
    { required: true, trigger: 'change', message: '请输入数量' },
  ],
  unitPrice: [
    { required: true, trigger: 'change', message: '请输入单价' },
  ],
}

// ===================== 租户选择 =====================
const tenantList = ref([])
const tenantsTotal = ref(0)
const tenantParams = ref({ keyword: '', pageNum: 1, pageSize: 20 })
const tenantAlias = ref('') // 编辑回显租户名称
// 下拉展示列和弹窗表格列
const tenantColumns = [
  { label: '租户编码', value: 'tenantCode', width: 150 },
  { label: '租户名称', value: 'tenantName' }
]
// 停用租户置灰不可选（选中后提交会被服务端拦截）
const tenantDisableIds = computed(() => tenantList.value.filter(item => item.tenantStatus === 1).map(item => item.tenantId))

// 租户列表请求：下拉筛选、弹窗搜索、翻页、打开弹窗时都会触发
function getTenantPageList (data) {
  tenantParams.value = data
  pageServiceTenant(data).then(res => {
    tenantList.value = res.data?.records || []
    tenantsTotal.value = res.data?.total || 0
  })
}

// 选择/切换租户：on-change 只抛 id，回租户列表反查整行带出租户编码
function onTenantChange (val) {
  const tenant = tenantList.value.find(item => String(item.tenantId) === String(val))
  infoForm.value.tenantCode = tenant?.tenantCode || ''
}

// ===================== 明细行 =====================
// 全部启用商品（服务类型联动第二级下拉），一次拉取后前端按类型过滤
const allProducts = ref([])
function loadProducts () {
  getServiceProductList({}).then(res => {
    allProducts.value = res.data || []
  })
}
const productsOfType = (serviceType) => allProducts.value.filter(item => item.serviceType === serviceType)

function createItemRow () {
  return {
    serviceType: '',
    productId: '',
    orderType: 1, // 不传默认 1 增加
    quantity: 1,
    unitPrice: '',
  }
}

// 版本套餐 / 功能模块行数量锁定为 1（服务端强校验兜底）
const isQuantityLocked = (row) => row.serviceType === 1 || row.serviceType === 2

// 切换服务类型：清空商品/单价，数量按规则重置
function onServiceTypeChange (row) {
  row.productId = ''
  row.unitPrice = ''
  row.quantity = 1
}

// 选中商品：单价默认取标准单价（按两位小数格式化回填）
function onProductChange (row) {
  const product = productsOfType(row.serviceType).find(item => String(item.productId) === String(row.productId))
  row.unitPrice = product ? formatMoney(product.standardPrice) : ''
}

// 行小计 = 数量 × 单价（不再单独展示，用于订单原价汇总）
const rowAmount = (row) => {
  const price = moneyToNumber(row.unitPrice)
  const quantity = Number(row.quantity) || 0
  if (price === null || !quantity) return 0
  return price * quantity
}

// 订单原价 = Σ行小计
const originalAmount = computed(() => {
  let total = 0
  infoForm.value.items.forEach(row => {
    total += rowAmount(row)
  })
  return Math.round(total * 100) / 100
})

// ===================== 操作按钮 =====================
const actionMenu = computed(() => ([
  {
    id: 1,
    name: '保存草稿',
    permission: [orderId.value ? 'sys:tenant:serviceOrder:edit' : 'sys:tenant:serviceOrder:add'],
  },
  {
    id: 2,
    name: '提交订单',
    permission: ['sys:tenant:serviceOrder:submit'],
  },
]))
const getSpan = () => {
  return { xs: 24, sm: 12, lg: 8, xl: 6 }
}

// 操作按钮点击
const menuClick = (item) => {
  if (isSubmit.value) return
  const { id } = item
  if (id === 1) {
    // 保存草稿
    saveDraft()
  } else if (id === 2) {
    // 提交订单
    submitOrder()
  }
}

// 组装保存/提交入参
function buildPayload () {
  return {
    tenantId: infoForm.value.tenantId || undefined,
    billDate: infoForm.value.billDate || undefined,
    // 未选商品的行服务端会跳过，提交前有整体校验
    items: infoForm.value.items
        .filter(row => row.productId)
        .map(row => ({
          productId: row.productId,
          orderType: row.orderType || 1,
          quantity: isQuantityLocked(row) ? 1 : (Number(row.quantity) || 1),
          unitPrice: moneyToNumber(row.unitPrice) ?? undefined,
        })),
    actualAmount: moneyToNumber(infoForm.value.actualAmount) ?? undefined,
    payMethod: infoForm.value.payMethod ?? undefined,
    remark: infoForm.value.remark || '',
  }
}

// 保存草稿（必填校验通过后才能保存；新增走 saveDraft，编辑走 updateDraft）
function saveDraft () {
  basicFormRef.value.validate().then(() => {
    isSubmit.value = true
    const payload = buildPayload()
    const request = orderId.value
        ? updateServiceOrderDraft({ ...payload, orderId: orderId.value })
        : saveServiceOrderDraft(payload)
    request.then(() => {
      proxy.$modal.msgSuccess('保存成功')
      backToList()
    }).catch(() => {}).finally(() => {
      isSubmit.value = false
    })
  }).catch(() => {})
}

// 提交订单（必填校验 + 明细校验 + 二次确认；服务端无幂等，防止连点）
function submitOrder () {
  basicFormRef.value.validate().then(() => {
    const filledRows = infoForm.value.items.filter(row => row.productId)
    if (filledRows.length === 0) {
      proxy.$modal.msgWarning('订单明细为空，无法提交')
      return
    }
    if (filledRows.length !== infoForm.value.items.length) {
      proxy.$modal.msgWarning('存在未选择商品的明细行，无法提交')
      return
    }
    proxy.$modal.confirm('提交后将立即变更该租户服务余量，已完成订单不可修改或删除').then(() => {
      isSubmit.value = true
      let request
      if (orderId.value) {
        // 草稿提交：先保存当前编辑内容，再以草稿ID提交
        request = updateServiceOrderDraft({ ...buildPayload(), orderId: orderId.value })
            .then(() => submitServiceOrder({ orderId: orderId.value }))
      } else {
        // 直接提交：新建即完成
        request = submitServiceOrder(buildPayload())
      }
      return request
    }).then(() => {
      proxy.$modal.msgSuccess('提交成功')
      backToList()
    }).catch(() => {}).finally(() => {
      isSubmit.value = false
    })
  }).catch(() => {})
}

// 保存/提交成功后关闭当前编辑页标签并回列表
function backToList () {
  proxy.$tab.closeOpenPage({ name: 'TenantService' })
}

// 点击标签往备注末尾拼接文本
function handleInsertText (text) {
  const remark = infoForm.value.remark || ''
  infoForm.value.remark = (remark + text).slice(0, REMARK_MAX_LENGTH)
}

// 重置表单（新增默认一行明细、单据日期默认当日）
function resetInfoForm () {
  infoForm.value = {
    orderNo: '',
    orderStatus: 0,
    tenantId: '',
    tenantCode: '',
    billDate: dayjs().format('YYYY-MM-DD'),
    createUserName: '',
    remark: '',
    items: [createItemRow()],
    actualAmount: '',
    payMethod: '',
  }
  tenantAlias.value = ''
}

// 页面初始化
const initPage = () => {
  if (!allProducts.value.length) loadProducts()
  if (!orderId.value) {
    resetInfoForm()
    infoForm.value.createUserName = getCreateUserAndTime().createName
    // 重置赋值会触发 el-select/el-input 的 change 校验，等回显完统一清掉红字
    nextTick(() => basicFormRef.value?.clearValidate())
    return
  }
  // 编辑草稿：加载详情回显
  isSubmit.value = true
  resetInfoForm()
  getServiceOrderDetail(orderId.value).then(res => {
    const detail = res.data || {}
    infoForm.value.orderNo = detail.orderNo || ''
    infoForm.value.orderStatus = detail.orderStatus ?? 0
    infoForm.value.tenantId = detail.tenantId ?? ''
    tenantAlias.value = detail.tenantName || ''
    infoForm.value.tenantCode = detail.tenantCode || ''
    infoForm.value.billDate = detail.billDate || ''
    infoForm.value.createUserName = detail.createUserName || ''
    infoForm.value.payMethod = detail.payMethod ?? ''
    infoForm.value.remark = detail.remark || ''
    infoForm.value.items = (detail.items || []).map(item => ({
      serviceType: item.serviceType,
      productId: item.productId,
      orderType: item.orderType || 1,
      quantity: item.quantity || 1,
      unitPrice: item.unitPrice !== null && item.unitPrice !== undefined ? formatMoney(item.unitPrice) : '',
    }))
    infoForm.value.actualAmount = formatMoney(detail.actualAmount)
    // 回显赋值同样会触发 change 校验（付款方式为空时会报必填红字），回显完统一清掉
    nextTick(() => basicFormRef.value?.clearValidate())
  }).catch(() => {}).finally(() => {
    isSubmit.value = false
  })
}

// 页面被 keep-alive 缓存，onMounted 只在首次进入执行会导致再次进入残留旧值，
// 改为监听路由进入本页时（含缓存激活）重新初始化
watch(() => route.fullPath, () => {
  if (route.name !== 'TenantServiceData') return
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
// 数量输入框左对齐（el-input-number 默认居中）
.quantity-input{
  :deep(.el-input__inner){
    text-align: left;
  }
}
.remake{
  padding-top: 10px;
  display: flex;
  align-items: center;
  .remake-btn{
    margin-right: 10px;
    display: block;
    height: 24px;
    padding: 0 10px;
    line-height: 24px;
    background: #ECF2FC;
    border-radius: 6px 6px 6px 6px;
    cursor: pointer;
    color: #4782DC;
    font-size: 12px;
  }
}

</style>
