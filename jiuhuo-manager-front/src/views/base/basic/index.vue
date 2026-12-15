<template>
  <div class="app-container">
    <!-- 部门 表格筛选-->
    <div class="nav-box">
      <div class="nav-left">
        <div class="list-title"><span></span>基础资料</div>
        <ul class="nav-ul">
          <li
            v-for="(item, index) in moduleList"
            :key="item.dictValue"
            class="C404041"
            :class="currentIndex == index ? 'selectedItem' : ''"
            :style="`background-color: ${currentIndex == index ? theme : ''};`"
            @click="onSelectModule(item, index)">
            {{ item.dictLabel }}
          </li>
        </ul>
      </div>
      <div class="nav-right">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionList" @action-click="menuClick" />
        <div class="data-content">
          <CommonSearch v-if="codeParams.type === 'Port'" ref="commonSearchRef" placeholder="港口代码、中文名称、英文名称、所在国家、航线" @search="onSearch" @input-search="onSearchFilter" />
          <el-table ref="tableRef" v-loading="isLoading" class="gw-table" :data="pageList" :height="height - 241" row-key="id" @row-click="rowClick" @selection-change="onSelectionCodeChange">
            <el-table-column type="selection" width="55" fixed />
            <el-table-column type="index" label="行号" width="60" fixed>
              <template #default="scope">
                <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
              </template>
            </el-table-column>
            <el-table-column v-for="(item, index) in ColData" :key="index" :prop="item.prop" :label="item.label" :width="item.width" show-overflow-tooltip>
              <template v-if="item.prop == 'status'" #default="scope">
                <el-tag :type="scope.row.status == 0 ? 'success' : 'danger'">
                  {{ scope.row.status == 0 ? '启用' : '禁用' }}
                </el-tag>
              </template>
              <template v-else-if="item.prop == 'useGroupList'" #default="scope">
                {{ scope.row.useGroupList }}
              </template>
              <template v-else-if="item.prop == 'isBuildIn'" #default="scope">
                {{ scope.row.isBuildIn ? '是' : '否' }}
              </template>
            </el-table-column>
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
            v-show="total > 0"
            v-model:page="queryParams.pageNum"
            v-model:limit="queryParams.pageSize"
            :page-sizes="[10, 20, 30, 50, 100]"
            :total="total"
            @pagination="getPageList" />
        </div>
      </div>
    </div>
    <!-- 新增/编辑 弹窗 -->
    <el-dialog v-model="isShow" class="gw-dialog" show-close :width="'800px'" :close-on-click-modal="false" @close="onClosePopup">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}{{ codeParams.dictLabel }}</div>
      </template>
      <el-form ref="editSupportFormRef" :model="addForm" label-width="90px" class="gw-form" :rules="rateRules">
        <el-row v-if="codeParams.dictLabel == '税率'" :gutter="10">
          <el-col :span="12" style="display: flex">
            <el-form-item label="税率：" prop="taxRate" style="flex: 1">
              <el-input v-model="addForm.taxRate" placeholder="请输入" maxlength="10"></el-input>
            </el-form-item>
            <span style="width: 20px; position: relative; margin: 4px 0 0 5px"> % </span>
          </el-col>
          <el-col :span="12">
            <el-form-item label="展示名称：" prop="cnName" style="flex: 1" :rules="[{ required: true, trigger: 'blur', message: '请输入展示名称' }]">
              <el-input v-model="addForm.cnName" placeholder="请输入" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-else :gutter="10">
          <el-col v-if="codeParams.dictLabel == '结算方式'" :span="12">
            <el-form-item label="缩写：" prop="abbreviation">
              <el-input v-model="addForm.abbreviation" placeholder="请输入" maxlength="20"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="中文名称：" prop="cnName" :rules="[{ required: true, trigger: 'blur', message: '请输入中文名称' }]">
              <el-input v-model="addForm.cnName" placeholder="请输入" maxlength="50"></el-input>
            </el-form-item>
          </el-col>
          <el-col v-if="codeParams.dictLabel == '结算方式'" :span="12">
            <el-form-item label="应用范围：" prop="useBill">
              <el-select v-model="addForm.useBill" multiple>
                <el-option
                  v-for="item in [{name: '出口订单', id: '1'},{ name: '内销订单', id: '2' },{ name: '还款单', id: '3' }]"
                  :key="'useBill' + item.id"
                  :label="item.name"
                  :value="item.id">

                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称：" prop="enName" :rules="[{ required: codeParams.dictLabel == '币别' || codeParams.dictLabel == '银行名称' ? true : false, trigger: 'blur', message: '请输入英文名称' }]">
              <el-input v-model="addForm.enName" placeholder="请输入" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col v-if="codeParams.dictLabel == '币别'" :span="12">
            <el-form-item label="货币符号：" prop="currencySymbol" :rules="[{ required: true, trigger: 'blur', message: '请输入货币符号' }]">
              <el-input v-model="addForm.currencySymbol" placeholder="请输入" maxlength="10"></el-input>
            </el-form-item>
          </el-col>
          <template v-if="codeParams.type === 'Port'">
            <el-col :span="12">
              <el-form-item label="所在国家：" prop="countryName" class="gw-select-wrap" :rules="[{ required: true, trigger: 'change', message: '请选择所在国家' }]">
                <el-select v-model="addForm.countryName" filterable clearable @change="onChangePort">
                  <el-option v-for="item in countryList" :key="item.id" :label="item.cname" :value="item.cname"></el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="港口代码：" prop="baseDataCode" :rules="[{ required: true, trigger: 'blur', message: '请输入港口代码' }]">
                <el-input v-model="addForm.baseDataCode" placeholder="请输入" maxlength="50" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="航线：" prop="airLine" :rules="[{ required: true, trigger: 'blur', message: '请输入航线' }]">
                <el-input v-model="addForm.airLine" placeholder="请输入" maxlength="50" />
              </el-form-item>
            </el-col>
          </template>
        </el-row>
        <el-row :gutter="10">
          <el-col :span="12">
            <el-form-item label="创建人：">
              <el-input v-model="addForm.createName" placeholder="请输入" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建日期：">
              <el-input v-model="addForm.createTime" placeholder="请输入" disabled />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="onClosePopup">取消</el-button>
          <el-button type="primary" :loading="isSubmit" @click="onSubmitData">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="BaseBasic">
import { Sort } from '@element-plus/icons-vue'
import Sortable from 'sortablejs'
import useSettingsStore from '@/store/modules/settings.js'
import { reactive, toRefs, ref, computed, onMounted } from 'vue'
import { getCreateUserAndTime } from '@/utils/util.js'
import { listCode, insertCurrency, updateCurrency, insertPort, updatePort, insertTaxRate, updateTaxRate, insertcommon, updatecommon, deleteApi, getDetailApi, enableOrDisableCode, setSortApi } from '@/api/base/basic'
import { getDicts } from '@/api/meta/dict/data'
import { useWindowSize } from '@vueuse/core'
import { queryAllCountryToPort } from '@/api/base/country'
import CommonSearch from '@/components/CommonSearch'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const isSubmit = ref(false)
const isLoading = ref(false)
const isShow = ref(false)
const isAdd = ref(false)
const tableRef = ref([])
const isSupperAdmin = ref(false) // 是否为超级管理员
const pageList = ref([])
const selectList = ref([])
const moduleList = ref([]) // 模块list
const portGroupList = ref([]) // 港口所属分组
const theme = computed(() => {
  return useSettingsStore().theme
})
const total = ref(0)
const currentIndex = ref(0)
const list = ref([
  {
    name: '新增',
    type: 'add',
    id: 1,
    permission: ['sys:base:data:add'],
  },
  {
    name: '修改',
    type: 'update',
    id: 2,
    permission: ['sys:base:data:edit'],
  },
  {
    name: '删除',
    type: 'delect',
    id: 3,
    permission: ['sys:base:data:delete'],
  },
  {
    name: '操作',
    type: 'set',
    id: 4,
    permission: ['sys:base:data:buttons'],
    children: [
      {
        id: 4001,
        name: '启用',
        type: 'enable',
        permission: ['sys:base:data:enable'],
      },
      {
        id: 4002,
        name: '禁用',
        type: 'disable',
        permission: ['sys:base:data:disabled'],
      },
    ],
  },
  {
    name: '共享',
    type: 'ass',
    id: 6,
    permission: [],
    children: [
      {
        name: '共享',
        type: 'assign',
        id: 6001,
        permission: []
      },
      {
        name: '共享记录',
        type: 'assignRecord',
        id: 6002,
        permission: []
      },
    ],
  },
  {
    name: '工具',
    type: 'tool',
    id: 5,
    permission: [],
    children: [
      // {
      //   name: "选项",
      //   type: 'select',
      //   id: 5001,
      // },
      {
        name: '打印',
        type: 'print',
        id: 5002,
        permission: []
      },
      {
        name: '导出PDF',
        type: 'pdf',
        id: 5003,
        permission: []
      },
    ],
  }
])
const actionList = ref(list.value)
const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 20,
    keyword: '',
  },
  codeParams: {
    type: undefined, //	辅助资料类型
  },
  addForm: {
    code: undefined,
    status: 0, // 禁用 / 启用
    createTime: undefined,
    createName: undefined,
    cnName: undefined,
    enName: undefined,
    currencySymbol: undefined,
    countryName: undefined,
    countryId: undefined,
    baseDataCode: undefined,
    baseDataId: null,
    baseDataType: '',
    airLine: undefined,
    taxRate: undefined,
    sourceName: undefined,
    sourceWay: undefined,
    useGroup: [],
    useBill: [],
    abbreviation: '',
  }
})
const { queryParams, codeParams, addForm } = toRefs(data)
const searchForm = ref('sys_base_data_type')
const editSupportFormRef = ref()
const useGroupList = ref([])
const rateRules = {
  taxRate: [{
    required: true,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      const reg = /^(?:0|[1-9][0-9]?|100)(\.[0-9]{0,2})?$/
      if (!value && value !== 0) {
        callback(new Error('请输入税率'))
      } else if (!reg.test(value)) {
        callback(new Error('格式错误'))
      } else if (parseFloat(value) > 100) {
        callback(new Error('税率不可超过100'))
      } else {
        callback()
      }
    }
  }],
  // enName: [{
  //   required: codeParams.value.dictLabel == '币别' ? true : false,
  //   trigger: 'blur',
  //   validator: (rule, value, callback) => {
  //     if (!value) {
  //       callback(new Error('请输入英文名称'))
  //     } else {
  //       callback()
  //     }
  //   }
  // }]
}
const commonSearchRef = ref()

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    onAdd()
  } else if (id === 2) { // 修改
    onUpdate()
  } else if (id === 3) { // 删除
    onDelect()
  } else if (id === 4001) { // 启用
    onEnable()
  } else if (id === 4002) { // 禁用
    onDisable()
  }
}
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
const selectable = (row) => {
  if (!isSupperAdmin.value) {
    if (row.isBuildIn) {
      return false
    } else {
      return true
    }
  } else {
    return true
  }
}
getDicts('sys_base_data_port_group').then(res => {
  portGroupList.value = res.data
  portGroupList.value.shift()
})
getDicts('sys_attachment_use_group').then(res => {
  useGroupList.value = res.data
})
watch(() => codeParams.value.type, () => {
  // if (newVal && newVal === 'Currency') {
  //   if (!isSupperAdmin.value) {
  //     actionList.value = []
  //   } else {
  //     actionList.value = list.value
  //   }
  // } else {
  actionList.value = list.value
  // }
}, { deep: true })
onMounted(() => {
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
      // tableData.value = []
      const sortVos = []
      newArray.forEach((item) => {
        sortVos.push({
          id: item.baseDataId,
          sort: item.sort
        })
      })

      nextTick(() => {
        setDataSort({ dataType: 0, sortVos })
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
// 选择港口
function onChangePort(val) {
  if (!val) {
    addForm.value.countryId = undefined
    return
  }
  const obj = countryList.value.find((item) => {
    return item.cname === val
  })
  addForm.value.countryId = obj ? obj.id : undefined
}
// 设置创建人和时间
function setCreateData() {
  addForm.value.createTime = getCreateUserAndTime().createTime
  addForm.value.createName = getCreateUserAndTime().createName
}

// 获取分页数据
function getPageList() {
  isLoading.value = true
  pageList.value = []
  listCode({ ...queryParams.value, ...codeParams.value }).then(res => {
    isLoading.value = false
    pageList.value = res.data.list
    total.value = res.data.total
  }).catch(() => {
    isLoading.value = false
  })
}
// 获取模块list
function getModuleList() {
  getDicts(searchForm.value).then(res => {
    moduleList.value = res.data
    codeParams.value.type = moduleList.value[0].dictValue
    codeParams.value.dictLabel = moduleList.value[0].dictLabel
    getPageList()
    setColData()
  })
}
// 获取详情
function getDetail(code) {
  getDetailApi(code).then(res => {
    const data = res.data
    data.useGroup = data.useGroup ? data.useGroup.split(',') : []
    data.useBill = data.useBill ? data.useBill.split(',') : []
    addForm.value = data
  })
}

function onSelectionCodeChange(val) {
  selectList.value = val
}
// 选择模块
function onSelectModule(item, index) {
  currentIndex.value = index
  codeParams.value.type = item.dictValue
  codeParams.value.dictLabel = item.dictLabel
  queryParams.value.keyword = ''
  getPageList()
  setColData()
}
const ColData = ref([])
function setColData() {
  ColData.value = [
    {
      prop: 'cnName',
      label: '中文名称'
    },
    {
      prop: 'enName',
      label: '英文名称'
    },
    {
      prop: 'status',
      label: '启用状态'
    },
    {
      prop: 'isBuildIn',
      label: '是否系统内置',
    },
    {
      prop: 'createName',
      label: '创建人'
    },
    {
      prop: 'createTime',
      label: '创建日期'
    },
  ]
  if (codeParams.value.type === 'Currency') { // 币别
    ColData.value = [
      {
        prop: 'cnName',
        label: '中文名称'
      },
      {
        prop: 'enName',
        label: '英文名称'
      },
      {
        prop: 'currencySymbol',
        label: '货币符号'
      },
      {
        prop: 'status',
        label: '启用状态'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置',
      },
      {
        prop: 'createName',
        label: '创建人'
      },
      {
        prop: 'createTime',
        label: '创建日期'
      },
    ]
  } else if (codeParams.value.type === 'Bank') { // 银行
    ColData.value = [
      {
        prop: 'cnName',
        label: '中文名称'
      },
      {
        prop: 'enName',
        label: '英文名称'
      },
      {
        prop: 'status',
        label: '启用状态'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置',
      },
      {
        prop: 'createName',
        label: '创建人'
      },
      {
        prop: 'createTime',
        label: '创建日期'
      },
    ]
  } else if (codeParams.value.type === 'TaxRate') { // 税率
    ColData.value = [
      {
        prop: 'taxRateDetail',
        label: '税率'
      },
      {
        prop: 'cnName',
        label: '展示名称'
      },
      {
        prop: 'status',
        label: '启用状态'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置',
      },
      {
        prop: 'createName',
        label: '创建人'
      },
      {
        prop: 'createTime',
        label: '创建日期'
      },
    ]
  } else if (codeParams.value.type === 'Port') { // 港口
    ColData.value = [
      {
        prop: 'baseDataCode',
        label: '港口代码'
      },
      {
        prop: 'cnName',
        label: '中文名称'
      },
      {
        prop: 'enName',
        label: '英文名称'
      },
      {
        prop: 'countryName',
        label: '所在国家'
      },
      {
        prop: 'airLine',
        label: '航线'
      },
      {
        prop: 'status',
        label: '启用状态'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置',
      },
      {
        prop: 'createName',
        label: '创建人'
      },
      {
        prop: 'createTime',
        label: '创建日期'
      },
    ]
  } else if (codeParams.value.type === 'ClearingForm') {
    ColData.value = [
      {
        prop: 'cnName',
        label: '中文名称'
      },
      {
        prop: 'enName',
        label: '英文名称'
      },
      {
        prop: 'abbreviation',
        label: '缩写'
      },
      {
        prop: 'useBillName',
        label: '应用范围'
      },
      {
        prop: 'status',
        label: '启用状态'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置',
      },
      {
        prop: 'createName',
        label: '创建人'
      },
      {
        prop: 'createTime',
        label: '创建日期'
      },
    ]
  }
}


function getQusetApi() {
  if (codeParams.value.type === 'Currency') { // 币别
    if (isAdd.value) {
      return insertCurrency
    } else {
      return updateCurrency
    }
  } else if (codeParams.value.type === 'TaxRate') { // 税率
    if (isAdd.value) {
      return insertTaxRate
    } else {
      return updateTaxRate
    }
  } else if (codeParams.value.type === 'Port') { // 港口
    if (isAdd.value) {
      return insertPort
    } else {
      return updatePort
    }
  } else { // 通用
    if (isAdd.value) {
      return insertcommon
    } else {
      return updatecommon
    }
  }
}

// 输入框筛选
function onSearch(value) {
  queryParams.value.pageNum = 1
  queryParams.value.keyword = value
  queryParams.value.parentId = ''
  getPageList()
}

// 输入框输入
function onSearchFilter(value) {
  if (!value) {
    queryParams.value.keyword = ''
    onSearch()
  }
}

function onSubmitData() {
  editSupportFormRef.value.validate(valid => {
    if (valid) {
      const API = getQusetApi()
      if (isSubmit.value) return
      isSubmit.value = true
      const params = JSON.parse(JSON.stringify(addForm.value))
      // 港口：countryId 兜底，确保 m_base_data 落库国家id
      if (!params.countryId && params.countryName) {
        const countryObj = countryList.value.find((item) => {
          return item.cname === params.countryName
        })
        if (countryObj) {
          params.countryId = countryObj.id
        }
      }
      params.baseDataType = codeParams.value.type
      params.baseDataId = selectList.value[0]?.baseDataId || null
      params.useGroup = params.useGroup ? params.useGroup.join(',') : ''
      params.useBill = params.useBill ? params.useBill.join(',') : ''
      API(params).then(() => {
        isSubmit.value = false
        proxy.$modal.msgSuccess(
          `操作成功!`
        )
        reset()
        getPageList()
        isShow.value = false
      }).catch(() => {
        isSubmit.value = false
      })
    }
  })
}
const countryList = ref([])
// 查询国家和地理区域
const getCountryOrAreaData = () => {
  queryAllCountryToPort().then(res => {
    countryList.value = res.data
  }).catch(() => {})
}
// 新增
function onAdd() {
  isAdd.value = true
  isShow.value = true
  setCreateData()
  if (codeParams.value.type === 'Port') {
    getCountryOrAreaData()
  }
}
// 修改
function onUpdate() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      '请选择一个要修改的单据'
    )
    return false
  }
  if (selectList.value.length > 1) {
    proxy.$modal.msgWarning(
      '只能选择一条单据'
    )
    return false
  }
  // 内置资料 不是超级管理员的身份时：不可修改和删除
  // if (!isSupperAdmin.value) {
  //   if (selectList.value[0].isBuildIn) {
  //     proxy.$modal.msgWarning(
  //       '内置资料，不可修改！'
  //     )
  //     return false
  //   }
  // }
  getDetail(selectList.value[0].baseDataId)
  if (codeParams.value.type === 'Port') {
    getCountryOrAreaData()
  }
  isAdd.value = false
  isShow.value = true
}
// 删除
function onDelect() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      '请选择要删除的数据'
    )
    return false
  }
  proxy.$modal.confirm('您确定要删除选中的数据吗？', '删除提示').then(() => {
    const arr = []
    selectList.value.forEach(item => {
      arr.push(item.baseDataId)
    })
    deleteApi(arr).then(res => {
      if (res.code === 200) {
        proxy.$modal.msgSuccess(
          '删除成功!'
        )
        getPageList()
      }
    })
  }).catch(() => { })
}
// 启用 / 禁用
function onEnable() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      '请选择要启用的单据'
    )
    return false
  }
  const params = {
    status: 0
  }
  enableOrDisableCodeApi(params)
}
// 禁用
function onDisable() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      `请选择要禁用的单据!`
    )
    return false
  }
  const params = {
    status: 1
  }
  enableOrDisableCodeApi(params)
}
function enableOrDisableCodeApi(params) {
  const obj = {
    idList: []
  }
  selectList.value.forEach(item => {
    obj.idList.push(item.baseDataId)
  })
  enableOrDisableCode({ ...params, ...obj }).then(() => {
    const text = params.status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(
      `${text}成功!`
    )
    getPageList()
  })
}

// 关闭弹窗
function onClosePopup() {
  reset()
  isShow.value = false
}
// 重置表单
function reset() {
  editSupportFormRef.value.resetFields()
  addForm.value = {
    code: undefined,
    status: 0, // 禁用 / 启用
    createTime: undefined,
    createName: undefined,
    cnName: undefined,
    enName: undefined,
    currencySymbol: undefined,
    countryName: undefined,
    baseDataCode: undefined,
    baseDataId: null,
    baseDataType: '',
    airLine: undefined,
    taxRate: undefined,
    sourceName: undefined,
    sourceWay: undefined,
    useGroup: []
  }
}
getModuleList()
</script>

<style lang="scss" scoped>
@import '@/assets/styles/dept.scss';

.app-container {
  background: #fff;
  .nav-box {
    .nav-left {
      padding: 15px 0 0;

      .searech-input {
        padding: 0 10px;
        overflow: hidden;
        border-bottom: 1px solid;
        border-color: rgb(235, 238, 241);

        ::v-depp(.el-input) {
          width: 150px;
          line-height: 28px;

          .el-input__inner {
            line-height: 28px;
            height: 28px;
          }

          .el-input__suffix {
            right: 7px;
          }
        }

        .search-icon {
          cursor: pointer;
          margin: 6px 0 0;
        }
      }

      .list-title {
        display: flex;
        font-weight: 600;
        font-size: 14px;
        align-items: center;
        margin: 0 0;
        padding: 0 0 10px 15px;

        span {
          width: 3px;
          height: 16px;
          margin-right: 10px;
          background: #3481E3;
        }
      }

      .nav-ul {
        padding: 15px 0 0;
        margin: 0 0;
        overflow: hidden;

        li {
          height: 36px;
          line-height: 36px;
          margin-bottom: 0;
          padding-left: 35px;

          &:hover {
            color: #008FF4;
            cursor: pointer;
          }
        }

        .selectedItem {
          color: #fff;

          &:hover {
            color: #fff;
          }
        }
      }
    }
    .nav-right {
      padding: 0 0;
      .el-table{
        margin-top: 0;
      }
      .data-content {
        padding: 15px 0 0 20px;
      }
    }
  }
}

:deep(.el-dialog__body) {
  padding-top: 0!important;
}
:deep(.el-input-group--append) {
  .el-input__inner {
    height: 32px!important;
    float: right;
  }
}
.flex {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
:deep(.el-radio.el-radio--large) {
  height: 0;
}
</style>

