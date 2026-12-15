<template>
  <div>
    <el-form
      ref="basicFormRef"
      :model="infoForm"
      :rules="infoFormRules"
      label-width="140px"
      class="gw-form C404041"
      label-suffix="："
    >
      <div class="head">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionMenu" @action-click="menuClick" />
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="租户编号" prop="tenant.tenantCode">
                <span class="detail_text">{{ infoForm.tenant.tenantCode }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户简称" prop="tenant.tenantName">
                <span class="detail_text">{{ infoForm.tenant.tenantName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户账号" :prop="!isFocus ? 'tenant.tenantAccount' : 'tenant.accountUppercase'">
                <span class="detail_text">{{ infoForm.tenant.tenantAccount }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户来源" prop="tenant.createSource">
                <span class="detail_text">{{ infoForm.createSourceName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="默认组织" prop="tenant.orgNameDefault">
                <span class="detail_text">{{ infoForm.tenant.orgNameDefault }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="超级管理员" prop="tenant.adminName">
                <span class="detail_text">{{ infoForm.tenant.adminName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="注册邮箱" prop="tenant.tenantMail">
                <span class="detail_text">{{ infoForm.tenant.tenantMail }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="联系电话" prop="tenant.phone">
                <span class="detail_text">{{ infoForm.tenant.phone }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="启用状态" prop="tenant.isEnabled">
                <span class="detail_text">{{ infoForm.tenant.isEnabled === 0 ? '启用' : '禁用' }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="售后工程师" prop="createSource">
                <!-- 缺少 -->
                <span class="detail_text">{{ }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建人">
                <span class="detail_text">{{ infoForm.tenant.createName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建时间">
                <span class="detail_text">{{ infoForm.tenant.createTime }}</span>
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <div class="basic-info" style="margin-top: 10px">
          <!--  产品信息 -->
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            产品信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="产品类型" prop="expansion.pvId">
                <span class="detail_text">{{ infoForm.pvName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="公司数量" prop="expansion.orgCount">
                <span class="detail_text">{{ infoForm.expansion.orgCount }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="用户数量" prop="expansion.userCount">
                <span class="detail_text">{{ infoForm.expansion.userCount }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="用户阈值" prop="expansion.userThresholds">
                <span class="detail_text">{{ infoForm.expansion.userThresholds }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="在线数量" prop="expansion.onlineNum">
                <span class="detail_text">{{ infoForm.expansion.onlineNum }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="部署方式" prop="expansion.deployType">
                <span class="detail_text">{{ infoForm.deployTypeName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="部署日期" prop="expansion.deployDate">
                <span class="detail_text">{{ infoForm.expansion.deployDate }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="公网IP" prop="expansion.publicNetworkIp">
                <span class="detail_text">{{ infoForm.expansion.publicNetworkIp }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="登录网址" prop="expansion.loginSite">
                <span class="detail_text">{{ infoForm.expansion.loginSite }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="ERP版本号" prop="expansion.softwareVersion">
                <span class="detail_text">{{ infoForm.expansion.softwareVersion }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="APP版本号" prop="expansion.appVersion">
                <span class="detail_text">{{ infoForm.expansion.appVersion }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="初始容量" prop="expansion.initialCapacityGb">
                <span class="detail_text">{{ infoForm.expansion.initialCapacityGb }}GB</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="系统总存储使用量" prop="expansion.usedCapacityMbStr">
                <span class="detail_text">{{ infoForm.expansion.usedCapacityMbStr }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="数据库存储使用量" prop="expansion.dbCapacityMbStr">
                <span class="detail_text">{{ infoForm.expansion.dbCapacityMbStr }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="文件存储使用量" prop="expansion.fileCapacityMbStr">
                <span class="detail_text">{{ infoForm.expansion.fileCapacityMbStr }}</span>
              </el-form-item>
            </el-col>
          </el-row>
        </div>
        <div class="basic-info" style="margin-top: 10px">
          <!--  服务信息 -->
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            服务信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="签约日期" prop="tenant.firstSignatureDate">
                <span class="detail_text">{{ infoForm.tenant.firstSignatureDate }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 单放大镜文本框 -->
              <el-form-item label="销售公司" prop="tenant.salesCompany">
                <span class="detail_text">{{ infoForm.tenant.salesCompanyName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="主体类型" prop="tenant.principalType">
                <span class="detail_text">{{ infoForm.principalTypeName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="合作状态" prop="tenant.coopStatus">
                <template
                  v-for="item in [
                    { name: '新签租户', value: 0 },
                    { name: '续签租户', value: 1 },
                    { name: '断约租户', value: 2 },
                    { name: '用户注册', value: 3 },
                  ]">
                  <span v-if="item.value === infoForm.tenant.coopStatus" class="detail_text">{{ item.name }}</span>
                </template>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 单放大镜文本框 -->
              <el-form-item label="服务单位" prop="tenant.serviceBureau">
                <span class="detail_text">{{ infoForm.serviceBureauName }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 三横放大镜文本框 -->
              <el-form-item label="售后专员" prop="tenantCode">
                <!-- 缺少 -->
                <span class="detail_text"></span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="移动电话" prop="tenantCode">
                <!-- 缺少 -->
                <span class="detail_text"></span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="付费方式" prop="expansion.payType">
                <!-- <span class="detail_text">{{ infoForm.payTypeName }}</span> -->
                <template v-for="item in payTypeList" :key="item.value">
                  <span v-if="item.value === infoForm.tenant.payType" class="detail_text">{{ item.name }}</span>
                </template>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="启用日期" prop="expansion.startTime">
                <span class="detail_text">{{ infoForm.expansion.startTime }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="终止日期" prop="expansion.expirationTime">
                <span class="detail_text">{{ infoForm.expansion.expirationTime }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 缺少 -->
              <el-form-item label="剩余天数" prop="expansion.remainingDay">
                <span class="detail_text">{{ infoForm.expansion.remainingDay }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="清库时间" prop="expansion.databaseClearingTime">
                <span class="detail_text">{{ infoForm.expansion.databaseClearingTime }}</span>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="营业执照" prop="tenant.businessLicense">
                <Image-Upload
                  v-if="businessLicenseFileList.length > 0"
                  v-model="businessLicenseFileList"
                  :disabled-upload="true"
                  :limit="1"
                  :is-show-tip="true">
                </Image-Upload>
                <DefaultGraph v-else style="width: 148px;height: 148px" />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="授权委托书" prop="tenant.powerOfAttorney">
                <Image-Upload
                  v-if="powerOfAttorneyFileList.length > 0"
                  v-model="powerOfAttorneyFileList"
                  :disabled-upload="true"
                  :limit="1"
                  :is-show-tip="true">
                </Image-Upload>
                <DefaultGraph v-else style="width: 148px;height: 148px" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="备注" prop="tenant.remarks">
            <span class="detail_text">{{ infoForm.tenant.remarks }}</span>
          </el-form-item>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup>
import { getVersionList } from '@/api/tenant/version'
import { validEmail, validURL } from '@/utils/validate'
import { useRoute, useRouter } from 'vue-router'
import {
  addTenant,
  updateTenant,
  enableOrDisableTenant,
  getTenantDetail,
  getTenantAccount
} from '@/api/tenant/tenant'
import { getMenuByVersionId } from '@/api/tenant/version'
import { useWindowSize } from '@vueuse/core'
import dayjs from 'dayjs'
import { deepClone } from '@/utils'
import { nextTick } from 'vue'
import ImageUpload from '@/components/ImageUpload'
import DefaultGraph from '@/components/DefaultGraph'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'

const handleFile = new FileHandle()
const handleFileBook = new FileHandle()
const route = useRoute()
const router = useRouter()

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const id = route.params && route.params.tenantId || '0'
const tenantId = ref(id)
const payTypeList = ref([ // 付费方式
  { name: 'SAAS包年服务', value: 0 },
  { name: '独立部署包年服务', value: 1 },
  { name: '独立部署赠送服务', value: 2 },
])
const handleEnable = () => {
  return id && id === '0'
}
const defaultRole = ref('超级管理员')
const basicForm = ref({
  isEnabled: 0,
  isPay: false,
})
const focusRef = ref()
const moduleList = ref([])
const pvList = ref([])
const isSubmit = ref(false)
const inittenantAccount = ref('') // 记录生成的租户账号
const basicFormRef = ref()
const data = reactive({
  infoForm: {
    // 租户基本信息
    tenant: {
      tenantId: null,
      tenantName: null, // 租户名称
      tenantCode: null, // 租户编码
      tenantMail: null, // 邮箱
      phone: null, // 电话
      createSource: null, // 来源
      remarks: null, // 备注
      isEnabled: 0, // 租户状态 0启用1停用
      createTime: null, // 创建时间
      tenantAccount: null, // 租户账号
      orgNameDefault: null, // 默认组织名称
      adminName: null, // 管理员名称
      firstSignatureDate: null, // 首签日期  首次合作签约的日期；或用户体验注册的日期
      salesCompany: null, // 销售公司
      principalType: null, // 主体类型 0公司直销、1渠道代理
      coopStatus: null, // 合作状态 是指租户的服务状态。包含“0新签租户、1续签租户、2断约租户、3用户注册”；下拉文本框，不可编辑；
      serviceBureau: null, // 服务单位
      payType: null, // 付费方式 0SASS包年服务，1独立部署包年服务，2独立部署赠送服务
      businessLicense: null, // 营业执照
      powerOfAttorney: null, // 授权委托书
    },
    // 租户配置信息
    expansion: {
      pvId: null, // 使用产品类型id 1SASS基础版、2SASS企业版、3SASS旗舰版、4独立部署基础版、5独立部署企业版、6独立部署旗舰版、7用户注册体验版
      isPay: false, // 是否付费 0:已付费，1：未付费
      payTime: null, // 付费时间
      startTime: null, // 开始时间
      expirationTime: null, // 过期时间
      orgCount: null, // 租户公司数量
      userCount: null, // 用户数量
      userThresholds: null, // 用户阀值
      onlineNum: null, // 在线数量
      deployType: null, // 部署方式 私有服务器部署、租赁服务器部署、SASS云部署
      deployDate: null, // 部署日期
      publicNetworkIp: null, // 公网ip
      loginSite: null, // 登陆网址
      softwareVersion: null, // 软件版本号
      payType: null, // 付费方式
      databaseClearingTime: null, // 清库时间
    },
    saleAfters: [
      {
        id: null,
        tenantId: null,
        salesUserId: '',
        salesType: 0,
        afterSalesSpecialistName: '',
        postSalesEngineerName: '',
      },
    ],
  },
})
const { infoForm } = toRefs(data)

const infoFormRules = {
  tenant: {
    tenantName: [{ required: true, trigger: 'blur', message: '请输入租户简称' }],
    tenantAccount: [{ required: true, trigger: 'blur', message: '请输入租户账号' }],
    accountUppercase: [{ required: true, trigger: 'blur', message: '请输入大写字母租户简称' }],
    createSource: [{ required: true, trigger: 'change', message: '请选择租户来源' }],
    orgNameDefault: [{ required: true, trigger: 'blur', message: '请输入默认组织' }],
    adminName: [{ required: true, trigger: 'blur', message: '请输入管理员名称' }],
    tenantMail: [{ required: true, message: '请输入注册邮箱', trigger: 'blur' },
      { type: 'email', message: '请输入正确的邮箱地址', trigger: ['blur', 'change'] }],
    phone: [{ required: true, message: '请输入联系电话', trigger: 'blur' },
      { required: true, trigger: ['blur', 'change'], validator: (rule, value, callback) => {
        const reg = /^[1][3-9]\d{9}$/
        if (value && !reg.test(value)) {
          callback(new Error('请输入正确的电话'))
        } else {
          callback()
        }
      } }],
    firstSignatureDate: [{ required: true, trigger: 'change', message: '请选择签约日期' }],
    // salesCompany: [{ required: true, trigger: "change", message: "请选择销售公司" }],
    principalType: [{ required: true, trigger: 'change', message: '请选择主体类型' }],
    coopStatus: [{ required: true, trigger: 'change', message: '请选择合作状态' }],
    // serviceBureau: [{ required: true, trigger: "blur", message: "请输入服务单位"}],
    businessLicense: [{ required: false, trigger: 'change', message: '请上传营业执照' }],
    powerOfAttorney: [{ required: false, trigger: 'change', message: '请上传授权委托书' }],
  },
  expansion: {
    pvId: [{ required: true, trigger: 'change', message: '请选择产品类型' }],
    orgCount: [{ required: true, trigger: 'change', message: '请选择公司数量' }],
    userCount: [{ required: true, trigger: 'blur', message: '请输入用户数量' },
      { required: true, trigger: ['blur', 'change'], validator: (rule, value, callback) => {
        if (value < 6) {
          callback(new Error('用户数量必须大于等于6'))
        } else {
          callback()
        }
      }
      }],
    // userThresholds: [{ required: true, trigger: "blur", message: "请输入用户阈值" },
    //   { required: true, trigger: ['blur', 'change'], validator: (rule, value, callback) => {
    //     if (value < 6) {
    //       callback(new Error('用户数量必须大于等于6'))
    //     } else {
    //       callback()
    //     }
    //   }
    // }],
    // onlineNum: [{ required: true, trigger: "blur", message: "请输入在线数量" }],
    deployType: [{ required: true, trigger: 'change', message: '请选择部署方式' }],
    deployDate: [{ required: true, trigger: 'change', message: '请选择部署日期' }],

    publicNetworkIp: [{ required: true, trigger: 'blur', message: '请输入公网IP' }],
    loginSite: [{ required: true, trigger: 'blur', message: '请输入登录网址' },
      { required: true, trigger: ['blur', 'change'], validator: (rule, value, callback) => {
        if (!validURL(value)) {
          callback(new Error('请输入正确的网址'))
        } else {
          callback()
        }
      } }
    ],
    payType: [{ required: true, trigger: 'change', message: '请选择付费方式' }],
    startTime: [{ required: true, trigger: 'change', message: '请选择启用日期' }],
    expirationTime: [{ required: true, trigger: 'change', message: '请选择终止日期' },
      { required: true, trigger: ['blur', 'change'], validator: (rule, value, callback) => {
        if (value <= infoForm.value.expansion.startTime) {
          callback(new Error('终止日期不能小于启用日期'))
        } else {
          callback()
        }
      } }
    ],
    databaseClearingTime: [{ required: true, trigger: 'change', message: '请选择清库时间' }],
  },
  adminPass: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        if (!value) {
          callback(new Error('请输入密码'))
        } else if (
          basicForm.value.passConfirm &&
          value !== basicForm.value.passConfirm
        ) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
    },
  ],
  passConfirm: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        if (!value) {
          callback(new Error('请输入密码确认'))
        } else if (
          basicForm.value.adminPass &&
          value !== basicForm.value.adminPass
        ) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
    },
  ],
}
const actionMenu = ref([
  {
    id: 1,
    name: '保存',
    disabled: true,
  },
  {
    id: 2,
    name: '修改',
    disabled: false,
  },
  // {
  //   id: 3,
  //   name: "操作",
  //   disabled: handleEnable(),
  //   children: [
  //     {
  //       id: 30,
  //       name: "启用",
  //       disabled: handleEnable(),
  //     },
  //     {
  //       id: 31,
  //       name: "禁用",
  //       disabled: handleEnable(),
  //     },
  //   ],
  // },
])
// 限制为今天之前的日期
function disabledDateFun(time) {
  return time.getTime() < Date.now() - 8.64e6
}
// 限制为今天之后的日期
function disabledDateFunAfter(time) {
  return time.getTime() < Date.now() - 8.64e7
}

function disabledDate(time) {
  return time.getTime() < Date.now() - 24 * 3600 * 1000
}
/**
 * 计算两个日期之间的天数
 *  date1  开始日期 yyyy-MM-dd
 *  date2  结束日期 yyyy-MM-dd
 *  如果日期相同 返回一天 开始日期大于结束日期，返回0
 */
function getDaysBetween(date1, date2) {
  var startDate = Date.parse(date1)
  var endDate = Date.parse(date2)
  if (startDate > endDate) {
    return 0
  }
  if (startDate == endDate) {
    return 1
  }
  var days = (endDate - startDate) / (1 * 24 * 60 * 60 * 1000)
  return days
}
// 剩余天数
watch(() => infoForm.value.expansion.expirationTime, (newVal) => {
  const dateData = compareDate(getNowTimeFull(), infoForm.value.expansion.startTime) ? getNowTimeFull() : infoForm.value.expansion.startTime
  if (newVal) {
    infoForm.value.expansion.remainingDay = getDaysBetween(dateData, newVal)
  } else {
    infoForm.value.expansion.remainingDay = null
  }
}, { deep: true })
onMounted(() => {
  getPvList()
  if (tenantId.value && tenantId.value !== '0') {
    getTenantInfo()
    actionMenu.value[0].disabled = true
    actionMenu.value[1].disabled = false
  }
})
// col自适应显示宽度
const getSpan = () => {
  return { xs: 24, sm: 12, lg: 8, xl: 6 }
}
// 操作按钮点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) {
    // 保存
    addUpdateTenant()
  } else if (id === 2) {
    // 修改
    proxy.$tab.closePage(route)
    router.replace({ name: 'TenantData', params: { tenantId: tenantId.value }})
  } else if (id === 30) {
    // 启用
    enableOrDisable(0)
  } else if (id === 31) {
    // 禁用
    enableOrDisable(1)
  }
}
// 获取当前时间
const getNowTimeFull = () => {
  const myDate = new Date()
  const year = myDate.getFullYear() // 获取当前年
  const mon = myDate.getMonth() + 1 < 10 ? '0' + (myDate.getMonth() + 1) : myDate.getMonth() + 1 // 获取当前月
  const date = myDate.getDate() < 10 ? '0' + myDate.getDate() : myDate.getDate() // 获取当前日
  // let hour = myDate.getHours()<10?"0"+myDate.getHours():myDate.getHours();//获取当前时
  // let minute = myDate.getMinutes()<10?"0"+myDate.getMinutes():myDate.getMinutes();//获取当前分
  return year + '-' + mon + '-' + date
}
// 比较两个时间大小
const compareDate = (currentDate, date2) => {
  var oDate1 = new Date(currentDate)
  var oDate2 = new Date(date2)
  if (oDate1.getTime() > oDate2.getTime()) {
    return true // 第一个大
  } else {
    return false // 第二个大
  }
}
// 新增/修改租户
const addUpdateTenant = () => {
  basicFormRef.value.validate((valid) => {
    if (valid) {
      const params = deepClone(infoForm.value)
      delete params.tenant.accountUppercase
      delete params.expansion.remainingDay
      params.saleAfters = []
      if (isSubmit.value) return
      isSubmit.value = true
      if (tenantId.value && tenantId.value !== '0') {
        updateTenant(tenantId.value, params).then(() => {
          isSubmit.value = false
          proxy.$modal.msgSuccess('修改成功')
          proxy.$tab.closeCurrentPage(route)
        }).catch(() => {
          isSubmit.value = false
        })
      } else {
        delete params.tenant.tenantId
        addTenant(params).then(() => {
          isSubmit.value = false
          proxy.$modal.msgSuccess('保存成功')
          proxy.$tab.closeCurrentPage(route)
        }).catch(() => {
          isSubmit.value = false
        })
      }
    }
  })
}
const enableOrDisable = (status) => {
  if (!tenantId.value || tenantId.value === '0') {
    return
  }
  const d = {
    idList: [tenantId.value],
    status,
  }
  enableOrDisableTenant(d).then(() => {
    const text = status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(`${text}成功!`)
    if (tenantId.value && tenantId.value !== '0') {
      getTenantInfo()
    }
  })
}

// 查询全部产品类型
const getPvList = () => {
  const p = {
    pageNum: 1,
    pageSize: 1000,
  }
  getVersionList(p).then((res) => {
    if (res.code === 200) {
      res.data.forEach(item => {
        item.pvId = parseFloat(item.pvId)
      })
      pvList.value = res.data
      console.log(pvList.value, 123)
    }
  }).catch(() => {})
}

// 查询租户详情
const businessLicenseFileList = ref([])
const powerOfAttorneyFileList = ref([])
const getTenantInfo = () => {
  getTenantDetail(tenantId.value).then((res) => {
    const data = res.data
    infoForm.value = data
    infoForm.value.expansion.initialCapacityGb = infoForm.value.expansion.initialCapacityGb.toFixed(2) || ''
    data.tenant.businessLicense = data.tenant.businessLicense === 'null' ? '' : data.tenant.businessLicense
    data.tenant.powerOfAttorney = data.tenant.powerOfAttorney === 'null' ? '' : data.tenant.powerOfAttorney
    infoForm.value.expansion.pvId = parseFloat(data.expansion.pvId)
    infoForm.value.tenant.businessLicenseFile = data.tenant.businessLicense
    infoForm.value.tenant.powerOfAttorneyFile = data.tenant.powerOfAttorney
    const list = data.files || []
    businessLicenseFileList.value = handleFile.setFileData(list, fileObjTypeEnum.TENANT_BUSINESS_LICENSE.value)
    powerOfAttorneyFileList.value = handleFileBook.setFileData(list, fileObjTypeEnum.TENANT_POWER_OFATTORNEY.value)
  })
}

// 失去焦点
const onBlurTenantAccount = ($event) => {
  isFocus.value = false
  let text = ''
  infoForm.value.tenant.accountUppercase = $event.target.value
  // console.log($event.target.value, 156)
  if (!$event.target.value) {
    focusNum.value = 0
  } else {
    const str = inittenantAccount.value.split('-')
    text = `${str[0]}-${$event.target.value.toLocaleUpperCase()}-${str[2]}`
    inittenantAccount.value = text
    infoForm.value.tenant.tenantAccount = text
  }
}
// 获得焦点
const isFocus = ref(false)
const focusNum = ref(0)
const onFocusTenantAccount = (val) => {
  isFocus.value = true
  const str = inittenantAccount.value.split('-')
  infoForm.value.tenant.accountUppercase = str[1]
  nextTick(() => {
    focusRef.value.focus()
  })
}
const tenantNameCopy = ref('') // 记录上一次输入的值是否有变化
// 获取租户简称首字母大写
const getUpperCase = (val) => {
  if (!val || tenantNameCopy.value === val) return
  getTenantAccount({ tenantName: val }).then(res => {
    tenantNameCopy.value = val
    inittenantAccount.value = res.data
    infoForm.value.tenant.tenantAccount = res.data
  }).catch(() => {})
}
watch(() => infoForm.value.tenant.tenantName, (newVal) => {
  if (!newVal) {
    infoForm.value.tenant.tenantAccount = ''
    infoForm.value.tenant.accountUppercase = ''
  }
})
// 产品类型改变
const pvChange = (pvId) => {
  const p = {
    pvId,
  }
  getMenuByVersionId(p).then((res) => {
    const data = res.data
    const array = []
    data.forEach((item) => {
      const i = {
        menuId: item.menuId,
        menuName: item.menuName,
        enableDate: dayjs().format('YYYY-MM-DD'),
        isEnabled: 0,
      }
      array.push(i)
    })
    moduleList.value = array
  })
}

// 是否付费选择
const isPayChange = (val) => {
  if (!val) {
    basicForm.value.payTime = ''
  }
}

// 模块清单启用/禁用
const enableModuleClick = (item) => {
  item.isEnabled = item.isEnabled === 0 ? 1 : 0
  item.enableDate = item.isEnabled === 0 ? dayjs().format('YYYY-MM-DD') : ''
}
</script>
<style lang="scss" scoped></style>
