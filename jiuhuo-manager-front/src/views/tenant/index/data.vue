<template>
  <div>
    <el-form
      ref="basicFormRef"
      v-loading="isSubmit"
      :model="infoForm"
      :rules="infoFormRules"
      label-width="140px"
      class="gw-form C404041"
      label-suffix="："
    >
      <!-- 操作按钮 -->
      <ActionMenu class="action_menu_sticky" :data="actionMenu" @action-click="menuClick" />
      <div>
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col v-bind="getSpan()">
              <el-form-item label="租户编号" prop="tenant.tenantCode">
                <el-input
                  v-model.trim="infoForm.tenant.tenantCode"
                  disabled
                  placeholder="保存时自动生成"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户简称" prop="tenant.tenantName">
                <el-input
                  v-model.trim="infoForm.tenant.tenantName"
                  :disabled="tenantId > 0 ? true : false"
                  maxlength="25"
                  @blur="
                    infoForm.tenant.tenantName = $event.target.value;
                    getUpperCase(infoForm.tenant.tenantName);
                  "
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item
                label="租户账号"
                :prop="
                  !isFocus ? 'tenant.tenantAccount' : 'tenant.accountUppercase'
                "
              >
                <template v-if="!isFocus">
                  <el-input
                    v-model.trim="infoForm.tenant.tenantAccount"
                    :disabled="
                      tenantId > 0
                        ? true
                        : !infoForm.tenant.tenantName
                          ? true
                          : false
                    "
                    maxlength="25"
                    onkeyup="value=value.replace(/[^a-zA-Z]/g,'')"
                    @focus="onFocusTenantAccount"
                  ></el-input>
                </template>
                <template v-else>
                  <el-input
                    ref="focusRef"
                    v-model.trim="infoForm.tenant.accountUppercase"
                    maxlength="25"
                    onkeyup="value=value.replace(/[^a-zA-Z]/g,'')"
                    @blur="onBlurTenantAccount"
                  ></el-input>
                </template>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="租户来源" prop="tenant.createSource" :class=" tenantId > 0 ? 'gw-select-set-icon' : ''">
                <el-select
                  v-model="infoForm.tenant.createSource"
                  :disabled="tenantId > 0 ? true : false"
                  placeholder="请选择"
                >
                  <el-option
                    v-for="item in createSourceList"
                    :key="item.value"
                    :label="item.name"
                    :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="默认组织" prop="tenant.orgNameDefault">
                <el-input
                  v-model.trim="infoForm.tenant.orgNameDefault"
                  :disabled="tenantId > 0 ? true : false"
                  maxlength="25"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="超级管理员" prop="tenant.adminName">
                <el-input
                  v-model.trim="infoForm.tenant.adminName"
                  maxlength="25"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="注册邮箱" prop="tenant.tenantMail">
                <el-input
                  v-model.trim="infoForm.tenant.tenantMail"
                  maxlength="50"
                  oninput="value=value.replace(/[\u4e00-\u9fa5]/g,'')"
                  @blur="infoForm.tenant.tenantMail = $event.target.value"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="联系电话" prop="tenant.phone">
                <el-input
                  v-model.trim="infoForm.tenant.phone"
                  onkeyup="value=value.replace(/[^0-9]/g,'')"
                  maxlength="11"
                  @blur="infoForm.tenant.phone = $event.target.value"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="启用状态" prop="tenant.isEnabled">
                <el-radio-group v-model="infoForm.tenant.isEnabled">
                  <el-radio :label="0">启用</el-radio>
                  <el-radio :label="1">禁用</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="售后工程师" prop="">
                <!-- 三横放大镜  缺少数据-->
                <el-select
                  v-model="aa"
                  placeholder="请选择"
                  disabled
                  @change="pvChange"
                >
                  <el-option
                    v-for="item in pvList"
                    :key="item.pvId"
                    :label="item.pvName"
                    :value="item.pvId"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建人">
                <el-input
                  v-model.trim="infoForm.tenant.createName"
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="创建时间">
                <el-input
                  v-model.trim="infoForm.tenant.createTime"
                  disabled
                ></el-input>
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
                <el-select
                  v-model="infoForm.expansion.pvId"
                  placeholder="请选择"
                  @change="onPvChange"
                >
                  <el-option
                    v-for="item in pvList"
                    :key="item.pvId"
                    :label="item.pvName"
                    :value="item.pvId"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="公司数量" prop="expansion.orgCount">
                <el-select
                  v-model="infoForm.expansion.orgCount"
                  placeholder="请选择"
                >
                  <el-option
                    v-for="item in 10"
                    :key="item"
                    :label="item"
                    :value="item"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="用户数量" prop="expansion.userCount">
                <el-input
                  v-model.trim="infoForm.expansion.userCount"
                  placeholder="请输入"
                  oninput="value=value.replace(/^0|[^0-9]/g,'')"
                  maxlength="3"
                  @blur="infoForm.expansion.userCount = $event.target.value"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="用户阈值" prop="expansion.userThresholds">
                <el-input
                  v-model.trim="infoForm.expansion.userThresholds"
                  disabled
                  placeholder=""
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="在线数量" prop="expansion.onlineNum">
                <el-input
                  v-model.trim="infoForm.expansion.onlineNum"
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="部署方式" prop="expansion.deployType">
                <el-select
                  v-model="infoForm.expansion.deployType"
                  placeholder="请选择"
                  :disabled="pvIds.includes(infoForm.expansion.pvId) ? true : false"
                  @change="deployTypeChange"
                >
                  <el-option
                    v-for="item in deployTypeList"
                    :key="item.value"
                    :label="item.name"
                    :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="部署日期" prop="expansion.deployDate">
                <el-date-picker
                  v-model="infoForm.expansion.deployDate"
                  type="date"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  :disabled-date="disabledDateFunAfter"
                >
                </el-date-picker>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="公网IP" prop="expansion.publicNetworkIp">
                <el-input
                  v-model.trim="infoForm.expansion.publicNetworkIp"
                  placeholder="请选择"
                  maxlength="25"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="登录网址" prop="expansion.loginSite">
                <el-input
                  v-model.trim="infoForm.expansion.loginSite"
                  placeholder="示例：crm.ideerso.com"
                  maxlength="50"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="ERP版本号" prop="expansion.softwareVersion">
                <el-input
                  v-if="infoForm.expansion.deployType === 2 || infoForm.expansion.deployType === ''"
                  v-model.trim="infoForm.expansion.softwareVersion"
                  disabled
                  placeholder=""
                ></el-input>
                <el-select
                  v-else
                  v-model="infoForm.expansion.softwareVersion"
                  placeholder="请选择版本号"
                  @change="versionChange"
                >
                  <el-option
                    v-for="item in softwareVersionList"
                    :key="item.id"
                    :label="item.erpVersion"
                    :value="item.erpVersion"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="APP版本号" prop="expansion.appVersion">
                <el-input
                  v-model.trim="infoForm.expansion.appVersion"
                  placeholder=""
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="初始容量" prop="expansion.initialCapacityGb">
                <CustomInput v-model.trim="infoForm.expansion.initialCapacityGb" append type="decimal-number" placeholder="请输入" @blur="initCapacityBlur">
                  <template #append>GB</template>
                </CustomInput>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="系统总存储使用量" prop="expansion.usedCapacityMbStr">
                <el-input
                  v-model.trim="infoForm.expansion.usedCapacityMbStr"
                  placeholder=""
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="数据库存储使用量" prop="expansion.dbCapacityMbStr">
                <el-input
                  v-model.trim="infoForm.expansion.dbCapacityMbStr"
                  placeholder=""
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="文件存储使用量" prop="expansion.fileCapacityMbStr">
                <el-input
                  v-model.trim="infoForm.expansion.fileCapacityMbStr"
                  placeholder=""
                  disabled
                ></el-input>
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
                <el-date-picker
                  v-model="infoForm.tenant.firstSignatureDate"
                  :disabled="tenantId > 0 ? true : false"
                  type="date"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                >
                </el-date-picker>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 单放大镜文本框 -->
              <el-form-item label="销售公司" prop="tenant.salesCompany">
                <el-input
                  v-model.trim="infoForm.tenant.salesCompany"
                  placeholder=""
                  disabled
                ></el-input>
                <!-- :disabled="tenantId > 0 ? true : false" -->
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="主体类型" prop="tenant.principalType" :class=" tenantId > 0 ? 'gw-select-set-icon' : ''">
                <el-select
                  v-model="infoForm.tenant.principalType"
                  :disabled="tenantId > 0 ? true : false"
                  placeholder="请选择"
                >
                  <el-option
                    v-for="item in principalTypeList"
                    :key="item.value"
                    :label="item.name"
                    :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="合作状态" prop="tenant.coopStatus" :class=" tenantId > 0 ? 'gw-select-set-icon' : ''">
                <el-select
                  v-model="infoForm.tenant.coopStatus"
                  :disabled="tenantId > 0 ? true : false"
                  placeholder="请选择"
                >
                  <el-option
                    v-for="item in coopStatusList"
                    :key="item.value"
                    :label="item.name"
                    :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 单放大镜文本框 -->
              <el-form-item label="服务单位" prop="tenant.serviceBureau">
                <el-input
                  v-model.trim="infoForm.tenant.serviceBureau"
                  placeholder=""
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 三横放大镜文本框 -->
              <el-form-item label="售后专员" prop="aa">
                <el-input
                  v-model.trim="aa"
                  placeholder=""
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="移动电话" prop="tenantCode">
                <!-- 缺少 -->
                <el-input
                  v-model.trim="basicForm.tenantCode"
                  disabled
                  placeholder="请输入"
                  onkeyup="value=value.replace(/[^0-9]/g,'')"
                  maxlength="11"
                  @blur="basicForm.tenantCode = $event.target.value"
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="付费方式" prop="tenant.payType">
                <el-select
                  v-model="infoForm.tenant.payType"
                  placeholder="请选择"
                  :disabled="pvIds.includes(infoForm.expansion.pvId) ? true : false"
                >
                  <el-option
                    v-for="item in payTypeList"
                    :key="item.value"
                    :label="item.name"
                    :value="item.value"
                  >
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="启用日期" prop="expansion.startTime">
                <el-date-picker
                  v-model="infoForm.expansion.startTime"
                  :disabled="tenantId > 0 ? true : false"
                  type="date"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                >
                </el-date-picker>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="终止日期" prop="expansion.expirationTime">
                <el-date-picker
                  v-model="infoForm.expansion.expirationTime"
                  :disabled="!infoForm.expansion.startTime"
                  type="date"
                  format="YYYY-MM-DD"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  @change="expireDateChange"
                >
                </el-date-picker>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <!-- 缺少 -->
              <el-form-item label="剩余天数" prop="expansion.remainingDay">
                <el-input
                  v-model.trim="infoForm.expansion.remainingDay"
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item
                label="清库时间"
                prop="expansion.databaseClearingTime"
              >
                <el-date-picker
                  v-model="infoForm.expansion.databaseClearingTime"
                  type="datetime"
                  format="YYYY-MM-DD HH:mm:ss"
                  value-format="YYYY-MM-DD HH:mm:ss"
                  placeholder="选择日期"
                  :disabled-date="disabledDateFunAfter"
                />
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="营业执照" prop="tenant.businessLicenseFile">
                <!-- <template #label>
                  <span style="color: #f56c6c;margin-right: 4px;">*</span>营业执照
                </template> -->
                <Image-Upload
                  v-model="businessLicenseFileList"
                  :limit="1"
                  :is-show-tip="true"
                  :data="{
                    'objType': fileObjTypeEnum.TENANT_BUSINESS_LICENSE.value,
                    'isRelated': true,
                    tenantId,
                  }"
                  @set-file-id="setFileId"
                  @get-del-filed-id="getDelFiledId">
                </Image-Upload>
                <!-- <div v-if="businessLicenseFileError" class="el-form-item__error" style=" top: 100%;position: absolute;left: 10px">{{ businessLicenseFileError }}</div> -->
              </el-form-item>
            </el-col>
            <el-col v-bind="getSpan()">
              <el-form-item label="授权委托书" prop="tenant.powerOfAttorneyFile">
                <!-- <template #label>
                  <span style="color: #f56c6c;margin-right: 4px;">*</span>授权委托书
                </template> -->
                <Image-Upload
                  v-model="powerOfAttorneyFileList"
                  :limit="1"
                  :is-show-tip="true"
                  :data="{
                    'objType': fileObjTypeEnum.TENANT_POWER_OFATTORNEY.value,
                    'isRelated': true,
                    tenantId,
                  }"
                  @set-file-id="setBookFileId"
                  @get-del-filed-id="getDelBookFiledId">
                </Image-Upload>
                <!-- <div v-if="powerOfAttorneyFileError" class="el-form-item__error" style=" top: 100%;position: absolute;left: 10px">{{ powerOfAttorneyFileError }}</div> -->
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="备注" prop="tenant.remarks">
            <el-input v-model.trim="infoForm.tenant.remarks" type="textarea" maxlength="100" resize="none" show-word-limit></el-input>
          </el-form-item>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup name="TenantData">
import { getVersionList } from '@/api/tenant/version'
import { getVersionNumberListApi } from '@/api/tenant/versionNumberManage'
import { validURL } from '@/utils/validate'
import { getCreateUserAndTime } from '@/utils/util.js'
import { useRoute } from 'vue-router'
import {
  addTenant,
  updateTenant,
  enableOrDisableTenant,
  getTenantDetail,
  getTenantAccount,
} from '@/api/tenant/tenant'
import { getMenuByVersionId } from '@/api/tenant/version'
import dayjs from 'dayjs'
import { deepClone } from '@/utils'
import ImageUpload from '@/components/ImageUpload'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import CustomInput from '@/components/CustomInput'

const handleFile = new FileHandle()
const handleFileBook = new FileHandle()
const route = useRoute()
const { proxy } = getCurrentInstance()
const id = (route.params && route.params.tenantId) || '0'
const tenantId = ref(id)
const aa = ref('')
const powerOfAttorneyFileError = ref('')
const businessLicenseFileError = ref('')
const handleEnable = () => {
  return id && id === '0'
}
const basicForm = ref({
  isEnabled: 0,
  isPay: false,
})
const createSourceList = ref([ // 租户来源
  { name: '用户注册', value: 0 },
  { name: '直销销售', value: 1 },
  { name: '渠道代理', value: 2 },
])
const principalTypeList = ref([ // 主体类型
  { name: '公司直销', value: 0 },
  { name: '渠道代理', value: 1 },
])
const coopStatusList = ref([ // 合作状态
  { name: '新签租户', value: 0 },
  { name: '续签租户', value: 1 },
  { name: '断约租户', value: 2 },
  { name: '用户注册', value: 3 },
])
const payTypeList = ref([ // 付费方式
  // { name: 'SAAS包年服务', value: 0 },
  // { name: '独立部署包年服务', value: 1 },
  // { name: '独立部署赠送服务', value: 2 },
])
const payTypeList1 = ref([ // 付费方式
  { name: 'SAAS包年服务', value: 0 },
])
const payTypeList2 = ref([ // 付费方式
  { name: '独立部署包年服务', value: 1 },
  { name: '独立部署赠送服务', value: 2 },
])
const deployTypeList = ref([ // 部署方式
  // { name: '私有服务器部署', value: 0 },
  // { name: '租赁服务器部署', value: 1 },
  // { name: 'SAAS云部署', value: 2 },
])
const deployTypeList1 = ref([ // 部署方式
  { name: 'SAAS云部署', value: 2 },
])
const deployTypeList2 = ref([ // 部署方式
  { name: '私有服务器部署', value: 0 },
  { name: '租赁服务器部署', value: 1 },
])
const softwareVersionList = ref([])
const focusRef = ref()
const moduleList = ref([])
const pvList = ref([])
const isSubmit = ref(false)
const inittenantAccount = ref('') // 记录生成的租户账号
const basicFormRef = ref()
const pvIds = ref([1, 8, 2, 3, 6]) // SAASXXX版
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
      remarks: '', // 备注
      isEnabled: 0, // 租户状态 0启用1停用
      createTime: getCreateUserAndTime().createTime, // 创建时间
      createName: getCreateUserAndTime().createName, // 创建时间
      tenantAccount: null, // 租户账号
      orgNameDefault: null, // 默认组织名称
      adminName: null, // 管理员名称
      firstSignatureDate: getCreateUserAndTime().createTime, // 首签日期  首次合作签约的日期；或用户体验注册的日期
      salesCompany: 1, // 销售公司
      principalType: null, // 主体类型 0公司直销、1渠道代理
      coopStatus: null, // 合作状态 是指租户的服务状态。包含“0新签租户、1续签租户、2断约租户、3用户注册”；下拉文本框，不可编辑；
      serviceBureau: 1, // 服务单位
      payType: null, // 付费方式 0SASS包年服务，1独立部署包年服务，2独立部署赠送服务
      businessLicenseFile: null, // 营业执照
      powerOfAttorneyFile: null, // 授权委托书
    },
    // 租户配置信息
    expansion: {
      pvId: null, // 使用产品类型id 1SASS基础版、2SASS企业版、3SASS旗舰版、4独立部署基础版、5独立部署企业版、6独立部署旗舰版、7用户注册体验版
      isPay: false, // 是否付费 0:已付费，1：未付费
      payTime: '', // 付费时间
      startTime: getCreateUserAndTime().createTime, // 开始时间
      expirationTime: dayjs().add(1, 'year').format('YYYY-MM-DD'), // 过期时间
      orgCount: 1, // 租户公司数量
      userCount: 6, // 用户数量
      userThresholds: '', // 用户阀值
      // onlineNum: null, // 在线数量
      deployType: '', // 部署方式 私有服务器部署、租赁服务器部署、SASS云部署
      deployDate: getCreateUserAndTime().createTime, // 部署日期
      publicNetworkIp: '', // 公网ip
      loginSite: '', // 登陆网址
      softwareVersion: '', // 软件版本号
      // payType: null, // 付费方式
      databaseClearingTime: dayjs().add(1, 'year').add(6, 'month').startOf('day').format('YYYY-MM-DD HH:mm:ss'), // 清库时间
      initialCapacityGb: '500.00',
      usedCapacityMb: '',
      dbCapacityMb: '',
      fileCapacityMb: '',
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
    tenantName: [
      { required: true, trigger: 'blur', message: '请输入租户简称' },
    ],
    tenantAccount: [
      { required: true, trigger: 'blur', message: '请输入租户账号' },
    ],
    accountUppercase: [
      { required: true, trigger: 'blur', message: '请输入大写字母租户简称' },
    ],
    createSource: [
      { required: true, trigger: 'change', message: '请选择租户来源' },
    ],
    orgNameDefault: [
      { required: true, trigger: ['change', 'blur'], message: '请输入默认组织' },
    ],
    adminName: [
      { required: true, trigger: 'blur', message: '请输入管理员名称' },
    ],
    tenantMail: [
      { required: true, message: '请输入注册邮箱', trigger: 'blur' },
      {
        type: 'email',
        message: '请输入正确的邮箱地址',
        trigger: ['blur', 'change'],
      },
    ],
    phone: [
      { required: true, message: '请输入联系电话', trigger: 'blur' },
      {
        required: true,
        trigger: ['blur', 'change'],
        validator: (rule, value, callback) => {
          const reg = /^[1][3-9]\d{9}$/
          if (value && !reg.test(value)) {
            callback(new Error('请输入正确的电话'))
          } else {
            callback()
          }
        },
      },
    ],
    firstSignatureDate: [
      { required: true, trigger: 'change', message: '请选择签约日期' },
    ],
    // salesCompany: [{ required:'true, 'rigger: "ch'nge", message: "请选择销售公司" }],
    principalType: [
      { required: true, trigger: 'change', message: '请选择主体类型' },
    ],
    coopStatus: [
      { required: true, trigger: 'change', message: '请选择合作状态' },
    ],
    // serviceBureau: [{ required: true, trigger: "blur", message: "请输入服务单位"}],
    // businessLicenseFile: [
    //   // { required: true, trigger: "change", message: "请上传营业执照" },
    //   {required: true,
    //     trigger: "change",
    //     validator: (rule, value, callback) => {
    //       console.log(value, 4889999)
    //       const reg = /^[1][3-9]\d{9}$/;
    //       if (value && !reg.test(value)) {
    //         callback(new Error("请输入正确的电话"));
    //       } else {
    //         callback();
    //       }
    //     },
    //   }
    // ],
    // powerOfAttorneyFile: [
    //   { required: true, trigger: ["blur", "change"], message: "请上传授权委托书" },
    // ],
    payType: [{ required: true, trigger: 'change', message: '请选择付费方式' }],
  },
  expansion: {
    pvId: [{ required: true, trigger: 'change', message: '请选择产品类型' }],
    orgCount: [
      { required: true, trigger: 'change', message: '请选择公司数量' },
    ],
    userCount: [
      { required: true, trigger: 'blur', message: '请输入用户数量' },
      // {
      //   required: true,
      //   trigger: ['blur', 'change'],
      //   validator: (rule, value, callback) => {
      //     if (value < 6) {
      //       callback(new Error('用户数量必须大于等于6'))
      //     } else {
      //       callback()
      //     }
      //   },
      // },
    ],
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
    deployType: [
      { required: true, trigger: 'change', message: '请选择部署方式' },
    ],
    deployDate: [
      { required: true, trigger: 'change', message: '请选择部署日期' },
    ],

    publicNetworkIp: [
      { required: true, trigger: 'blur', message: '请输入公网IP' },
      {
        required: true,
        trigger: ['blur', 'change'],
        validator: (rule, value, callback) => {
          const reg = /^(\d+)\.(\d+)\.(\d+)\.(\d+)$/
          if (!reg.test(value)) {
            callback(new Error('格式错误'))
          } else {
            callback()
          }
        },
      },
    ],
    loginSite: [
      { required: true, trigger: 'blur', message: '请输入登录网址' },
      {
        required: true,
        trigger: ['blur', 'change'],
        validator: (rule, value, callback) => {
          if (!validURL(value)) {
            callback(new Error('请输入正确的网址'))
          } else {
            callback()
          }
        },
      },
    ],
    startTime: [
      { required: true, trigger: 'change', message: '请选择启用日期' },
    ],
    expirationTime: [
      { required: true, trigger: 'change', message: '请选择终止日期' },
      {
        required: true,
        trigger: ['blur', 'change'],
        validator: (rule, value, callback) => {
          if (value <= infoForm.value.expansion.startTime) {
            callback(new Error('终止日期不能小于启用日期'))
          } else {
            callback()
          }
        },
      },
    ],
    databaseClearingTime: [
      { required: true, trigger: 'change', message: '请选择清库时间' },
    ],
    initialCapacityGb: [{ required: true, trigger: 'blur', message: '请输入初始容量' },]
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
    disabled: !handleEnable(),
  },
  {
    id: 2,
    name: '修改',
    disabled: handleEnable(),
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
// function disabledDateFun(time) {
//   return time.getTime() < Date.now() - 8.64e6
// }
// 限制为今天之后的日期
function disabledDateFunAfter(time) {
  return time.getTime() < Date.now() - 8.64e7
}

// function disabledDate(time) {
//   return time.getTime() < Date.now() - 24 * 3600 * 1000
// }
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
  if (startDate === endDate) {
    return 1
  }
  var days = (endDate - startDate) / (1 * 24 * 60 * 60 * 1000)
  return days
}
// 用户阈值 = 公司数量 * 用户数量
watch(
  [() => infoForm.value.expansion.orgCount, () => infoForm.value.expansion.userCount],
  ([orgCount, userCount]) => {
    const org = parseFloat(orgCount)
    const user = parseFloat(userCount)
    if (org && user) {
      infoForm.value.expansion.userThresholds = org * user
    } else {
      infoForm.value.expansion.userThresholds = null
    }
  },
  { immediate: true }
)
// 剩余天数
watch(
  () => infoForm.value.expansion.expirationTime,
  (newVal) => {
    if (newVal && infoForm.value.expansion.startTime) {
      const dateData = compareDate(
        getNowTimeFull(),
        infoForm.value.expansion.startTime
      )
        ? getNowTimeFull()
        : infoForm.value.expansion.startTime
      if (newVal) {
        infoForm.value.expansion.remainingDay = getDaysBetween(dateData, newVal)
      } else {
        infoForm.value.expansion.remainingDay = null
      }
    }
  },
  { deep: true, immediate: true }
)
onMounted(() => {
  getPvList()
  getVersionNumberList()
  if (tenantId.value && tenantId.value !== '0') {
    getTenantInfo()
    actionMenu.value[0].disabled = false
    actionMenu.value[1].disabled = true
  }
})

const getVersionNumberList = () => {
  getVersionNumberListApi({}).then(res => {
    softwareVersionList.value = res.data
  })
}
// col自适应显示宽度
const getSpan = () => {
  return { xs: 24, sm: 12, lg: 8, xl: 6 }
}
const versionChange = (e) => {
  const list = softwareVersionList.value.filter(item => item.erpVersion === e)
  if (list.length > 0) {
    infoForm.value.expansion.appVersion = list[0].appVersion
  } else {
    infoForm.value.expansion.appVersion = ''
  }
}

// 操作按钮点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) {
    // 保存
    addUpdateTenant()
  } else if (id === 2) {
    // 修改
    addUpdateTenant()
  } else if (id === 30) {
    // 启用
    enableOrDisable(0)
  } else if (id === 31) {
    // 禁用
    enableOrDisable(1)
  }
}
// 获取当前时间
function getNowTimeFull() {
  const myDate = new Date()
  const year = myDate.getFullYear() // 获取当前年
  const mon =
    myDate.getMonth() + 1 < 10
      ? '0' + (myDate.getMonth() + 1)
      : myDate.getMonth() + 1 // 获取当前月
  const date = myDate.getDate() < 10 ? '0' + myDate.getDate() : myDate.getDate() // 获取当前日
  // let hour = myDate.getHours()<10?"0"+myDate.getHours():myDate.getHours();//获取当前时
  // let minute = myDate.getMinutes()<10?"0"+myDate.getMinutes():myDate.getMinutes();//获取当前分
  return year + '-' + mon + '-' + date
}
// 比较两个时间大小
function compareDate(currentDate, date2) {
  var oDate1 = new Date(currentDate)
  var oDate2 = new Date(date2)
  if (oDate1.getTime() > oDate2.getTime()) {
    return true // 第一个大
  } else {
    return false // 第二个大
  }
}
// 产品类型改变
function onPvChange(val) {
  if (pvIds.value.includes(val)) {
    deployTypeList.value = deployTypeList1.value
    payTypeList.value = payTypeList1.value
    infoForm.value.expansion.deployType = 2
    infoForm.value.tenant.payType = 0
    infoForm.value.expansion.publicNetworkIp = '116.62.65.27'
    infoForm.value.expansion.loginSite = 'https://erp.jiufire.com'
  } else {
    deployTypeList.value = deployTypeList2.value
    payTypeList.value = payTypeList2.value
    infoForm.value.expansion.deployType = 0
    infoForm.value.tenant.payType = ''
    infoForm.value.expansion.publicNetworkIp = ''
    infoForm.value.expansion.loginSite = ''
  }
  deployTypeChange()
}
// 重构数据
function setReconsitutionData(dataArr, ids, idName = 'id', labelName = 'label') {
  let arr = []
  const data = []
  if (ids instanceof Array) {
    arr = ids
  } else {
    arr.push(ids)
  }
  dataArr.forEach((item) => {
    if (arr.includes(item[idName])) {
      data.push(item[labelName])
    }
  })
  return data.join(',')
}
// 获取删除的id
function getDelFiledId(id, file) {
  handleFile.delFile([file])
  businessLicenseFileError.value = '请上传营业执照'
  businessLicenseFileList.value = []
}
// 获取新增的id
function setFileId(id, path, file) {
  handleFile.setAddFile([file])
  businessLicenseFileError.value = ''
  businessLicenseFileList.value = [file]
}
// 获取删除的id
function getDelBookFiledId(id, file) {
  handleFileBook.delFile([file])
  powerOfAttorneyFileError.value = '请上传授权委托书'
  powerOfAttorneyFileList.value = []
}
// 获取新增的id
function setBookFileId(id, path, file) {
  handleFileBook.setAddFile([file])
  powerOfAttorneyFileError.value = ''
  powerOfAttorneyFileList.value = [file]
}
// 设置修改时参数
const setParams = () => {
  const obj = {
    tenantId: tenantId.value,
    tenantName: infoForm.value.tenant.tenantName,
    tenantCode: infoForm.value.tenant.tenantCode,
    tenantMail: infoForm.value.tenant.tenantMail,
    phone: infoForm.value.tenant.phone,
    createSourceName: setReconsitutionData(createSourceList.value, infoForm.value.tenant.createSource, 'value', 'name'),
    isEnabledName: infoForm.value.tenant.isEnabled === 0 ? '启用' : '禁用',
    tenantAccount: infoForm.value.tenant.tenantAccount,
    orgNameDefault: infoForm.value.tenant.orgNameDefault,
    adminName: infoForm.value.tenant.adminName,
    firstSignatureDate: infoForm.value.tenant.firstSignatureDate,
    salesCompanyName: '', // 后续补上
    principalTypeName: setReconsitutionData(principalTypeList.value, infoForm.value.tenant.principalType, 'value', 'name'),
    coopStatusName: setReconsitutionData(coopStatusList.value, infoForm.value.tenant.coopStatus, 'value', 'name'),
    serviceBureauName: '', // 后续补上
    payTypeName: setReconsitutionData(payTypeList.value, infoForm.value.tenant.payType, 'value', 'name'),
    postSalesEngineer: '', // 后续补上    售后专员名称
    afterSalesSpecialist: '', // 后续补上  售后工程师名称
    pvName: setReconsitutionData(pvList.value, infoForm.value.expansion.pvId, 'pvId', 'pvName'),
    deployTypeName: setReconsitutionData(deployTypeList.value, infoForm.value.expansion.deployType, 'value', 'name'),
    startTime: infoForm.value.expansion.startTime,
    expirationTime: infoForm.value.expansion.expirationTime,
    orgCount: infoForm.value.expansion.orgCount,
    userCount: infoForm.value.expansion.userCount,
    userThresholds: infoForm.value.expansion.userThresholds,
    deployDate: infoForm.value.expansion.deployDate,
    publicNetworkIp: infoForm.value.expansion.publicNetworkIp,
    loginSite: infoForm.value.expansion.loginSite,
    softwareVersion: infoForm.value.expansion.softwareVersion, // 后续补上  软件版本号
    databaseClearingTime: infoForm.value.expansion.databaseClearingTime,
  }
  return obj
}
// 设置营业执照和委托书附件
const businessLicenseFileList = ref([])
const powerOfAttorneyFileList = ref([])
const setFile = () => {
  const isTrue = true
  // if (businessLicenseFileList.value.length <= 0 || powerOfAttorneyFileList.value.length <= 0) {
  //   isTrue = false
  //   if (businessLicenseFileList.value.length <= 0) {
  //     businessLicenseFileError.value = '请上传营业执照'
  //   }
  //   if (powerOfAttorneyFileList.value.length <= 0) {
  //     powerOfAttorneyFileError.value = '请上传授权委托书'
  //   }
  // }
  return isTrue
}
// watch(() => [businessLicenseFileList.value, powerOfAttorneyFileList.value], (newVal) => {
//   if (newVal[0].length > 0) {
//     businessLicenseFileError.value = ''
//   } else {
//     businessLicenseFileError.value = '请上传营业执照'
//   }
//   if (newVal[1].length > 0) {
//     powerOfAttorneyFileError.value = ''
//   } else {
//     powerOfAttorneyFileError.value = '请上传授权委托书'
//   }
// } )
// 新增/修改租户
const addUpdateTenant = () => {
  setFile()
  basicFormRef.value.validate((valid) => {
    if (valid && setFile()) {
      const params = deepClone(infoForm.value)
      delete params.tenant.accountUppercase
      delete params.expansion.remainingDay
      delete params.expansion.onlineNum
      params.saleAfters = []
      if (infoForm.value.tenant.businessLicenseFile && infoForm.value.tenant.businessLicenseFile.length > 0) {
        params.tenant.businessLicenseFile = infoForm.value.tenant.businessLicenseFile?.[0] || ''
      }
      params.tenant.businessLicense = ''
      if (infoForm.value.tenant.businessLicenseFile && infoForm.value.tenant.businessLicenseFile.length > 0) {
        params.tenant.powerOfAttorneyFile = infoForm.value.tenant.powerOfAttorneyFile?.[0] || ''
      }
      params.tenant.powerOfAttorney = ''
      params.tenant.fileReq = [
        handleFile.getFileData({ isRelated: true, objId: tenantId.value, objType: fileObjTypeEnum.TENANT_BUSINESS_LICENSE.value }),
        handleFileBook.getFileData({ isRelated: true, objId: tenantId.value, objType: fileObjTypeEnum.TENANT_POWER_OFATTORNEY.value })
      ]
      if (isSubmit.value) return
      isSubmit.value = true
      if (tenantId.value && tenantId.value !== '0') {
        params.editVo = setParams()
        updateTenant(tenantId.value, { ...params.tenant, ...params.expansion, ...params.saleAfters, ...params.editVo })
          .then(() => {
            isSubmit.value = false
            proxy.$modal.msgSuccess('修改成功')
            proxy.$tab.closeCurrentPage(route)
          })
          .catch(() => {
            isSubmit.value = false
          })
      } else {
        delete params.tenant.tenantId
        addTenant({ ...params.tenant, ...params.expansion, ...params.saleAfters })
          .then(() => {
            isSubmit.value = false
            proxy.$modal.msgSuccess('保存成功')
            proxy.$tab.closeCurrentPage(route)
          })
          .catch(() => {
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
  getVersionList(p)
    .then((res) => {
      if (res.code === 200) {
        res.data.forEach((item) => {
          item.pvId = parseFloat(item.pvId)
        })
        pvList.value = res.data
      }
    })
    .catch(() => {})
}

// 查询租户详情
const getTenantInfo = () => {
  getTenantDetail(tenantId.value).then((res) => {
    const data = res.data
    // nextTick(() => {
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
    // basicForm.value.passConfirm = data.adminPass;
    // moduleList.value = data.plateConfigs;
    // });
  })
}

const deployTypeChange = () => {
  if (infoForm.value.expansion.deployType === 2) {
    if (softwareVersionList.value.length > 1) {
      infoForm.value.expansion.softwareVersion = softwareVersionList.value[0].erpVersion
      infoForm.value.expansion.appVersion = softwareVersionList.value[0].appVersion
    } else {
      infoForm.value.expansion.softwareVersion = ''
      infoForm.value.expansion.appVersion = ''
    }
  } else {
    infoForm.value.expansion.softwareVersion = ''
    infoForm.value.expansion.appVersion = ''
  }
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
    text = `${str[0]}-${$event.target.value.toLocaleUpperCase()}`
    inittenantAccount.value = text
    infoForm.value.tenant.tenantAccount = text
  }
}
// 获得焦点
const isFocus = ref(false)
const focusNum = ref(0)
const onFocusTenantAccount = () => {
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
  if (val && !infoForm.value.tenant.orgNameDefault) {
    infoForm.value.tenant.orgNameDefault = val
  }
  if (!val || tenantNameCopy.value === val) return
  getTenantAccount({ tenantName: val })
    .then((res) => {
      tenantNameCopy.value = val
      inittenantAccount.value = res.data
      infoForm.value.tenant.tenantAccount = res.data
    })
    .catch(() => {})
}
watch(
  () => infoForm.value.tenant.tenantName,
  (newVal) => {
    if (!newVal) {
      infoForm.value.tenant.tenantAccount = ''
      infoForm.value.tenant.accountUppercase = ''
    }
  }
)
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
// const isPayChange = (val) => {
//   if (!val) {
//     basicForm.value.payTime = ''
//   }
// }

// 模块清单启用/禁用
// const enableModuleClick = (item) => {
//   item.isEnabled = item.isEnabled === 0 ? 1 : 0
//   item.enableDate = item.isEnabled === 0 ? dayjs().format('YYYY-MM-DD') : ''
// }

const initCapacityBlur = (val) => {
  if (val) {
    infoForm.value.expansion.initialCapacityGb = Number(val).toFixed(2)
  }
}

// 终止日期变更
const expireDateChange = () => {
  // dayjs().add(1, 'year').add(6, 'month').startOf('day').format('YYYY-MM-DD HH:mm:ss')
  // infoForm.expansion.expirationTime
  const expireTime = infoForm.value.expansion.expirationTime
  if (expireTime) {
    infoForm.value.expansion.databaseClearingTime = dayjs(expireTime).add(6, 'month').startOf('day').format('YYYY-MM-DD HH:mm:ss')
  }
}
</script>
<style lang="scss" scoped>
  .el-form-item--default{
    margin-bottom: 20px;
    .el-form-item__error{
      padding-top: 4px;
    }
  }
</style>
