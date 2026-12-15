<template>
  <div class="app-container content">
    <!-- 部门 表格筛选-->
    <div class="nav-box">
      <div class="nav-left">
        <div class="list-title"><span></span>模块</div>
        <el-scrollbar :height="height - 150">
          <ul ref="contentRef" class="nav-ul">
            <li
              v-for="(item, index) in moduleList"
              :key="item.moduleId"
              class="C404041"
              :class="currentIndex == index ? 'selectedItem' : ''"
              @click="onSelectModule(item, index)"
            >
              {{ item.moduleName }}
            </li>
          </ul>
        </el-scrollbar>
      </div>
      <div class="nav-right">
        <!-- 操作栏 -->
        <ActionMenu :data="actionList" />
        <div class="data-content">
          <div class="search">
            <common-search ref="commonSearchRef" placeholder="单据类型" @search="onSearch" @input-search="onSearchFilter"></common-search>
          </div>
          <el-table
            ref="tableRef"
            v-loading="isLoading"
            :data="pageList"
            :height="height - 290"
            @row-click="rowClick"
            @selection-change="onSelectionCodeChange"
          >
            <el-table-column type="selection" min-width="55" />
            <el-table-column prop="billName" label="单据类型" show-overflow-tooltip>
              <template #header>
                单据类型
                <ColumnFilter
                  v-model:selectValue="codeParams.sysBillIds"
                  :is-checkbox="true"
                  :select-list="billFilterList"
                  @on-change="tableFilter"
                  @on-click="getBillTypeList"
                />
              </template>
              <template #default="scope">
                <span class="C3481E3 pointer" @click="onDetail(scope.row.billId)">{{ scope.row.billName }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="billSegment" label="编码分段" show-overflow-tooltip></el-table-column>
            <el-table-column prop="codePreview" label="预览" show-overflow-tooltip></el-table-column>
            <el-table-column prop="remark" label="备注" min-width="120" show-overflow-tooltip></el-table-column>
          </el-table>
          <pagination
            v-model:page="codeParams.pageNum"
            v-model:limit="codeParams.pageSize"
            :total="total"
            @pagination="getPageList"
          />
        </div>
      </div>
    </div>
    <!-- 编辑编码规则 -->
    <el-dialog
      v-model="editShow"
      width="700px"
      class="gw-dialog"
      :close-on-click-modal="false"
      @close="cancelEdit"
    >
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}编码规则</div>
      </template>
      <el-scrollbar :max-height="height - 300">
        <el-form
          ref="editFormRef"
          :model="editForm"
          class="edit-form"
          :rules="editRules"
          label-position="top"
        >
          <el-form-item label="单据类型" prop="sysBillId">
            <el-select v-model="editForm.sysBillId" filterable :disabled="isAdd ? false : true" clearable @change="onChangeBill">
              <el-option
                v-for="(item, index) in billAllList"
                :key="item.id + index"
                :label="item.billName"
                :value="item.id"
                :disabled="!item.isBindEnabled"
              >
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="备注" prop="remark">
            <el-input v-model="editForm.remark" type="textarea" :rows="2" resize="none" :autosize="{ minRows: 2 }" placeholder="请输入" show-word-limit maxlength="100" />
          </el-form-item>
          <el-form-item label="配置" prop="segmentList" class="code-config" :show-message="false" required style="margin-bottom: 0;">
            <template v-for="(item, index) in editForm.segmentList" :key="index">
              <el-row class="mt10" :gutter="10" style="width: 100%;">
                <el-col :span="2" class="list-idx">段{{ index + 1 }}：</el-col>
                <el-col :span="7">
                  <!-- 分段类型 -->
                  <el-select v-model="item.segmentType" @change="segmentTypeChange($event, item)">
                    <el-option
                      v-for="itm in segmentTypeOptions"
                      :key="itm.value"
                      :label="itm.label"
                      :value="itm.value"
                      :disabled="segmentTypeComputed(itm)"
                    >
                    </el-option>
                  </el-select>
                  <!-- 分段分隔符 -->
                  <el-select
                    v-if="index !== editForm.segmentList.length - 1"
                    v-model="item.segmentSeparator"
                    class="mt5"
                    style="width: 100px;"
                  >
                    <el-option
                      v-for="itm in seperateOptions"
                      :key="itm.value"
                      :label="itm.label"
                      :value="itm.value"
                    >
                    </el-option>
                  </el-select>
                </el-col>
                <el-col :span="14">
                  <!-- 固定值 -->
                  <el-input
                    v-if="item.segmentType === 1"
                    v-model="item.segmentValue"
                    type="code-rule"
                    placeholder="2~6位数字与字母，大小写不敏感"
                    maxlength="6"
                    oninput="value=value.replace(/[^a-zA-Z\s\d]/g,'')"
                  />
                  <!-- 日期 -->
                  <el-select
                    v-else-if="item.segmentType === 2"
                    v-model="item.segmentValue"
                    @change="dateLevelChange($event, item)"
                  >
                    <el-option
                      v-for="itm in dateLevelOptions"
                      :key="itm.value"
                      :label="itm.label"
                      :value="itm.value"
                    >
                    </el-option>
                  </el-select>
                  <!-- 流水号 -->
                  <el-row v-else-if="item.segmentType === 3" :gutter="10">
                    <el-col :span="12">
                      <el-select v-model="item.resetCycle">
                        <el-option
                          v-for="itm in resetCycleOptions"
                          :key="itm.value"
                          :label="itm.label"
                          :value="itm.value"
                        >
                        </el-option>
                      </el-select>
                    </el-col>
                    <el-col :span="12">
                      <el-select v-model="item.segmentValue">
                        <el-option
                          v-for="itm in flowLengthOptions"
                          :key="itm.value"
                          :label="itm.label"
                          :value="itm.value"
                        >
                        </el-option>
                      </el-select>
                    </el-col>
                  </el-row>
                  <!-- 时间指纹 -->
                  <el-tooltip v-else-if="item.segmentType === 4" content="适用场景：订单/敏感业务，防暴露，可避免反推出时间，精确到分钟级；示例：2025-06-03 16:34 -> 07YL2A" placement="top">
                    <svg-icon icon-class="question" class="svg" />
                  </el-tooltip>
                  <!-- 业务熵值 -->
                  <el-tooltip v-else-if="item.segmentType === 5" content="适用场景：订单/敏感业务，保护业务流水量隐私；示例：Y8DGC7" placement="top">
                    <svg-icon icon-class="question" class="svg" />
                  </el-tooltip>
                </el-col>
                <el-col :span="1">
                  <el-icon v-if="index > 1" class="pointer" @click="deleteSegment(index)"><Delete /></el-icon>
                </el-col>
              </el-row>
            </template>
            <el-button v-if="editForm.segmentList.length < 5" class="reset-search-btn add-btn" @click="addSegment">添加段</el-button>
          </el-form-item>
          <el-form-item label="预览" style="margin-bottom: 5px;">
            <div class="preview">
              <div class="itm">编码：{{ previewStr }}</div>
              <div class="itm">编码长度：{{ previewStr.replace(/(\-|\.|\:)/g, '').length || 0 }}，总长度：{{ previewStr.length || 0 }}</div>
            </div>
          </el-form-item>
          <el-form-item style="margin-bottom: 0;">
            <div class="err-tip">{{ errorTipStr || '' }}</div>
          </el-form-item>
        </el-form>
      </el-scrollbar>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelEdit">取消</el-button>
          <el-button type="primary" :loading="isSubmit" @click="saveEdit">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="BusinessCode">
import {
  listCode,
  addCode,
  updateCode,
  delCode,
  getCodeDeatil,
  queryBillTreeToCode,
  getCodeRuleWithUseFlag,
} from '@/api/base/code'
import CommonSearch from '@/components/CommonSearch'
import ActionMenu from '@/components/ActionMenu'
import { useWindowSize } from '@vueuse/core'
import { Delete } from '@element-plus/icons-vue'
import dayjs from 'dayjs'
import ColumnFilter from '@/components/ColumnFilter'
import { deepClone } from '@/utils/util'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const actionList = [
  {
    name: '新增',
    type: 'add',
    id: 1,
    permission: ['sys:code:add'],
    click: () => {
      addNewCode()
    }
  },
  {
    name: '修改',
    type: 'update',
    id: 2,
    permission: ['sys:code:edit'],
    click: () => {
      onUpdate()
    }
  },
  {
    name: '删除',
    type: 'delect',
    id: 3,
    permission: ['sys:code:delete'],
    click: () => {
      onDelect()
    }
  },
]
const contentRef = ref()
const isSubmit = ref(false)
const isLoading = ref(false)
const commonSearchRef = ref()
const isAdd = ref(false)
const pageList = ref([])
const selectList = ref([])
const moduleList = ref([]) // 模块
const moduleId = ref('') // 模块id
const billAllList = ref([]) // 所有单据
const billFilterList = ref([])
// 行单击事件
const tableRef = ref()
const total = ref(0)
const currentIndex = ref(0)
const codeParams = ref({
  keyword: '',
  moduleId: '',
  pageNum: 1,
  pageSize: 20,
  sysBillIds: [],
})
// 新增/修改编码规则
const editShow = ref(false)
const editForm = ref({
  segmentList: [],
})
const editFormRef = ref()
const previewStr = computed(() => {
  const list = editForm.value.segmentList
  let str = ''
  list.forEach((item, index) => {
    if (item.segmentType === 1) { // 固定值
      str += (item.segmentValue || '')
    } else if (item.segmentType === 2) { // 日期
      const year = dayjs().format('YY')
      const yyyy = dayjs().format('YYYY')
      if (item.segmentValue === 'yy') {
        str += year
      } else if (item.segmentValue === 'yyQ') {
        str += `${year}Q1`
      } else if (item.segmentValue === 'yyMM') {
        str += `${year}01`
      } else if (item.segmentValue === 'yyW') {
        str += `${year}01`
      } else if (item.segmentValue === 'yyMMdd') {
        str += `${year}0101`
      } else if (item.segmentValue === 'D') {
        str += dayjs(`${yyyy}-01-01`).diff('2000-01-01', 'd')
      }
    } else if (item.segmentType === 3) { // 流水号
      const val = parseInt(item.segmentValue)
      str += '0'.repeat(val - 1) + '1'
    } else if (item.segmentType === 4) { // 时间指纹
      str += '07YL2A'
    } else if (item.segmentType === 5) { // 业务熵值
      str += 'Y8DGC7'
    }
    if (index < list.length - 1) {
      str += item.segmentSeparator
    }
  })
  return str
})
const errorTipStr = ref('')
// 规则类型枚举
const segmentTypeOptions = ref([
  {
    label: '固定值',
    value: 1,
  },
  {
    label: '日期',
    value: 2,
  },
  {
    label: '流水号',
    value: 3,
  },
  {
    label: '时间指纹',
    value: 4,
  },
  {
    label: '业务熵值',
    value: 5,
  },
])
// 分段分隔符枚举
const seperateOptions = ref([
  {
    label: '无',
    value: '',
  },
  {
    label: '-',
    value: '-',
  },
  {
    label: '.',
    value: '.',
  },
  {
    label: ':',
    value: ':',
  },
])
// 日期级别枚举
const dateLevelOptions = ref([
  {
    value: 'yy',
    label: '年（yy）',
    level: 5,
  },
  {
    value: 'yyQ',
    label: '年季（yyQN）',
    level: 4,
  },
  {
    value: 'yyMM',
    label: '年月（yyMM）',
    level: 3,
  },
  {
    value: 'yyW',
    label: '年周（yyWW）',
    level: 2,
  },
  {
    value: 'yyMMdd',
    label: '年月日（yyMMdd）',
    level: 1,
  },
  {
    value: 'D',
    label: '日数（D，以2000年1月1日为基准）',
    level: 1,
  },
])
// 重置周期枚举
const resetCycleOptions = ref([
  {
    value: 1,
    label: '每日重置',
  },
  {
    value: 2,
    label: '每周重置',
  },
  {
    value: 3,
    label: '每月重置',
  },
  {
    value: 4,
    label: '每季重置',
  },
  {
    value: 5,
    label: '每年重置',
  },
  {
    value: 6,
    label: '不重置',
  },
])
// 流水号位数枚举
const flowLengthOptions = ref([
  {
    value: '3',
    label: '3位',
  },
  {
    value: '4',
    label: '4位',
  },
  {
    value: '5',
    label: '5位',
  },
  {
    value: '6',
    label: '6位',
  },
  {
    value: '7',
    label: '7位',
  },
  {
    value: '8',
    label: '8位',
  },
])
const editRules = {
  sysBillId: [{ required: true, trigger: 'change', message: '请选择单据类型' }],
}
const segmentTypeComputed = computed(() => {
  return function(item) {
    const obj = editForm.value.segmentList.find(i => i.segmentType === item.value)
    return obj && (item.value === 4 || item.value === 5)
  }
})

onMounted(() => {
  getModuleList()
})

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}

// 根据模块获取单据
function getBillData() {
  const p = {
    moduleId: moduleId.value
  }
  getCodeRuleWithUseFlag(p).then(res => {
    billAllList.value = res.data
  }).catch(() => {})
}

// 获取分页数据
function getPageList() {
  isLoading.value = true
  listCode(codeParams.value).then(res => {
    isLoading.value = false
    const list = res.data.records || []
    list.forEach(item => {
      const arr = item.segmentList || []
      let billSegment = ''
      arr.forEach(it => {
        const label = segmentTypeOptions.value.find(i => i.value === it.segmentType)?.label
        billSegment += `${label}${it.segmentSeparator}`
      })
      item.billSegment = billSegment
    })
    pageList.value = list
    total.value = res.data.total
  }).catch(err => {
    isLoading.value = false
    console.log(err)
  })
}

// 查询单据类型下拉列表
const getBillTypeList = () => {
  getCodeRuleWithUseFlag({ moduleId: moduleId.value }).then(res => {
    const data = res.data || []
    const array = [{ name: '全部', value: 'all' }]
    data.forEach(item => {
      array.push({
        name: item.billName,
        value: item.id
      })
    })
    billFilterList.value = array
  }).catch(() => {})
}

// 下拉筛选
const tableFilter = () => {
  codeParams.value.pageNum = 1
  getPageList()
}

// 获取模块list
function getModuleList() {
  queryBillTreeToCode().then(res => {
    const { data = [] } = res
    moduleList.value = data
    if (moduleList.value.length > 0) {
      moduleId.value = moduleList.value[0].moduleId
      codeParams.value.moduleId = moduleId.value
      getPageList()
      getBillTypeList()
    }
  })
}

// 获取详情
function getDetail(billId) {
  getCodeDeatil(billId).then(res => {
    const data = res.data || {}
    // 转化日期类型的日期级别，后端返回的值为：1-日数 2-年月日 3-年周 4-年月 5-年季 6-年
    data.segmentList?.forEach(item => {
      if (item.segmentType === 2 && item.segmentValue !== 'D') {
        item.segmentLevel = item.segmentLevel - 1
      }
    })
    editForm.value = data
    delete editForm.value.updateBy
    delete editForm.value.updateTime
    delete editForm.value.createName
    delete editForm.value.createTime
    delete editForm.value.orgId
    delete editForm.value.tenantId
  })
}

// 重置查询条件
// function onReset() {
//   codeParams.value.pageNum = 1
//   codeParams.value.pageSize = 20
//   codeParams.value.keyword = ''
//   getPageList()
// }

// 搜索
function onSearch(value) {
  codeParams.value.keyword = value
  codeParams.value.pageNum = 1
  getPageList()
}

function onSearchFilter(value) {
  if (!value) {
    codeParams.value.keyword = ''
    onSearch()
  }
}

// 列表多选
function onSelectionCodeChange(val) {
  selectList.value = val
}

// 选择模块
function onSelectModule(item, index) {
  currentIndex.value = index
  moduleId.value = item.moduleId
  codeParams.value.moduleId = item.moduleId
  codeParams.value.sysBillIds = []
  codeParams.value.keyword = ''
  codeParams.value.pageNum = 1
  commonSearchRef.value.searchValue = ''
  getBillTypeList()
  getPageList()
}

// 查看详情
function onDetail(billId) {
  isAdd.value = false
  editShow.value = true
  editForm.value.billId = billId
  getBillData()
  getDetail(billId)
}


// 修改
function onUpdate() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning('请选择要修改的单据！')
    return false
  }
  if (selectList.value.length > 1) {
    proxy.$modal.msgWarning('只能选择一条单据！')
    return false
  }
  getBillData()
  getDetail(selectList.value[0].billId)
  isAdd.value = false
  editShow.value = true
}

// 删除
function onDelect() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning('请选择要删除的单据！')
    return false
  }
  proxy.$modal.confirm('您确定要删除选中的单据吗？').then(() => {
    const arr = selectList.value.map(i => i.billId)
    delCode(arr).then(() => {
      proxy.$modal.msgSuccess('删除成功!')
      getPageList()
    }).catch(() => {})
  }).catch(() => { })
}

/** **********************************编码规则编辑******************************** */

// 新增编码规则
const addNewCode = () => {
  getBillData()
  editShow.value = true
  isAdd.value = true
  editForm.value.moduleId = moduleId.value
  editForm.value.segmentList = [
    {
      segmentType: 1,
      segmentSeparator: '-',
    },
    {
      segmentType: 2,
      segmentSeparator: '-',
      segmentValue: 'yyMM',
      segmentLevel: 3,
    },
    {
      segmentType: 3,
      segmentSeparator: '-',
      segmentValue: '4',
      resetCycle: 3,
    }
  ]
}

// 单据类型变更
function onChangeBill(val) {
  const obj = billAllList.value.find(item => item.id === val)
  if (obj) {
    editForm.value.billName = obj.billName
  }
}

// 添加分段
const addSegment = () => {
  editForm.value.segmentList.push({
    segmentSeparator: '-',
  })
}

// 删除分段
const deleteSegment = (index) => {
  editForm.value.segmentList.splice(index, 1)
}

// 分段类型变更
const segmentTypeChange = (val, item) => {
  item.segmentValue = ''
  item.segmentLevel = ''
  item.resetCycle = ''
  if (!item.segmentSeparator) {
    item.segmentSeparator = '-'
  }
  if (val === 2) {
    item.segmentValue = 'yyMM'
    item.segmentLevel = 3
  } else if (val === 3) {
    item.segmentValue = '4'
    item.resetCycle = 3
  }
}

// 日期级别变更
const dateLevelChange = (val, item) => {
  const obj = dateLevelOptions.value.find(i => i.value === val)
  item.segmentLevel = obj.level
}

// 校验规则配置
const validateConfig = () => {
  /**
  * 规则：
  * 1. 同一个编码中，不可重复选择同级别的日期
  * 2. 同一个编码中，不可重复选择同位数同周期的流水号
  * 3. 流水号的周期级别必须≥日期级别
  * 4. 时间指纹/业务熵值不可重复选择
  * 5. 编码中必须包含 流水号 与 业务熵值的其中一个
  * 6. 固定值为2~6位
  */
  const list = editForm.value.segmentList
  let msg = ''
  let dateVal = ''
  let cycleStr = ''
  let typeFlag = false
  list.forEach((item, index) => {
    if (item.segmentType === 1) { // 固定值
      if (!msg && (!item.segmentValue || item.segmentValue.trim().length === 0)) {
        msg = `分段${index + 1}值不可为空，请输入！`
      } else if (!msg && item.segmentValue.trim().length < 2) {
        msg = `分段${index + 1}值长度不能小于2位！`
      }
    } else if (item.segmentType === 2) { // 日期
      if (!msg && dateVal === item.segmentValue) {
        msg = `分段${index + 1}日期级别与其它分段重复，请重新选择！`
      } else {
        dateVal = item.segmentValue
      }
    } else if (item.segmentType === 3) { // 流水号
      typeFlag = true
      if (!msg && !item.resetCycle) {
        msg = `分段${index + 1}重置周期不可为空，请选择！`
        return
      }
      if (!msg && !item.segmentValue) {
        msg = `分段${index + 1}位数不可为空，请选择！`
        return
      }
      if (!msg && cycleStr === `${item.resetCycle}${item.segmentValue}`) {
        msg = `分段${index + 1}重置周期和位数与其它分段重复，请重新选择！`
      } else {
        cycleStr = `${item.resetCycle}${item.segmentValue}`
      }
      const arr = list.filter(i => i.segmentType === 2)
      const sortArr = arr.sort((a, b) => {
        return b.segmentLevel - a.segmentLevel
      })
      const maxObj = sortArr[0]
      if (!msg && maxObj && maxObj.segmentLevel > item.resetCycle) {
        const arr1 = resetCycleOptions.value.filter(i => i.value >= maxObj.segmentLevel).map(i => i.label)
        msg = `分段${index + 1}重置周期仅可选择${arr1.join('、')}，请重新选择！`
      }
    } else if (item.segmentType === 5) { // 业务熵值
      typeFlag = true
    }
  })
  if (!typeFlag) {
    msg = '编码中必须包含流水号或业务熵值！'
  }
  const array = list.filter(i => i.segmentType === 3 && i.resetCycle === 6)
  if (array.length === 0) {
    const arr = list.filter(i => [2, 4, 5].includes(i.segmentType))
    if (arr.length === 0) {
      const obj = list.find(i => i.segmentType === 3 && i.resetCycle !== 6)
      if (!msg && obj) {
        msg = '固定值+流水号组合，重置周期必须为不重置'
      }
    }
  }

  return msg
}

// 处理入参
const handleParams = () => {
  const params = deepClone(editForm.value)
  params.segmentList.forEach((item, index) => {
    item.segmentOrder = index + 1
    if (item.segmentType === 1 && item.segmentValue) {
      item.segmentValue = item.segmentValue.trim()
    }
    if (index === editForm.value.segmentList.length - 1) {
      item.segmentSeparator = ''
    }
    // 转化日期类型的日期级别，后端需要的值为：1-日数 2-年月日 3-年周 4-年月 5-年季 6-年
    if (item.segmentType === 2 && item.segmentValue !== 'D') {
      item.segmentLevel = item.segmentLevel + 1
    }
  })

  return params
}

// 取消编辑
const cancelEdit = () => {
  isAdd.value = false
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value.billId = ''
  errorTipStr.value = ''
}

// 保存编辑
const saveEdit = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      const msg = validateConfig()
      if (msg) {
        errorTipStr.value = '检测到您配置的编码可能不合理，存在较高重复率，请检查！'
        return
      } else {
        errorTipStr.value = ''
      }
      editForm.value.codePreview = previewStr.value
      const params = handleParams()
      if (isSubmit.value) return
      isSubmit.value = true
      if (isAdd.value) {
        addCode(params).then(() => {
          isSubmit.value = false
          proxy.$modal.msgSuccess(`新增成功!`)
          cancelEdit()
          getPageList()
        }).catch(() => {
          isSubmit.value = false
        })
      } else {
        updateCode(params).then(() => {
          isSubmit.value = false
          proxy.$modal.msgSuccess(`修改成功!`)
          cancelEdit()
          getPageList()
        }).catch(() => {
          isSubmit.value = false
        })
      }
    }
  })
}

</script>

<style lang="scss" scoped>
  @import '@/assets/styles/dept.scss';
  .app-container {
    background-color: #fff;
    .nav-box {
      .nav-left{
        padding: 15px 0 0;
        .searech-input{
          padding: 0 10px;
          overflow: hidden;
          border-bottom: 1px solid;
          border-color: rgb(235, 238, 241);
          ::v-depp(.el-input){
            width: 150px;
            line-height: 28px;
            .el-input__inner{
              line-height: 28px;
              height: 28px;
            }
            .el-input__suffix{
              right: 7px;
            }
          }
          .search-icon{
            cursor: pointer;
            margin: 6px 0 0;
          }
        }

        .list-title{
            display: flex;
            font-weight: 600;
            font-size: 12px;
            align-items: center;
            margin: 0 0;
            padding: 0 0 10px 15px;
            span{
              width: 3px;
              height: 16px;
              margin-right: 10px;
              background: var(--el-color-primary);
            }
          }
        .nav-ul{
          padding: 15px 0 0;
          margin: 0 0;
          overflow: hidden;
          font-weight: 700;
          li{
            height: 36px;
            line-height: 36px;
            margin-bottom: 0;
            padding-left: 35px;
            &:hover{
              color: var(--el-color-primary);
              cursor: pointer;
            }
          }
          .selectedItem {
            color: var(--el-color-primary);
            background-color: var(--el-color-primary-light-8);
            border-right: 3px solid var(--el-color-primary);
          }
        }
      }
      .nav-right{
        padding: 0 0;
        .data-content{
          padding: 10px 0 0 20px;
        }
      }
    }
  }
  .content{
    :deep(.el-table) {
      margin: 0!important;
    }
  }

  .edit-form {
    :deep(.el-form-item__content) {
      padding-left: 20px;
      .el-form-item__error {
        padding-left: 20px;
      }
    }

    :deep(.code-config.is-error) {
      .el-input__inner {
        border: none !important;
      }
    }

    .list-idx {
      text-align: right;
    }

    .add-btn {
      margin: 15px 0 10px 0;
      margin-left: 0;
      border-style: dashed;
    }

    .preview {
      width: 100%;
      display: flex;
      align-items: center;
      .itm {
        width: 50%;
      }
    }

    .svg {
      font-size: 12px;
      outline: none;
      &:hover {
        color: var(--el-color-primary);
      }
    }

    .err-tip {
      color: var(--el-color-danger);
      font-size: 12px;
      line-height: 18px;
      height: 18px;
    }
  }

  :deep(.el-dialog__body) {
    padding-top: 0!important;
  }
</style>
