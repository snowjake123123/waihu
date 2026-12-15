<!-- eslint-disable vue/v-on-event-hyphenation -->
<template>
  <div class="app-container mt10">
    <!-- 部门 表格筛选-->
    <div class="nav-box">
      <div class="nav-left">
        <div class="list-title"><span></span>模块</div>
        <el-scrollbar :height="height - 160">
          <ul class="nav-ul">
            <li v-for="(item, index) in moduleList" :key="item.moduleId" class="C404041" :class="currentIndex == index ? 'B3481E3' : ''" @click="onSelectModule(item, index)">
              {{ item.moduleName }}
            </li>
          </ul>
        </el-scrollbar>
      </div>
      <div class="nav-right">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionList" @actionClick="menuClick" />
        <div class="data-content">
          <div class="search">
            <el-input
              v-model="codeParams.keyword"
              placeholder="输入查询条件"
              class="input-with-search"
              style="width:560px"
              @input="onSearchFilter()"
            >
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="onSearch()"></el-button>
              </template>
            </el-input>
            <!-- <el-button class="reset-search-btn" @click="onReset()">重置</el-button> -->
          </div>
          <el-table
            ref="tableRef"
            v-loading="isLoading"
            :data="pageList.list"
            :height="height - 295"
            @row-click="rowClick"
            @selection-change="onSelectionCodeChange">
            <el-table-column type="selection" width="55" />
            <el-table-column prop="billName" label="单据名称">
              <template #default="scope">
                <span class="C3481E3 pointer" @click="onDetail(scope.row.billId)">{{ scope.row.billName }}</span>
                <!-- <LinkJump permission="admin:codeRule:edit" :text="scope.row.billName" @LinkClick="onDetail(scope.row.billId)" /> -->
              </template>
            </el-table-column>
            <el-table-column prop="billSegment" label="编码分段"></el-table-column>
            <el-table-column prop="billSeparator" label="分隔符">
              <template #default="scope">
                {{ scope.row.billSeparator ? scope.row.billSeparator : '无' }}
              </template>
            </el-table-column>
            <el-table-column prop="codePreview" label="编码规则预览"></el-table-column>
            <!-- <el-table-column prop="codeStatus" label="状态">
                  <template #default="scope">
                    <el-tag :type="scope.row.codeStatus == 0 ? '' : 'danger'">{{ scope.row.codeStatus == 0 ? '启用' : '禁用' }}</el-tag>
                  </template>
                </el-table-column> -->
            <el-table-column prop="remark" label="备注" show-overflow-tooltip></el-table-column>
          </el-table>
          <pagination
            v-show="total > 0"
            v-model:page="codeParams.pageNum"
            v-model:limit="codeParams.pageSize"
            :total="total"
            @pagination="getPageList"
          />
        </div>
      </div>
    </div>
    <!-- add  /  update -->
    <el-dialog
      v-model="isShow"
      class="gw-dialog"
      :width="'1120px'"
      :close-on-click-modal="false"
    >
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}编码规则</div>
      </template>
      <el-form
        ref="addFormRef"
        :model="addForm"
        :rules="rules"
        label-width="86px"
        class="gw-form"
      >
        <el-row :gutter="35">
          <el-col :span="8">
            <el-form-item label="单据名称：" prop="sysBillId">
              <!-- <el-input v-model.trim="addForm.billName" :disabled="isAdd ? false : true" /> -->
              <el-select v-model="addForm.sysBillId" filterable :disabled="isAdd ? false : true" @change="onChangeBill">
                <el-option
                  v-for="(item, index) in billAllList"
                  :key="item.id + index"
                  :label="item.billName"
                  :value="item.id"
                  :disabled="setDisable(item.isBindEnabled)">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="编码分段：" prop="billSegment">
              <el-select v-model="addForm.billSegment" placeholder="请选择" class="gw-select-set-icon" style="width:100%;margin-right:0" disabled @change="onChangeSection(1)">
                <el-option
                  v-for="item in sys_code_section"
                  :key="item.value"
                  :label="item.label"
                  :value="item.value">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="分割符：" prop="billSeparator">
              <el-select v-model="addForm.billSeparator" placeholder="请选择" class="gw-select-set-icon" disabled @change="onChangeSection(2)">
                <!-- <el-option key="1" :label="'无'" :value="'无'"></el-option> -->
                <el-option
                  v-for="item in sys_code_separator"
                  :key="item.value"
                  :label="item.label"
                  :value="item.label">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="24">
            <el-form-item label="备注：" prop="remark">
              <el-input v-model.trim="addForm.remark" type="textarea" maxlength="100" :rows="2" resize="none" :autosize="{ minRows: 2 }" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row class="code-tip C404041"><span class="C3481E3">编码规则预览：</span>
          <template v-if="!addForm.codePreview">
            CP_DDCC-YYMMDD-0000
          </template>
          <template v-else>
            {{ addForm.codePreview }}
          </template>
        </el-row>
        <el-row>
          <el-col v-for="(item, index) in initData" :key="item.id" class="code_box" :span="24 / initData.length">
            <div class="code_header C404041">
              <strong>
                编码<template v-if="index == 0">一</template>
                <template v-else-if="index == 1">二</template>
                <template v-else-if="index == 2">三</template>
                <!-- <template v-else>四</template>段 -->
              </strong>
              <el-select v-model="item.codeValue" clearable @change="onChangeCode($event, item)">
                <el-option
                  v-for="item2 in item.codeOptions"
                  :key="item2.id"
                  :label="item2.label"
                  :value="item2.id"
                  :disabled="computedDisabled(item2.id)">
                </el-option>
              </el-select>
            </div>
            <div class="code_c">
              <div class="item_select C404041">
                <span :style="item.codeValue == 1 ? 'margin-left:16px' : 'margin-left:27px'">
                  {{ item.codeValue == 1 ? '设置值' : item.codeValue == 2 ? '日期' : '长度' }}：
                </span>
                <el-form-item v-if="item.codeValue == 1" :class=" item.errorTip ? 'is-error' : ''">
                  <!-- <CustomInput v-model="item.setValue" type="usual" placeholder="请输入" maxlength="10" @blur="onCheckInput(item)" @change="onChange(item)" /> -->
                  <el-input v-model="item.setValue" placeholder="请输入英文字母" onkeyup="this.value=this.value.replace(/[^a-zA-Z]/g,'')" maxlength="10" @blur="item.setValue = $event.target.value;onCheckInput(item)" @change="onChange(item)"></el-input>
                  <div v-if="item.errorTip" class="el-form-item__error">{{ item.errorTip }}</div>
                </el-form-item>
                <el-form-item v-else-if="item.codeValue == 2" :class=" item.errorTip ? 'is-error' : ''">
                  <el-select v-model="item.dateValue" @change="onChange(item.dateValue)">
                    <el-option
                      v-for="item2 in item.date"
                      :key="item2.id"
                      :label="item2.label"
                      :value="item2.label">
                    </el-option>
                  </el-select>
                  <div v-if="item.errorTip" class="el-form-item__error">{{ item.errorTip }}</div>
                </el-form-item>
                <el-form-item v-else :class=" item.errorTip ? 'is-error' : ''">
                  <!-- <CustomInput v-model="item.lengthValue" type="number" placeholder="请输入3~8之间的数字" maxlength="1" @blur="onCheckInput(item)" @change="onChange(item)" /> -->
                  <el-input v-model="item.lengthValue" placeholder="请输入3~8之间的数字" maxlength="1" @blur="onCheckInput(item)" @change="onChange(item)"></el-input>
                  <div v-if="item.errorTip" class="el-form-item__error">{{ item.errorTip }}</div>
                </el-form-item>
              </div>
              <!-- <div class="item_radio C404041" v-if="item.codeValue != 3">
                    重新开始流水号：
                    <el-radio-group v-model="item.isReset">
                      <el-radio :label="0">是</el-radio>
                      <el-radio :label="1">否</el-radio>
                    </el-radio-group>
                  </div> -->
            </div>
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
<script setup>
import { Search } from '@element-plus/icons-vue'
import { listCode, addCode, updateCode, delCode, getCodeDeatil, enableOrDisableCode, queryBillTreeToCode, getCodeRuleWithUseFlag } from '@/api/base/code'
import { useWindowSize } from '@vueuse/core'
// 获取all单据
import { getFirstBillList } from '@/api/meta/bill'
// import LinkJump from '@/components/LinkJump'
// import CustomInput from '@/components/CustomInput'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const { sys_code_section, sys_code_separator } = proxy.useDict('sys_code_section', 'sys_code_separator')
const actionList = [
  {
    name: '新增',
    type: 'add',
    id: 1,
    permission: ['sys:code:add'],
  },
  {
    name: '修改',
    type: 'update',
    id: 2,
    permission: ['sys:code:edit'],
  },
  {
    name: '删除',
    type: 'delect',
    id: 3,
    permission: ['sys:code:delete'],
  }
]
const isSubmit = ref(false)
const isLoading = ref(false)
const isShow = ref(false)
const isAdd = ref(false)
const pageList = ref({})
const selectList = ref([])
const initData = ref([])
const tableRef = ref()
const moduleList = ref([]) // 模块
const moduleId = ref('') // 模块id
const billAllList = ref([]) // 所有单据

const computedDisabled = computed(() => {
  return (id) => {
    const arr = []
    initData.value.forEach(item => {
      arr.push(item.codeValue)
    })
    return arr.includes(id)
  }
})
const total = ref(0)
const currentIndex = ref(0)
const data = reactive({
  codeParams: {
    keyword: '',
    moduleId: '',
    pageNum: 1,
    pageSize: 20,
  },
  addForm: {
    sysBillId: '', // 单据id
    billId: '',
    billName: '',
    'codePreview': '', // 编码规则预览值
    'remark': '', // 备注
    'billSegment': 3, // 编码几段
    'billSeparator': '-', // 编码分割符号
    // "sectionOneReset": 0,// 1段 是否重置流水号
    'partOne': '', //
    'partOneValue': '', //
    // "sectionTwoReset": 0,//2段 是否重置流水号
    'partTwo': '', //
    'partTwoValue': '', //
    // "sectionThreeReset": 0,//3段 是否重置流水号
    'partThird': '', //
    'partThirdValue': '', //
    // "sectionFourReset": 0, //4段是否重置流水号
    'partFour': '', // 4段 编码几段类型
    'partFourValue': '', // 4段 值
  }
})
const searchData = reactive({
  id: 1,
  filter: 1,
  text: ''
})
const searchForm = reactive({
  moduleName: ''
})
const { codeParams, addForm } = toRefs(data)
const rules = {
  sysBillId: [
    { required: true, trigger: 'change', message: '请选择单据名称' },
  ],
}
// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    onAdd()
  } else if (id === 2) { // 修改
    onUpdate()
  } else if (id === 3) { // 删除
    onDelect()
  }
}
// 根据模块获取单据
function getBillData() {
  const p = {
    moduleId: moduleId.value
  }
  // getFirstBillList(p).then(res => {
  //   billAllList.value = res.data
  //   console.log(res.data, 78999)
  // })
  getCodeRuleWithUseFlag(p).then(res => {
    billAllList.value = res.data
  }).catch(() => {})
}

// 初始编码字段
function initList() {
  initData.value = []
  for (let i = 0; i < addForm.value.billSegment; i++) {
    initData.value.push({
      id: i,
      codeOptions: [{
        label: '常量',
        id: 1
      }, {
        label: '日期',
        id: 2
      },
      {
        label: '流水号',
        id: 3
      }
      ],
      date: [{
        id: 4,
        label: 'YY'
      }, {
        id: 5,
        label: 'YYMM'
      }, {
        id: 6,
        label: 'YYMMDD'
      }],
      errorTip: '', // 错误提示
      setValue: '', // 设置值
      codeValue: i + 1, // 选择编码几段的值
      dateValue: 'YY', // 日期值
      lengthValue: '', // 长度
      isReset: 0, // 重置流水号 0 是  1 否
    })
  }
}
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 获取分页数据
function getPageList() {
  isLoading.value = true
  listCode(codeParams.value).then(res => {
    isLoading.value = false
    pageList.value = res.data
    total.value = res.data.total
  }).catch(err => {
    isLoading.value = false
    console.log(err)
  })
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
    }
  })
}
// // 设置禁用数据
function setDisable(val) {
  return !val
}
const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
})
// 获取详情
function getDetail(billId) {
  getCodeDeatil(billId).then(res => {
    const data = res.data
    addForm.value = data
    addForm.value.billSeparator = data.billSeparator ? data.billSeparator : '无'
    delete addForm.value.updateBy
    delete addForm.value.updateTime
    initList()
    initData.value.forEach(item => {
      if (item.id === 0) {
        setInitData(item, addForm.value.partOne, addForm.value.partOneValue)
      } else if (item.id === 1) {
        setInitData(item, addForm.value.partTwo, addForm.value.partTwoValue)
      } else if (item.id === 2) {
        setInitData(item, addForm.value.partThird, addForm.value.partThirdValue)
      } else if (item.id === 3) {
        setInitData(item, addForm.value.partFour, addForm.value.partFourValue)
      }
    })
  })
}
// 详情设置initdata
function setInitData(item, type, value) {
  if (type === 1) {
    item.setValue = value
  } else if (type === 2) {
    item.dateValue = value
  } else if (type === 3) {
    item.lengthValue = value.length > 0 ? value.length : ''
  }
  item.codeValue = parseInt(type)
  // item.isReset = reset
}

// 弹窗选择单据
function onChangeBill(val) {
  const obj = billAllList.value.find((item) => {
    return item.id === val
  })
  addForm.value.billName = obj.billName
}

// 重置查询条件
// function onReset() {
//   codeParams.value.pageNum = 1
//   codeParams.value.pageSize = 20
//   codeParams.value.keyword = ''
//   getPageList()
// }

// 搜索
function onSearch() {
  //
  codeParams.value.pageNum = 1
  getPageList()
}
function onSearchFilter() {
  if (!searchData.text) {
    onSearch()
  }
}
// 重置addForm.codePreview
function onChangeSection() {
  addForm.value.codePreview = ''
  initList()
}
// 改变编码段数值
function onChangeCode(event, item) {
  item.errorTip = ''
  item.setValue = ''
  item.lengthValue = ''
  // item.dateValue = ''
  if (item.codeValue === 3) {
    item.isReset = ''
  } else {
    item.isReset = 0
  }
  onChange()
}
// 检查必填项
function onCheckInput(item) {
  const reg = /^[1-9]\d*$/
  if (item.codeValue === 1) {
    if (!item.setValue) {
      item.errorTip = '请输入'
    } else {
      item.errorTip = ''
    }
  } else if (item.codeValue === 2) {
    if (!item.dateValue) {
      item.errorTip = '请选择'
    } else {
      item.errorTip = ''
    }
  } else if (item.codeValue === 3) {
    if (!item.lengthValue || (item.lengthValue < 3 || item.lengthValue > 9)) {
      item.errorTip = '请输入3~8之间的数字'
    } else if (!reg.test(item.lengthValue)) {
      item.errorTip = '请输入正整数'
    } else {
      item.errorTip = ''
    }
  }
}
function onChange() {
  let text1 = ''
  let text2 = ''
  let text3 = ''
  let text4 = ''
  initData.value.forEach(item => {
    if (item.id === 0) {
      text1 = setPreviewData(item).text
    } else if (item.id === 1) {
      text2 = setPreviewData(item).text
    } else if (item.id === 2) {
      text3 = setPreviewData(item).text
    } else if (item.id === 3) {
      text4 = setPreviewData(item).text
    }
    if (addForm.value.billSeparator === '无') {
      addForm.value.codePreview = `${text1}${text2}${text3}${text4}`
    } else {
      if (text1) {
        addForm.value.codePreview = text1
      }
      if (text1 && text2) {
        addForm.value.codePreview = `${text1}${addForm.value.billSeparator}${text2}`
      }
      if (text1 && text2 && text3) {
        addForm.value.codePreview = `${text1}${addForm.value.billSeparator}${text2}${addForm.value.billSeparator}${text3}`
      }
      if (text1 && text2 && text3 && text4) {
        addForm.value.codePreview = `${text1}${addForm.value.billSeparator}${text2}${addForm.value.billSeparator}${text3}${addForm.value.billSeparator}${text4}`
      }
    }
  })
}
// 封装数据
function setPreviewData(item) {
  let text = '' // value
  let isReset = 0 // 是否重置流水号
  let codeType = '' // 选择编码类型
  if (item.codeValue === 1) {
    text = item.setValue

  } else if (item.codeValue === 2) {
    text = item.dateValue
  } else if (item.codeValue === 3) {
    const arr = []
    for (let i = 0; i < item.lengthValue; i++) {
      arr.push(0)
    }
    console.log()
    text = arr.toString().replace(/,/g, '')
  }
  isReset = item.isReset
  codeType = item.codeValue
  return { text, isReset, codeType }
}

function onSelectionCodeChange(val) {
  selectList.value = val
}
// 选择模块
function onSelectModule(item, index) {
  currentIndex.value = index
  moduleId.value = item.moduleId
  codeParams.value.moduleId = item.moduleId
  // codeParams.value.keyword = ''
  // codeParams.value.codeStatus = ''
  // codeParams.value.billSeparator = ''
  // codeParams.value.billSegment = ''
  // codeParams.value.billName = null
  getPageList()
}
// 自定义验证规则
function validate() {
  let isTrue = true
  const reg = /^[1-9]\d*$/
  initData.value.forEach(item => {
    if (item.codeValue === 1) {
      if (!item.setValue) {
        item.errorTip = '请输入'
        // isTrue = false
      } else {
        item.errorTip = ''
        // isTrue = true
      }
    } else if (item.codeValue === 2) {
      if (!item.dateValue) {
        item.errorTip = '请选择'
        // isTrue = false
      } else {
        item.errorTip = ''
        // isTrue = true
      }
    } else if (item.codeValue === 3) {
      if (!item.lengthValue) {
        item.errorTip = '请输入'
        // isTrue = false
      } else if (item.lengthValue < 3 || item.lengthValue > 8) {
        item.errorTip = '请输入3~8之间的数字'
      } else if (!reg.test(item.lengthValue)) {
        item.errorTip = '请输入正整数'
      } else {
        item.errorTip = ''
        // isTrue = true
      }
    }
  })
  for (const i in initData.value) {
    if (initData.value[i].errorTip) {
      isTrue = false
      break
    }
  }
  return isTrue
}
// 查看详情
function onDetail(billId) {
  isAdd.value = false
  isShow.value = true
  addForm.value.billId = billId
  getBillData()
  // getBillList()
  getDetail(billId)
}
// add ||  update
function onSubmitData() {
  proxy.$refs['addFormRef'].validate(valid => {
    if (valid && validate()) {
      initData.value.forEach(item => {
        if (item.id === 0) {
          addForm.value.partOneValue = setPreviewData(item).text
          // addForm.value.sectionOneReset = setPreviewData(item).isReset
          addForm.value.partOne = setPreviewData(item).codeType
        } else if (item.id === 1) {
          addForm.value.partTwoValue = setPreviewData(item).text
          // addForm.value.sectionTwoReset = setPreviewData(item).isReset
          addForm.value.partTwo = setPreviewData(item).codeType
        } else if (item.id === 2) {
          addForm.value.partThirdValue = setPreviewData(item).text
          // addForm.value.sectionThreeReset = setPreviewData(item).isReset
          addForm.value.partThird = setPreviewData(item).codeType
        } else if (item.id === 3) {
          addForm.value.partFourValue = setPreviewData(item).text
          // addForm.value.sectionFourReset = setPreviewData(item).isReset
          addForm.value.partFour = setPreviewData(item).codeType
        }
      })
      addForm.value.billSeparator = addForm.value.billSeparator === '无' ? '' : addForm.value.billSeparator
      addForm.value.moduleId = moduleId.value
      if (isAdd.value) {
        delete addForm.value.billId
        addApi(addForm.value)
      } else {
        // addForm.value.billId = selectList.value.length > 0 ? selectList.value[0].billId : addForm.value.billId
        updateApi(addForm.value)
      }
    } else {
      console.log('error submit')
    }
  })
}
// 新增
function onAdd() {
  getBillData()
  // getBillList()
  reset()
  isAdd.value = true
  isShow.value = true
}
function addApi(params) {
  if (isSubmit.value) return
  isSubmit.value = true
  addCode(params).then(() => {
    isSubmit.value = false
    proxy.$modal.msgSuccess(
      `添加成功!`
    )
    reset()
    getPageList()
    isShow.value = false
  }).catch(err => {
    isSubmit.value = false
    console.log(err)
  })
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
  getBillData()
  getDetail(selectList.value[0].billId)
  isAdd.value = false
  isShow.value = true
}
function updateApi(params) {
  if (isSubmit.value) return
  isSubmit.value = true
  updateCode(params).then(() => {
    isSubmit.value = false
    proxy.$modal.msgSuccess(
      `修改成功!`
    )
    reset()
    getPageList()
    isShow.value = false
  }).catch(err => {
    isSubmit.value = false
    console.log(err)
  })
}
// 删除
function onDelect() {
  if (selectList.value.length <= 0) {
    proxy.$modal.msgWarning(
      '请选择要删除的单据'
    )
    return false
  }
  proxy.$modal.confirm('您确定要删除选中的单据吗？', '删除提示').then(() => {
    const arr = []
    selectList.value.forEach(item => {
      arr.push(item.billId)
    })
    delCode(arr).then(res => {
      if (res.code === 200) {
        proxy.$modal.msgSuccess(
          '删除成功!'
        )
        getPageList()
      }
    }).catch(err => {
      console.log(err)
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
    obj.idList.push(item.billId)
  })
  enableOrDisableCode({ ...params, ...obj }).then(() => {
    const text = params.status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(
      `${text}成功!`
    )
    getPageList()
  }).catch(err => {
    console.log(err)
  })
}
// 关闭弹窗
function onClosePopup() {
  reset()
  isShow.value = false
}
// 重置表单
function reset() {
  addForm.value = {
    sysBillId: '',
    billId: 0, // 单据名称
    'codePreview': '', // 编码规则预览值
    'remark': '', // 备注
    'billSegment': 3, // 编码几段
    'billSeparator': '-', // 编码分割符号
    // "sectionFourReset": 0, //4段是否重置流水号
    'partFour': '', // 4段 编码几段类型
    'partFourValue': '', // 4段 值
    // "sectionOneReset": 0,// 1段 是否重置流水号
    'partOne': '', //
    'partOneValue': '', //
    // "sectionTwoReset": 0,//2段 是否重置流水号
    'partTwo': '', //
    'partTwoValue': '', //
    // "sectionThreeReset": 0,//3段 是否重置流水号
    'partThird': '', //
    'partThirdValue': '', //
  }
  proxy.resetForm('addFormRef')
  initList()
}
watch(() => searchForm.moduleName, (newVal) => {
  if (!newVal) {
    getModuleList()
  }
})

getModuleList()
</script>

<style lang="scss" scoped>
  @import '@/assets/styles/dept.scss';
  .app-container {
    background: #fff;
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
            font-size: 14px;
            align-items: center;
            margin: 0 0;
            padding: 0 0 10px 15px;
            span{
              width: 3px;
              height: 16px;
              margin-right: 10px;
              background: #3481E3;
            }
          }
        .nav-ul{
          padding: 15px 0 0;
          margin: 0 0;
          overflow: hidden;
          li{
            height: 36px;
            line-height: 36px;
            margin-bottom: 0;
            padding-left: 35px;
            &:hover{
              color: #008FF4;
              cursor: pointer;
            }
          }
          .B3481E3{
            color: #fff;
            &:hover{
              color: #fff;
            }
          }
        }
      }
      .nav-right{
        padding: 0 0;
        .data-content{
          padding: 15px 0 0 20px;
        }
      }
    }
  }

</style>
<style lang="scss">
  // 编码、批号公用
  .gw-form{
  .code-tip{
    align-items: center;
    margin: 5px 0 15px 0;
  }
  .code_box{
    border: 1px solid rgba(157, 162, 167, 0.2901960784);
    border-left: none;
    &:first-child{
      border-left: 1px solid rgba(157, 162, 167, 0.2901960784);
    }
    .code_header{
      height: 40px;
      background: rgba(52, 129, 227, 0.0901960784);
      align-items: center;
      display: flex;
      justify-content: center;
      .el-select{
        width: 105px;
        margin-left: 14px;
      }
    }
    .code_c{
      overflow: hidden;
      padding: 16px 0;
      .item_select{
        display: flex;
        justify-content: center;
        align-items: center;
        margin-bottom: 5px;
        .el-input,.el-select{
          width: 170px;
        }
        .el-form-item{
          margin-bottom: 0px;
          .el-form-item__content{
            margin-left: 0 !important;
          }
        }
      }
      .item_radio{
        text-align: center;
        .el-radio{
          margin-right: 20px;
          &:last-child{
            margin-right: 0;
          }
        }
      }
    }
  }
}
</style>
