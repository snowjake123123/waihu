<!-- eslint-disable vue/v-on-event-hyphenation -->
<template>
  <div class="app-container">
    <!-- 部门 表格筛选-->
    <div class="nav-box">
      <div class="nav-left">
        <div class="list-title"><span></span>辅助资料</div>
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
        <ActionMenu :data="list" @actionClick="menuClick" />
        <div class="data-content">
          <el-table ref="tableRef" v-loading="isLoading" class="gw-table mt0" :data="pageList" :height="height - 241" row-key="id" @row-click="rowClick" @selection-change="onSelectionCodeChange">
            <el-table-column type="selection" width="55" fixed />
            <el-table-column type="index" label="行号" width="60" fixed>
              <template #default="scope">
                <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
              </template>
            </el-table-column>
            <el-table-column v-for="(item, index) in ColData" :key="index" :prop="item.prop" :label="item.label" :width="item.width" show-overflow-tooltip>
              <template v-if="item.prop == 'status' || item.prop == 'followUpName'" #header>
                <template v-if="item.prop == 'status'">
                  启用状态
                  <!-- <ColumnFilter
                    v-model:selectValue="queryParams.status"
                    :select-list="[{name:'启用', value: 0}, {name:'禁用', value: 1}]"
                    @clear="tableCancel"
                    @confirm="tableconfirm"
                  /> -->
                </template>
                <template v-if="item.prop == 'followUpName' && codeParams.type === 'ContactType'">
                  跟进方式
                </template>
                <!-- <template v-if="item.prop == 'followUpName'"></template> -->
              </template>
              <template v-if="item.prop == 'status'" #default="scope">
                <el-tag :type="scope.row.status == 0 ? 'success' : 'danger'">
                  {{ scope.row.status == 0 ? '启用' : '禁用' }}
                </el-tag>
                <!-- <common-tag
                  :data="[
                    { name: '启用', value: 0, type: 'success' },
                    { name: '禁用', value: 1, type: 'danger' }
                  ]"
                  :value="scope.row.status"
                /> -->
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
      <el-form ref="editSupportFormRef" :model="addForm" label-width="90px" class="gw-form">
        <el-row v-if="codeParams.dictLabel == '客户来源'" :gutter="10">
          <el-col :span="12">
            <el-form-item label="来源渠道：" prop="sourceName" :rules="[{ required: true, trigger: 'blur', message: '请输入来源渠道' }]">
              <!-- <CustomInput v-model="addForm.sourceName" type="chinese-english" maxlength="50" /> -->
              <el-input v-model="addForm.sourceName" maxlength="50" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源方式：" prop="sourceWay" :rules="[{ required: true, trigger: 'blur', message: '请输入来源方式' }]">
              <!-- <CustomInput v-model="addForm.sourceWay" type="chinese-english" maxlength="50" /> -->
              <el-input v-model="addForm.sourceWay" maxlength="50" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="来源类别：" prop="sourceCategory" :rules="[{ required: true, trigger: 'blur', message: '请输入来源类别' }]">
              <!-- <CustomInput v-model="addForm.sourceWay" type="chinese-english" maxlength="50" /> -->
              <el-input v-model="addForm.sourceCategory" maxlength="50" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-else-if="codeParams.dictLabel == '附件类型'" :gutter="10">
          <el-col :span="12">
            <el-form-item label="类型名称：" prop="cnName" :rules="[{ required: true, trigger: 'blur', message: '请输入类型名称' }]">
              <!-- <CustomInput v-model="addForm.cnName" type="chinese-english" maxlength="50" /> -->
              <el-input v-model="addForm.cnName" maxlength="50" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用途分组：" prop="useGroup" :rules="[{ required: true, trigger: 'blur', message: '请选择用途分组' }]">
              <el-select v-model="addForm.useGroup" multiple placeholder="请选择用途分组">
                <el-option
                  v-for="item in useGroupList"
                  :key="item.dictValue"
                  :label="item.dictLabel"
                  :value="item.dictValue">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-else-if="codeParams.dictLabel == '资质分类'" :gutter="10">
          <el-col :span="12">
            <el-form-item label="分类名称：" prop="cnName" :rules="[{ required: true, trigger: 'blur', message: '请输入分类名称' }]">
              <!-- <CustomInput v-model="addForm.cnName" type="chinese-english" maxlength="30" /> -->
              <el-input v-model="addForm.cnName" maxlength="30" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row v-else :gutter="10">
          <el-col v-if="codeParams.dictLabel == '客户标签'" :span="24">
            <el-form-item label="标签名称：" prop="cnName" :rules="[{ required: true, trigger: 'blur', message: '请输入标签名称' }]">
              <!-- <CustomInput v-model="addForm.cnName" type="chinese-name" maxlength="100" placeholder="请输入" /> -->
              <el-input v-model="addForm.cnName" maxlength="100" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
          <template v-else>
            <el-col :span="12">
              <el-form-item label="中文名称：" prop="cnName" :rules="[{ required: true, trigger: 'blur', message: '请输入中文名称' }]">
                <!-- <CustomInput v-model="addForm.cnName" type="chinese-name" maxlength="100" placeholder="请输入" /> -->
                <el-input v-model="addForm.cnName" maxlength="100" placeholder="请输入"></el-input>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="英文名称：">
                <!-- <CustomInput v-model="addForm.enName" type="english-name" maxlength="100" /> -->
                <el-input v-model="addForm.enName" maxlength="100" placeholder="请输入"></el-input>
              </el-form-item>
            </el-col>
          </template>
          <!-- 费用项目 -->
          <template v-if="codeParams.type === 'ExpenseItem'">
            <el-col :span="24">
              <el-form-item label="适用单据：" prop="useGroup">
                <el-select v-model="addForm.useGroup" multiple clearable>
                  <el-option
                    v-for="item in billTypeList"
                    :key="item.billType"
                    :label="item.billName"
                    :value="item.billType">
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
          </template>
          <template v-if="codeParams.type == 'ContactType'">
            <el-col :span="12">
              <el-form-item label="跟进方式：" prop="followUp" :rules="[{ required: true, trigger: 'blur', message: '请选择跟进方式' }]">
                <el-select v-model="addForm.followUp" placeholder="请选择跟进方式">
                  <el-option
                    v-for="item in followUpTypeList"
                    :key="item.dictValue"
                    :label="item.dictLabel"
                    :value="item.dictValue">
                  </el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="代码标识：" prop="contactTypeCode" :rules="[{ required: false, trigger: 'blur', message: '请输入代码标识' }]">
                <el-input v-model="addForm.contactTypeCode" placeholder="请咨询后端后再输入" maxlength="60" :disabled="isAdd ? false : true" />
                <!-- :disabled="isAdd ? false : true" -->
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
    <!-- 共享 弹窗 -->
    <el-dialog v-model="assignIsShow" class="gw-dialog" show-close :width="'800px'" :close-on-click-modal="false">
      <template #header>
        <div class="title"><span></span>共享</div>
      </template>
      <el-form ref="addFormRef" :model="assignForm" label-width="90px">
        <el-form-item label="请选择组织：">
          <el-select v-model="assignForm.orgIds" multiple placeholder="请选择组织">
            <el-option
              v-for="item in orgList"
              :key="item.orgId"
              :label="item.orgName"
              :value="item.orgId">
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="assignClose">取消</el-button>
          <el-button type="primary" :loading="isSubmit" @click="assignSave">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 共享记录 弹窗 -->
    <el-dialog v-model="assignRecordIsShow" class="gw-dialog" show-close :width="'800px'" :close-on-click-modal="false">
      <template #header>
        <div class="title"><span></span>共享纪录</div>
      </template>
      <div class="flex" style="margin-bottom: 10px;">
        <!-- <el-button type="danger" @click="closeFun">取消共享</el-button> -->
        <el-input v-model="assignRecordData.keyword" placeholder="产品属性组、产品属性名称" style="width: 300px;">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="getAssignList()"></el-button>
          </template>
        </el-input>
      </div>
      <el-table :data="assignRecordData.list" style="width: 100%" @selection-change="assignRecordChange">
        <el-table-column type="selection" width="55" />
        <el-table-column type="index" label="行号" width="60" />
        <el-table-column prop="dataNameOne" label="产品属性组"></el-table-column>
        <el-table-column prop="dataNameTwo" label="产品属性名称"></el-table-column>
        <el-table-column prop="orgName" label="共享组织"></el-table-column>
        <el-table-column prop="createName" label="共享人"></el-table-column>
        <el-table-column prop="createTime" label="共享日期"></el-table-column>
      </el-table>
      <pagination
        v-show="pageData.Total > 0"
        v-model:page="pageData.pageNum"
        v-model:limit="pageData.pageSize"
        :total="pageData.Total"
        @pagination="getAssignList"
      />
    </el-dialog>
  </div>
</template>
<script setup name="BaseSupport">
import { Search, Sort } from '@element-plus/icons-vue'
import Sortable from 'sortablejs'
import useSettingsStore from '@/store/modules/settings.js'
import { getCreateUserAndTime } from '@/utils/util.js'
// import { getOrgListAPI } from '@/api/system/dept'
import { setSortApi } from '@/api/base/basic'
import {
  listCode, insertSttachment, updateAttachment, insertSource, updateSource,
  insertcommon, updatecommon, deleteApi, getDetailApi, enableOrDisableCode,
  billTypeApi,
} from '@/api/base/support.js'
// import { addAssignApi, assignListApi } from '@/api/system/assign.js'
import { getDicts } from '@/api/meta/dict/data'
import { ElMessage } from 'element-plus'
import { useWindowSize } from '@vueuse/core'
// import CommonTag from '@/components/CommonTag'
// import ColumnFilter from '@/components/ColumnFilter'
// import CustomInput from '@/components/CustomInput'
import useUserStore from '@/store/modules/user'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const userStore = useUserStore()
const isSubmit = ref(false)
const isLoading = ref(false)
const isShow = ref(false)
const isAdd = ref(false)
const pageList = ref([])
const selectList = ref([])
const list = ref([])
const tableRef = ref()
const moduleList = ref([]) // 模块
const portGroupList = ref([])
const followUpTypeList = ref([])
const theme = computed(() => {
  return useSettingsStore().theme
})
const total = ref(0)
const currentIndex = ref(0)
const isSupperAdmin = ref(userStore.isSupperAdmin || false) // 是否为超级管理员
const billTypeList = ref([])
const actionList = ref([
  {
    name: '新增',
    type: 'add',
    id: 1,
    permission: ['sys:auxiliary:add'],
  },
  {
    name: '修改',
    type: 'update',
    id: 2,
    permission: ['sys:auxiliary:edit'],
  },
  {
    name: '删除',
    type: 'delect',
    id: 3,
    permission: ['sys:auxiliary:delete'],
  },
  {
    name: '操作',
    type: 'set',
    id: 4,
    permission: ['sys:auxiliary:buttons'],
    children: [
      {
        id: 4001,
        name: '启用',
        type: 'enable',
        permission: ['sys:auxiliary:enable'],
      },
      {
        id: 4002,
        name: '禁用',
        type: 'disable',
        permission: ['sys:auxiliary:disabled'],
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
const actionList2 = ref([
  {
    id: 4001,
    name: '启用',
    type: 'enable',
  },
  {
    id: 4002,
    name: '禁用',
    type: 'disable',
  },
])

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 20,
    status: ''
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
    taxRate: undefined,
    sourceName: undefined,
    sourceWay: undefined,
    sourceCategory: undefined,
    useGroup: []
  }
})
const searchData = reactive({
  keyword: ''
})
const { queryParams, codeParams, addForm } = toRefs(data)
const searchForm = ref('sys_auxiliary_type')
const editSupportFormRef = ref()
const useGroupList = ref([])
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
getDicts('sys_attachment_use_group').then(res => {
  useGroupList.value = res.data
})
getDicts('follow_up_type').then(res => {
  followUpTypeList.value = res.data
})
onMounted(() => {
  list.value = actionList.value
  nextTick(() => {
    initDropTable()
  })
})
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
      newArray.forEach((item, index) => {
        sortVos.push({
          id: item.id,
          sort: item.sort
        })
      })
      nextTick(() => {
        setDataSort({ dataType: 1, sortVos })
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
// 设置创建人和时间
function setCreateData() {
  addForm.value.createTime = getCreateUserAndTime().createTime
  addForm.value.createName = getCreateUserAndTime().createName
}
function tableCancel() {
  getPageList()
}
function tableconfirm() {
  getPageList()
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
const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
})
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
    const useGroup = data.useGroup ? data.useGroup.split(',') : []
    data.useGroup = useGroup.map(item => Number(item))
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
  // if (codeParams.value.type === 'ContactType') {
  //   list.value = actionList2.value
  // } else {
  // }
  list.value = actionList.value
  codeParams.value.dictLabel = item.dictLabel
  queryParams.value.status = ''
  searchData.keyword = undefined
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
      prop: 'followUpName',
      label: '跟进方式'
    },
    {
      prop: 'isBuildIn',
      label: '是否系统内置'
    },
    {
      prop: 'status',
      label: '启用状态'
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
  if (codeParams.value.type === 'CustomerSource') { // 客户来源
    ColData.value = [
      {
        prop: 'sourceName',
        label: '来源渠道'
      },
      {
        prop: 'sourceWay',
        label: '来源方式'
      },
      {
        prop: 'sourceCategory',
        label: '来源类别'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置'
      },
      {
        prop: 'status',
        label: '启用状态'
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
  } else if (codeParams.value.type === 'AttachmentType') { // 附件类型
    ColData.value = [
      {
        prop: 'cnName',
        label: '类型名称'
      },
      {
        prop: 'useGroupList',
        label: '用途分组'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置'
      },
      {
        prop: 'status',
        label: '启用状态'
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
  } else if (codeParams.value.type === 'QualificationType') { // 资质分类
    ColData.value = [
      {
        prop: 'cnName',
        label: '分类名称'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置'
      },
      {
        prop: 'status',
        label: '启用状态'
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
  } else if (codeParams.value.type === 'customerTag') {
    ColData.value = [
      {
        prop: 'cnName',
        label: '标签名称'
      },
      {
        prop: 'followUpName',
        label: '跟进方式'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置'
      },
      {
        prop: 'status',
        label: '启用状态'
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
  } else if (codeParams.value.type === 'ExpenseItem') { // 费用项目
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
        prop: 'useGroupList',
        label: '适用单据'
      },
      {
        prop: 'isBuildIn',
        label: '是否系统内置'
      },
      {
        prop: 'status',
        label: '启用状态'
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
function onSubmitData() {
  editSupportFormRef.value.validate(valid => {
    if (valid) {
      const API = getQusetApi()
      // alert(API)
      if (isSubmit.value) return
      isSubmit.value = true

      const params = JSON.parse(JSON.stringify(addForm.value))
      params.auxiliaryType = codeParams.value.type
      params.useGroup = params.useGroup.join(',')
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
function getQusetApi() {
  // insertCurrency, updateCurrency, insertPort, updatePort, insertSource, updatePort, insertTaxRate, updateTaxRate, insertcommon, updatecommon,

  if (codeParams.value.type === 'CustomerSource') { // 客户来源
    if (isAdd.value) {
      return insertSource
    } else {
      return updateSource
    }
  } else if (codeParams.value.type === 'AttachmentType') { // 附件类型
    if (isAdd.value) {
      return insertSttachment
    } else {
      return updateAttachment
    }
  } else { // 通用
    if (isAdd.value) {
      return insertcommon
    } else {
      return updatecommon
    }
  }
}

// 获取单据类型枚举
const getBillType = async() => {
  if (codeParams.value.type !== 'ExpenseItem') return
  await billTypeApi().then(res => {
    billTypeList.value = res.data || []
  })
}

// 新增
function onAdd() {
  isAdd.value = true
  isShow.value = true
  getBillType()
  setCreateData()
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
  getBillType()
  getDetail(selectList.value[0].id)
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
  let isTrue = false
  for (const i in selectList.value) {
    if (selectList.value[i].isBuildIn) {
      isTrue = true
      break
    }
  }
  // 内置资料 不是超级管理员的身份时：不可修改和删除
  // if (!isSupperAdmin.value) {
  //   if (isTrue) {
  //     proxy.$modal.msgWarning(
  //       '内置资料，不可删除！'
  //     )
  //     return false
  //   }
  // }

  proxy.$modal.confirm('您确定要删除选中的数据吗？', '删除提示').then(() => {
    const arr = []
    selectList.value.forEach(item => {
      arr.push(item.id)
    })
    deleteApi(arr).then(res => {
      if (res.code === 200) {
        proxy.$modal.msgSuccess(
          '删除成功!'
        )
        getPageList()
      }
    }).catch(() => {})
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
    obj.idList.push(item.id)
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
    taxRate: undefined,
    sourceName: undefined,
    sourceWay: undefined,
    sourceCategory: undefined,
    useGroup: []
  }
}

getModuleList()

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}

// 共享
const assignIsShow = ref(false)
const assignForm = ref({
  dataIds: [],
  dataType: undefined,
  orgIds: undefined
})
const orgList = ref([])
// getOrgListAPI().then(res => {
//   orgList.value = res.data
// })
function assign() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      `请选择要禁用的单据!`
    )
    return false
  }
  assignIsShow.value = true
}
function assignSave() {
  const params = JSON.parse(JSON.stringify(assignForm.value))
  selectList.value.forEach(item => {
    params.dataIds.push(item.id)
  })
  params.dataType = 'SysAuxiliary' + codeParams.value.type
  addAssignApi(params).then(res => {
    if (res.code === 200) {
      assignIsShow.value = false
      ElMessage({ message: '操作成功', type: 'success' })
      assignForm.value.orgIds = []
    }
  })
}
function assignClose() {
  assignIsShow.value = false
}

// 共享记录
const assignRecordIsShow = ref(false)
const assignRecordSelectList = ref([])
function assignRecordChange(val) {
  assignRecordSelectList.value = val
}
const assignRecordData = reactive({
  list: [],
  orgId: undefined,
  // pageNum: undefined,
  // pageSize: undefined,
  keyword: undefined
})
function assignRecord() {
  // if (selectList.value.length <= 0) {
  //   proxy.$modal.msgWarning(
  //     `请选择要禁用的单据!`
  //   );
  //   return false
  // }
  assignRecordIsShow.value = true
  getAssignList()
}
const pageData = ref({
  pageNum: 1,
  pageSize: 20,
  Total: 0
})
function getAssignList() {
  assignListApi({
    dataType: 'SysAuxiliary' + codeParams.value.type,
    orgId: assignRecordData.orgId,
    keyword: assignRecordData.keyword,
    pageNum: pageData.value.pageNum,
    pageSize: pageData.value.pageSize,
  }).then(res => {
    assignRecordData.list = res.data.records
    pageData.value.Total = res.data.total
  })
}

// 取消共享
// function closeFun() {
//   if (assignRecordSelectList.value.length <= 0) {
//     proxy.$modal.msgWarning(
//       `请选择要取消共享的数据!`
//     );
//     return false
//   }
//   ElMessageBox.confirm('确定取消共享吗？', '提示', {
//     confirmButtonText: '确定',
//     cancelButtonText: '取消',
//     type: 'warning'
//   }).then(() => {
//     const params = {
//       idList: []
//     }
//     assignRecordSelectList.value.forEach(item => {
//       params.idList.push(item.allotId)
//     })
//     closeAssignApi(params.idList).then(res => {
//       if(res.code == 200) {
//         getAssignList();
//         ElMessage({ message: '操作成功', type: 'success' });
//       }
//     })
//   }).catch(() => { })
// }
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

