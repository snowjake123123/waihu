<template>
  <div class="mt10">
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <TenantRemovalDialog ref="tenantRemovalRef" @changed="getList" />
    <div class="table">
      <div class="query">
        <el-input v-model.trim="params.keyword" placeholder="租户编号、租户简称、租户账号、默认组织、服务单位、ERP版本号" input-style="width: 500px">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="handleQuery" />
          </template>
        </el-input>
      </div>
      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 325" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="38" align="center" />
        <el-table-column type="index" label="行号" width="55" fixed>
          <template #default="scope">
            <span>{{ (params.pageNum - 1) * params.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="租户编号" width="100">
          <template #default="scope">
            <el-link v-if="Number(scope.row.deleteFlag) !== 1" :underline="false" type="primary" @click="lookDetail(scope.row.tenantId)">{{ scope.row.tenantCode }}</el-link>
            <span v-else>{{ scope.row.tenantCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="租户简称" prop="tenantName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="是否启用" width="120">
          <template #header>
            是否启用
            <ColumnFilter
              v-model:selectValue="params.isEnabled"
              :select-list="[
                { name: '启用', value: 0 },
                { name: '禁用', value: 1 }
              ]"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag
              :data="[
                { name: '启用', value: 0, type: 'success' },
                { name: '禁用', value: 1, type: 'danger' }
              ]"
              :value="scope.row.isEnabled"
            />
          </template>
        </el-table-column>
        <el-table-column label="是否删除" width="120">
          <template #header>
            是否删除
            <ColumnFilter
              v-model:selectValue="params.deleteFlag"
              :select-list="[
                { name: '未删除', value: 0 },
                { name: '已删除', value: 1 }
              ]"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag
              :data="[
                { name: '未删除', value: 0, type: 'success' },
                { name: '已删除', value: 1, type: 'danger' }
              ]"
              :value="scope.row.deleteFlag"
            />
          </template>
        </el-table-column>
        <el-table-column label="租户账号" prop="tenantAccount" :min-width="150" show-overflow-tooltip />
        <el-table-column label="租户来源" prop="createSourceName" :min-width="100" show-overflow-tooltip />
        <el-table-column label="默认组织" prop="orgNameDefault" :min-width="150" show-overflow-tooltip />
        <el-table-column label="超级管理员" prop="adminName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="联系电话" prop="phone" :min-width="120" show-overflow-tooltip />
        <el-table-column label="售后工程师" prop="postSalesEngineerName" :min-width="120" show-overflow-tooltip />
        <el-table-column label="产品类型" prop="pvName" :min-width="150" show-overflow-tooltip>
          <template #header>
            产品类型
            <ColumnFilter
              v-model:selectValue="params.pvIds"
              is-checkbox
              :select-list="[
                { name:'全部', value: 'all' },
                ...pvList,
              ]"
              @on-change="filterChange"
              @on-click="getPvList"
            />
          </template>
        </el-table-column>
        <el-table-column label="ERP版本号" prop="softwareVersion" width="180" show-overflow-tooltip />
        <el-table-column label="部署方式" prop="deployTypeName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="初始容量" prop="initialCapacityGbStr" width="180" show-overflow-tooltip />
        <el-table-column label="系统总存储使用量" prop="usedCapacityMbStr" width="180" show-overflow-tooltip>
          <template #default="scope">
            <span :class="{ 'danger-color' : scope.row.isOverCapacity }">{{ scope.row.usedCapacityMbStr }}</span>
          </template>
        </el-table-column>
        <el-table-column label="数据库存储使用量" prop="dbCapacityMbStr" width="180" show-overflow-tooltip />
        <el-table-column label="文件存储使用量" prop="fileCapacityMbStr" width="180" show-overflow-tooltip />
        <el-table-column label="服务单位" prop="serviceBureauName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="售后专员" prop="afterSalesSpecialistName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="终止日期" prop="expirationTime" :min-width="150" show-overflow-tooltip />
        <el-table-column label="剩余天数" prop="remainingDay" :min-width="100" show-overflow-tooltip />
        <el-table-column label="清库日期" prop="databaseClearingTime" :min-width="170" show-overflow-tooltip />
        <el-table-column label="创建人" prop="createName" width="100" />
        <el-table-column label="创建时间" prop="createTime" width="120" />
        <el-table-column label="备注" prop="remarks" :min-width="150" show-overflow-tooltip />
      </el-table>
      <pagination
        v-show="total > 0"
        v-model:page="params.pageNum"
        v-model:limit="params.pageSize"
        :total="total"
        @pagination="getList" />
    </div>
    <!-- 修改密码 -->
    <el-dialog
      v-model="pwdShow"
      class="jh-dialog"
      :width="'500px'"
      :close-on-click-modal="false"
      @close="cancelChangePwd"
    >
      <template #header>
        <div class="title"><span></span>修改密码</div>
      </template>
      <el-form
        ref="pwdFormRef"
        :model="pwdForm"
        :rules="pwdRules"
        label-width="100px"
      >
        <el-form-item label="授权码：" prop="authorizationCode">
          <el-input v-model.trim="pwdForm.authorizationCode" placeholder="请输入"></el-input>
        </el-form-item>
        <el-form-item label="新密码：" prop="newPassword">
          <el-input v-model.trim="pwdForm.newPassword" type="password" placeholder="请输入" autocomplete="new-password" show-password></el-input>
        </el-form-item>
        <el-form-item label="确认新密码：" prop="confirmPassword">
          <el-input v-model.trim="pwdForm.confirmPassword" type="password" placeholder="请输入" autocomplete="new-password" show-password></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelChangePwd">取消</el-button>
          <el-button type="primary" @click="saveChangePwd">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 修改记录 -->
    <el-dialog
      v-model="recordShow"
      modal-class="jh-dialog"
      width="60%"
      :close-on-click-modal="false"
      append-to-body
      @close="cancelRecord">
      <template #header>
        <div class="title"><span></span>修改记录</div>
      </template>
      <div class="operate">
        <el-input v-model.trim="recordParams.keyword" placeholder="字段名称" style="width: 40%;" @keyup.enter="searchRecord">
          <template #append>
            <el-button :icon="Search" class="btn" @click="searchRecord" />
          </template>
        </el-input>
      </div>
      <el-table v-loading="recordLoading" :data="recordList" :max-height="500">
        <el-table-column type="index" label="行号" width="60" fixed>
          <template #default="scope">
            <span>{{ (recordParams.pageNum - 1) * recordParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="plateName" label="板块名称" width="100" show-overflow-tooltip></el-table-column>
        <el-table-column prop="fieldName" label="字段名称" width="160" show-overflow-tooltip></el-table-column>
        <el-table-column prop="operateType" label="操作类型" width="100" show-overflow-tooltip></el-table-column>
        <el-table-column prop="beforeEdit" label="修改前值" :min-width="100" show-overflow-tooltip></el-table-column>
        <el-table-column prop="afterEdit" label="修改后值" :min-width="100" show-overflow-tooltip></el-table-column>
        <el-table-column prop="operateAccount" label="工号" width="120" show-overflow-tooltip></el-table-column>
        <el-table-column prop="operateName" label="修改人" width="100"></el-table-column>
        <el-table-column prop="operateTime" label="操作时间" width="160"></el-table-column>
      </el-table>
      <pagination
        v-show="recordTotal > 0"
        v-model:page="recordParams.pageNum"
        v-model:limit="recordParams.pageSize"
        :total="recordTotal"
        @pagination="getRecordList" />
    </el-dialog>
    <!-- 维护版本号 -->
    <el-dialog
      v-model="versionShow"
      class="jh-dialog"
      :width="'500px'"
      :close-on-click-modal="false"
      @close="cancelChangeVersion"
    >
      <template #header>
        <div class="title"><span></span>维护版本号</div>
      </template>
      <el-form
        ref="versionFormRef"
        :model="versionForm"
        :rules="versionRules"
        label-suffix="："
        label-width="110px"
      >
        <el-form-item label="ERP版本号" prop="softwareVersion">
          <el-select
            v-model="versionForm.softwareVersion"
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
        <el-form-item label="APP版本号" prop="appVersion">
          <el-input v-model.trim="versionForm.appVersion" disabled placeholder="根据选的版本号自动展示APP版本号"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button type="primary" @click="saveChangeVersion">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 租户配置 -->
    <el-dialog v-model="settingShow" width="40%" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelSetting">
      <template #header>
        <div class="title"><span />租户配置</div>
      </template>
      <el-form ref="settingFormRef" :model="settingForm" label-width="100px" label-suffix="：">
        <el-form-item label="租户简称" prop="tenantName">
          <el-input v-model="settingForm.tenantName" placeholder="" disabled />
        </el-form-item>
        <el-form-item label="增值服务">
          <template v-for="itm in menuGroupList" :key="itm.groupId">
            <el-button @click="menuGroupClick(itm)">{{ itm.groupName }}</el-button>
          </template>
        </el-form-item>
        <el-form-item label="菜单配置">
          <el-scrollbar :height="400" style="width: 100%;">
            <el-tree
              ref="settingTreeRef"
              class="tree-border"
              :data="settingMenuList"
              show-checkbox
              :check-on-click-node="true"
              node-key="menuId"
              :props="{ label: 'menuName', children: 'children' }"
            ></el-tree>
          </el-scrollbar>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSetting">取消</el-button>
          <el-button :loading="settingLoading" type="primary" style="margin-left: 30px;" @click="saveSetting">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { Search } from '@element-plus/icons-vue'
import {
  queryTenantList,
  enableOrDisableTenant,
  changeTenantPwd,
  getAuthCode,
  geteditRecordPage,
  editVersionApi,
  quereyTenantMenuApi,
  saveTenantMenuApi,
} from '@/api/tenant/tenant'
import CommonTag from '@/components/CommonTag'
import { useRouter } from 'vue-router'
import { useWindowSize } from '@vueuse/core'
import { getVersionNumberListApi } from '@/api/tenant/versionNumberManage'
import { handleTree } from '@/utils/util'
import { listMenu, queryMenuGroupListApi, queryMenuGroupDetail } from '@/api/meta/menu'
import { getVersionDetail, getVersionList } from '@/api/tenant/version'
import ColumnFilter from '@/components/ColumnFilter'
import TenantRemovalDialog from './components/TenantRemovalDialog.vue'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const router = useRouter()
const tenantRemovalRef = ref()

const params = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 10,
  isEnabled: null,
  deleteFlag: null,
  pvIds: [],
  isPay: null
})
const recordParams = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 10,
  dataId: null
})
const ids = ref([])
const list = ref([])
const recordList = ref([])
const loading = ref(false)
const recordLoading = ref(false)
const recordShow = ref(false)
const total = ref(0)
const recordTotal = ref(0)
// 修改密码
const pwdShow = ref(false)
const pwdForm = ref({})
const pwdFormRef = ref()
const tableRef = ref()
const pwdRules = {
  authorizationCode: [{ required: true, trigger: 'blur', message: '请输入授权码' }],
  newPassword: [{
    required: true,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      if (!value) {
        callback('请输入密码')
      } else if (value.length < 6) {
        callback('密码至少6位数')
      } else if (pwdForm.value.confirmPassword && value !== pwdForm.value.confirmPassword) {
        callback('两次输入密码不一致')
      } else {
        callback()
      }
    }
  }],
  confirmPassword: [{
    required: true,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      if (!value) {
        callback('请输入确认密码')
      } else if (value.length < 6) {
        callback('密码至少6位数')
      } else if (pwdForm.value.newPassword && value !== pwdForm.value.newPassword) {
        callback('两次输入密码不一致')
      } else {
        callback()
      }
    }
  }]
}
// 维护版本号
const versionShow = ref(false)
const versionForm = ref({})
const versionFormRef = ref()
const versionRules = {
  softwareVersion: [
    { required: true, trigger: 'change', message: '选择ERP版本号' }
  ],
}
const softwareVersionList = ref([])
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:tenant:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:tenant:edit'],
  },
  {
    id: 30,
    name: '启用',
    permission: ['sys:tenant:enable'],
  },
  {
    id: 31,
    name: '禁用',
    permission: ['sys:tenant:disabled'],
  },
  {
    id: 3,
    name: '操作',
    permission: ['sys:tenant:buttons'],
    children: [
      {
        id: 33,
        name: '生成授权码',
        permission: ['sys:tenant:authorize'],
      },
      {
        id: 32,
        name: '重置密码',
        permission: ['sys:tenant:reset:pwd'],
      },
      {
        id: 34,
        name: '操作记录',
        permission: ['sys:tenant:operation:record'],
      },
      {
        id: 37,
        name: '删除租户',
        permission: ['sys:tenant:delete'],
      },
      {
        id: 38,
        name: '删除进度',
        permission: ['sys:tenant:delete'],
      }
    ]
  },
  {
    id: 4,
    name: '维护版本号',
    permission: ['sys:tenant:upholdVersion'],
  },
  {
    id: 5,
    name: '租户配置',
    permission: ['sys:tenant:auth:menu'],
  },
])
const pvList = ref([])
// 租户配置
const allMenuList = ref([])
const settingShow = ref(false)
const settingForm = ref({})
const settingFormRef = ref()
const settingMenuList = ref([])
const settingTreeRef = ref()
const settingLoading = ref(false)
const menuGroupList = ref([])

onMounted(() => {
  getList()
  getVersionNumberList()
  getAllMenu()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
const getVersionNumberList = () => {
  getVersionNumberListApi({}).then(res => {
    softwareVersionList.value = res.data
  })
}

// 查询数据
const getList = () => {
  loading.value = true
  queryTenantList(params).then(res => {
    loading.value = false
    const data = res.data
    list.value = data.list
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 37 || id === 38) {
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('请选择单一租户')
      return
    }
    const row = list.value.find(tenant => String(tenant.tenantId) === String(ids.value[0]))
    if (!row || String(row.tenantId) === '1') {
      proxy.$modal.msgWarning('默认租户不允许删除')
      return
    }
    tenantRemovalRef.value.open(row, id === 37)
    return
  }
  if (id === 1) { // 新增
    router.push({ name: 'TenantData', params: { tenantId: '0' }})
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('请选择单一租户主体')
      return
    }
    router.push({ name: 'TenantData', params: { tenantId: ids.value[0] }})
  } else if (id === 30) { // 启用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要启用的租户')
      return
    }
    enableOrDisable(0)
  } else if (id === 31) { // 禁用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要禁用的租户')
      return
    }
    enableOrDisable(1)
  } else if (id === 32) { // 修改密码
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('请选择单一租户主体')
      return
    }
    pwdShow.value = true
  } else if (id === 33) { // 生成授权码
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('请选择单一租户主体')
      return
    }
    getAuthCode(ids.value[0]).then(res => {
      if (res.code === 200) {
        proxy.$modal.alertSuccess(`请复制授权码：${res.data}`)
      }
    })
  } else if (id === 34) { // 操作记录
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('请选择单一租户主体')
      return
    }
    recordShow.value = true
    getRecordList()
  } else if (id === 4) {
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的租户数据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('暂不支持多选数据')
      return
    }
    versionShow.value = true
  } else if (id === 5) { // 租户配置
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要配置的租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('暂不支持多选数据')
      return
    }
    settingShow.value = true
    const obj = list.value.find(item => item.tenantId === ids.value[0])
    settingForm.value.tenantName = obj.tenantName
    settingForm.value.pvId = obj.pvId
    settingForm.value.pvName = obj.pvName
    getMenuGroupList()
    // 查询版本详情
    const allMenus = JSON.parse(JSON.stringify(allMenuList.value))
    getVersionDetail(obj.pvId).then(res => {
      const list = res.data?.menuIds || []
      const arr = []
      allMenus.forEach(item => {
        if (list.includes(item.menuId)) {
          item.disabled = true
        }
        arr.push(item)
      })
      settingMenuList.value = handleTree(arr, 'menuId', 'parentId', 'children')
      getTenantMenu(list)
    })
  }
}

// 确认状态筛选
const filterChange = () => {
  params.pageNum = 1
  getList()
}

// 查询版本漏斗数据
const getPvList = () => {
  getVersionList().then(res => {
    const list = res.data || []
    const arr = []
    list.forEach(item => {
      arr.push({
        name: item.pvName,
        value: item.pvId,
      })
    })
    pvList.value = arr
  })
}

// 搜索修改记录
const searchRecord = () => {
  recordParams.pageNum = 1
  getRecordList()
}
// 取消查看修改记录
const cancelRecord = () => {
  recordLoading.value = false
  recordList.value = []
  recordParams.pageNum = 1
}
// 操作记录
const getRecordList = () => {
  recordParams.dataId = ids.value[0]
  geteditRecordPage(recordParams).then(res => {
    recordList.value = res.data.list
    recordTotal.value = res.data.total
  }).catch(() => {})
}
const enableOrDisable = (status) => {
  const d = {
    idList: ids.value,
    status
  }
  enableOrDisableTenant(d).then(() => {
    const text = status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(`${text}成功!`)
    getList()
  })
}

/** 选择条数  */
const handleSelectionChange = (selection) => {
  ids.value = selection.map(item => item.tenantId)
}

// 搜索
const handleQuery = () => {
  params.pageNum = 1
  params.pvIds = []
  getList()
}

// 查看租户
const lookDetail = (tenantId) => {
  router.push({ name: 'TenantDetail', params: { tenantId }})
}

// 取消修改密码
const cancelChangePwd = () => {
  pwdShow.value = false
  pwdFormRef.value.resetFields()
}

// 保存修改密码
const saveChangePwd = () => {
  pwdFormRef.value.validate(valid => {
    if (valid) {
      const d = {
        id: ids.value[0],
        ...pwdForm.value
      }
      changeTenantPwd(d).then(() => {
        proxy.$modal.msgSuccess('重置密码成功！')
        cancelChangePwd()
      })
    }
  })
}

const versionChange = (e) => {
  const list = softwareVersionList.value.filter(item => item.erpVersion === e)
  if (list.length > 0) {
    versionForm.value.appVersion = list[0].appVersion
  } else {
    versionForm.value.appVersion = ''
  }
}

// 取消维护版本号
const cancelChangeVersion = () => {
  versionShow.value = false
  versionFormRef.value.resetFields()
}

// 保存维护版本号
const saveChangeVersion = () => {
  versionFormRef.value.validate(valid => {
    if (valid) {
      editVersionApi(ids.value[0], versionForm.value).then(() => {
        proxy.$modal.msgSuccess('维护版本号成功！')
        cancelChangeVersion()
        getList()
      })
    }
  })
}

/** ************************************* 租户配置 *********************************** */

// 查询全部菜单
const getAllMenu = () => {
  listMenu().then(res => {
    allMenuList.value = res.data || []
  })
}

// 查询功能组列表
const getMenuGroupList = () => {
  queryMenuGroupListApi().then(res => {
    const { data = [] } = res
    menuGroupList.value = data
  })
}

// 查询租户已授权菜单
const getTenantMenu = (list = []) => {
  quereyTenantMenuApi(ids.value[0]).then(res => {
    const menus = res.data || []
    const menuIds = menus.concat(list)
    menuIds.forEach(v => {
      nextTick(() => {
        settingTreeRef.value.setChecked(v, true, false)
      })
    })
  })
}

// 增值服务点击
const menuGroupClick = (itm) => {
  queryMenuGroupDetail(itm.groupId).then(res => {
    const menuList = res.data?.menuList || []
    menuList.forEach(i => {
      nextTick(() => {
        settingTreeRef.value.setChecked(i.menuId, true, false)
      })
    })
    proxy.$modal.msgSuccess('操作成功！')
  })
}

// 取消租户配置
const cancelSetting = () => {
  settingShow.value = false
  settingLoading.value = false
  settingMenuList.value = []
  settingForm.value = {}
}

// 保存配置
const saveSetting = () => {
  settingFormRef.value.validate(valid => {
    if (valid) {
      // 被选中的菜单节点
      const checkedKeys = settingTreeRef.value.getCheckedKeys()
      // 半选中的菜单节点
      const halfCheckedKeys = settingTreeRef.value.getHalfCheckedKeys()
      const menuIds = checkedKeys.concat(halfCheckedKeys)
      if (menuIds.length === 0) {
        proxy.$modal.msgSuccess('请选择菜单！')
        return
      }
      const d = {
        menuIds: menuIds,
        tenantId: ids.value[0],
      }
      if (settingLoading.value) {
        return
      }
      settingLoading.value = true
      saveTenantMenuApi(d).then(() => {
        settingLoading.value = false
        proxy.$modal.msgSuccess('配置成功！')
        cancelSetting()
      }).catch(() => {
        settingLoading.value = false
      })
    }
  })
}

</script>
<style lang="scss" scoped>
  .table {
    padding: 20px 0 20px 20px;
    background-color: #fff;
    .query {
      padding: 0 20px 15px 0;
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
  .operate {
    padding-bottom: 15px;
    .btn {
      height: 26px;
      padding: 0 0;
      margin: 0 0;
      display: block;
    }
  }
  .danger-color {
    color: var(--el-color-danger);
  }
</style>
