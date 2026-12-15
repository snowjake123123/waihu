<template>
  <div>

    <el-form
      ref="flowInfoFormRef"
      :model="infoForm"
      :rules="infoRules"
      label-width="100px"
      label-suffix="："
      class="gw-form C404041"
    >
      <div class="head">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionMenu" @action-click="menuClick" />
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            流程信息
          </div>
          <el-row :gutter="80">
            <el-col :span="8">
              <el-form-item label="流程名称" prop="name">
                <el-input v-model.trim="infoForm.name" placeholder="请输入"></el-input>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="操作场景" prop="billId">
                <!-- <el-select v-model="infoForm.billId" filterable class="gw-select-set-icon" placeholder="请选择" disabled>
                  <template v-for="item in billList" :key="item.id">
                    <el-option
                      :label="item.billName"
                      :value="item.id"></el-option>
                  </template>
                </el-select> -->
                <el-select v-model="infoForm.billOperationScenario">
                  <template v-for="item in operationList" :key="item.id">
                    <el-option
                      :label="item.value"
                      :value="item.id"></el-option>
                  </template>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="8">
              <el-form-item label="创建人" prop="createName">
                <el-input v-model.trim="infoForm.createName" disabled></el-input>
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="流程描述">
            <el-input v-model.trim="infoForm.description" type="textarea" maxlength="500" resize="none" :autosize="{ minRows: 2 }"></el-input>
          </el-form-item>
        </div>
      </div>
    </el-form>
    <div id="content" ref="content" class="containers">
      <div id="canvas" ref="canvasRef" class="canvas"></div>
      <div id="js-properties-panel" class="panel"></div>
    </div>
    <a ref="downloadLinkRef" hidden></a>
    <input id="files" ref="refFile" type="file" style="display: none" @change="openBpmn" />
    <!-- 节点设置 -->
    <el-drawer v-model="isDrawerShow" :modal="false" :z-index="5" :direction="direction" title="节点设置" :close-on-click-modal="false" :before-close="cancelClick" :modal-class="'gw-drawer'">
      <template #header="{ titleId, titleClass }">
        <div :id="titleId" :class="titleClass">
          <template v-if="!isEditName">
            {{ bpmnForm.nodeName ? bpmnForm.nodeName : '请输入节点名称' }}<el-icon v-if="selectNodeParentType !== 'bpmn:StartEvent'" :size="16" color="#409EFF" title="编辑节点名称" class="pointer" @click="editNodeName"><EditPen /></el-icon>
          </template>
          <template v-else>
            <!-- :disabled="isEndEvent || selectNodeParentType === 'bpmn:StartEvent' ? true : false" -->
            <el-input ref="nodeNameRef" v-model.trim="bpmnForm.nodeName" style="width:50%" placeholder="请输入节点名称" maxlength="20" @blur="isEditName = false"></el-input>
          </template>
        </div>
      </template>
      <template #default>
        <el-form ref="bpmnFormRef" class="node_form" :model="bpmnForm" :rules="bpmnFormRules" label-width="100px" label-suffix="：">
          <template v-if="isUserTask">
            <template v-if="!isEndEvent">
              <el-form-item v-if="selectNodeParentType !== 'bpmn:StartEvent'" label="审批提示语" class="tips">
                <el-input v-model.trim="bpmnForm.hk_prompt" placeholder="请输入审批提示语" maxlength="50"></el-input>
              </el-form-item>
              <div class="assignee-label">请选择该节点审批人</div>
              <div class="select-assignee">
                <el-form-item label="请选择该节点审批人" prop="hkAssignee.type" class="assignee-item">
                  <el-row class="assignee-title">
                    <el-col :span="12"><el-icon :size="16" color="#909399"><Stamp /></el-icon>常用审批人</el-col>
                    <el-col :span="12"><el-icon :size="16" color="#909399"><Avatar /></el-icon>主管</el-col>
                  </el-row>
                  <el-radio-group v-model="bpmnForm.hkAssignee.type" :disabled="isEndEvent || selectNodeParentType === 'bpmn:StartEvent' ? true : false" @change="assigneeTypeChange">
                    <el-radio v-for="item in assigneeType" :key="item.val" :label="item.val">{{ item.label }}</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item v-if="bpmnForm.hkAssignee.type === 'branch_leader' || bpmnForm.hkAssignee.type === 'direct_leader'" label="添加主管" prop="hkAssignee.value" class="gw-select-wrap">
                  <CommonSelect
                    v-model="bpmnForm.hkAssignee.value"
                    multiple
                    :data="levelList"
                    table-title="选择主管"
                    :columns="[
                      { label: '主管', value: 'label' },
                    ]"
                    value="val"
                    label="label"
                  />
                </el-form-item>
              </div>
              <el-form-item label="审批方式" prop="hk_assignee_type">
                <el-radio-group v-model="bpmnForm.hk_assignee_type" :disabled="selectNodeParentType === 'bpmn:StartEvent'">
                  <el-radio :label="1">会签（多人审批，需要所有审批人都同意才可通过）</el-radio>
                  <el-radio :label="2">或签（多人审批，其中一名审批人同意或拒接即可）</el-radio>
                </el-radio-group>
              </el-form-item>
              <el-form-item v-if="parseInt(bpmnForm.hk_assignee_type) === 3" label="比例签值" prop="hk_proportion">
                <el-input v-model.trim="bpmnForm.hk_proportion"></el-input>
              </el-form-item>
              <template v-if="selectNodeParentType !== 'bpmn:StartEvent'">
                <el-form-item label="审批人为空时" class="abnormal_type">
                  <el-radio-group v-model="bpmnForm.hk_assignee_abnormal" @change="ChangeAbnormal">
                    <el-radio v-for="item in abnormalType" :key="item.val" :label="item.val">{{ item.label }}</el-radio>
                  </el-radio-group>
                </el-form-item>
                <div class="assignee-label no-required">审批通过后抄送</div>
                <div class="select-assignee">
                  <el-form-item label="审批通过后抄送" prop="hkAssignee.type" class="assignee-item">
                    <el-row class="assignee-title">
                      <el-col :span="12"><el-icon :size="16" color="#909399"><Stamp /></el-icon>常用审批人</el-col>
                      <el-col :span="12"><el-icon :size="16" color="#909399"><Avatar /></el-icon>主管</el-col>
                    </el-row>
                    <el-checkbox-group v-model="bpmnForm.hkCcUser.type" :max="1" @change="assigneeTypeChange2">
                      <el-checkbox v-for="item in assigneeType" :key="item.val" :label="item.val">{{ item.label }}</el-checkbox>
                    </el-checkbox-group>
                  </el-form-item>
                  <el-form-item v-if="bpmnForm.hkCcUser.type[0] === 'branch_leader' || bpmnForm.hkCcUser.type[0] === 'direct_leader'" label="添加主管" prop="hkCcUser.value" class="gw-select-wrap">
                    <CommonSelect
                      v-model="bpmnForm.hkCcUser.value"
                      multiple
                      :data="levelList"
                      table-title="选择主管"
                      :columns="[
                        { label: '主管', value: 'label' },
                      ]"
                      value="val"
                      label="label"
                    />
                  </el-form-item>
                </div>
              </template>
            </template>
          </template>
          <template v-else>
            <el-form-item
              label="节点名称"
              prop="sequenceFlowName"
            >
              <el-input v-model.trim="bpmnForm.sequenceFlowName" placeholder="请输入节点名称" maxlength="20"></el-input>
            </el-form-item>
            <el-form-item
              label="流转条件">
              <el-col v-for="(item, index) in conditionList" :key="'condition' + index">
                <div style="display:flex;align-items:baseline">
                  <div>
                    <el-form-item>
                      <el-select v-model="item.variable" placeholder="变量名">
                        <el-option v-for="itm in valList" :key="itm.id" :label="itm.name" :value="itm.id"></el-option>
                      </el-select>
                    </el-form-item>
                  </div>
                  <div style="width: 160px">
                    <el-form-item>
                      <el-select v-model="item.symbol" style="margin: 0 10px" placeholder="运算符" @change="onChangeSymbol($event, item)">
                        <el-option :key="0" label=">=" :value="0"></el-option>
                        <el-option :key="1" label=">" :value="1"></el-option>
                        <el-option :key="2" label="=" :value="2"></el-option>
                        <el-option :key="3" label="<" :value="3"></el-option>
                        <el-option :key="4" label="<=" :value="4"></el-option>
                        <el-option :key="5" label="包含" :value="5"></el-option>
                        <el-option :key="6" label="不包含" :value="6"></el-option>
                        <el-option :key="7" label="为空" :value="7"></el-option>
                        <el-option :key="8" label="不为空" :value="8"></el-option>
                      </el-select>
                    </el-form-item>
                  </div>
                  <div>
                    <el-form-item>
                      <el-input v-model="item.value" :placeholder="item.symbol === 7 || item.symbol === 8 ? '' : '请输入值'" :disabled="item.symbol === 7 || item.symbol === 8"></el-input>
                    </el-form-item>
                  </div>
                  <div style="width:100px;" class="ml5">
                    <el-button type="warning" :icon="Plus" circle size="small" @click="add()" />
                    <el-button type="danger" :icon="Delete" circle size="small" @click="remove(index)" />
                  </div>
                </div>
              </el-col>
            </el-form-item>
          </template>
        </el-form>
      </template>
      <template #footer>
        <el-row>
          <el-button @click="cancelClick">取消</el-button>
          <el-button type="primary" @click="confirmClick">确认</el-button>
        </el-row>
      </template>
    </el-drawer>
    <!-- 操作提示 -->
    <ul class="operate_ul">
      <li>ctrl + z：撤销</li>
      <li>ctrl + y：恢复</li>
      <li>ctrl + c：复制</li>
      <li>ctrl + v：粘贴</li>
      <li>ctrl + +：放大</li>
      <li>ctrl + -：缩小</li>
      <li>ctrl + 0：恢复</li>
      <li>ctrl + del：删除</li>
      <li>ctrl + 箭头：上下左右移动</li>
    </ul>
  </div>
</template>

<script setup name="BaseProcessData">
import {
  Delete,
  Plus,
} from '@element-plus/icons-vue'
import { useRoute } from 'vue-router'
import { ref, onMounted, reactive, watch, nextTick } from 'vue'
import { markRaw } from 'vue'
import CommonSelect from '@/components/CommonSelect'
// import BpmnModeler from 'bpmn-js/lib/Modeler';
// import {BpmnPropertiesPanelModule,
//   BpmnPropertiesProviderModule,
//   CamundaPlatformPropertiesProviderModule,
//   CloudElementTemplatesPropertiesProviderModule} from 'bpmn-js-properties-panel';
// import CamundaExtensionModule from 'camunda-bpmn-moddle/lib';
import camundaModdleDescriptor from 'camunda-bpmn-moddle/resources/camunda'
// 以下为bpmn工作流绘图工具的样式
import 'bpmn-js/dist/assets/diagram-js.css' // 左边工具栏以及编辑节点的样式
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn.css'
import 'bpmn-js/dist/assets/bpmn-js.css'
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn-codes.css'
import 'bpmn-js/dist/assets/bpmn-font/css/bpmn-embedded.css'
import 'bpmn-js-properties-panel/dist/assets/properties-panel.css' // 右边工具栏样式
import 'bpmn-js-properties-panel/dist/assets/element-templates.css' // 右边工具栏样式
// BPMN国际化
import customTranslate from '@/utils/bpmn/index'
import { xmlStr } from '@/utils/bpmn/xmlStr'
// 自定义palette
import { CustomModeler } from '@/utils/bpmn/customBpmn'
// 自定义Context-Pad
import CustomContextPad from '@/utils/bpmn/context-pad/index'
// import customPalette from '@/components/customBpmn/custom/index'
// import paletteEntries from '@/components/palette/paletteEntries'
// 流程分类api
import { saveFlowAPI, saveDeployFlowAPI, detailFlowAPI, getAllBillList, getAllValListAPI } from '@/api/base/process.js'
// 用户api
// import { getUserList } from '@/api/system/user'
import { getCreateUserAndTime } from '@/utils/util'
// 引入base64
import { Base64 } from 'js-base64'
const route = useRoute()
const { proxy } = getCurrentInstance()
const content = ref()
const refFile = ref()
let currentElement = null
const bpmnModeler = ref(null)
const container = ref(null)
const canvasRef = ref(null)
const downloadLinkRef = ref(null)
const isEndEvent = ref(false)
const detailId = ref(0)
const nodeNameRef = ref()
const conditionList = ref([])
const billList = ref([]) // 单据list
const valList = ref([]) // 变量list
const isEditName = ref(false) // 编辑节点名称
const selectNodeParentType = ref('') // 选中节点的父节点类型
const operationList = ref([])
const assigneeType = ref([
  {
    val: 'author',
    label: '发起人自己'
  },
  {
    val: 'direct_leader',
    label: '直属主管'
  },
  // {
  //   val: 'user',
  //   label: '指定人员'
  // },
  {
    val: 'branch_leader',
    label: '分属主管'
  },
  // {
  //   val: 'role',
  //   label: '角色'
  // },
])
const levelList = ref([ // 主管级别
  {
    val: 1,
    label: '一级主管'
  },
  {
    val: 2,
    label: '二级主管'
  },
  {
    val: 3,
    label: '三级主管'
  },
  {
    val: 4,
    label: '四级主管'
  },
  {
    val: 5,
    label: '五级主管'
  }
])
const abnormalType = ref([
  {
    val: 'AGREE',
    label: '自动通过'
  },
  {
    val: 'REJECT',
    label: '自动拒绝'
  },
  // {
  //   val: 'FORWARD_ADMIN',
  //   label: '自动转交管理员'
  // },
  {
    val: 'FORWARD_GM',
    label: '自动转交总经理'
  },
  // {
  //   val: '_USER#',
  //   label: '指定人员审批'
  // }
])
const actionMenu = ref([
  {
    id: 1,
    name: '保存',
  },
  // {
  //   id: 8,
  //   name: '保存并部署',
  // },
  // {
  //   id: 2,
  //   name: '导入BPMN'
  // },
  // {
  //   id: 3,
  //   name: '撤销'
  // },
  // {
  //   id: 4,
  //   name: '恢复'
  // },
  {
    id: 5,
    name: '放大',
  },
  {
    id: 6,
    name: '缩小',
  },
  {
    id: 7,
    name: '还原',
  },
])
const infoForm = ref({
  name: '',
  billId: '',
  billName: '',
  categoryId: '', // 分类id
  description: '', // 描述
  bpmn: '', // 流程内容
  agreeTrigger: [], // 流程通过触发器id
  cancelTrigger: [], // 流程取消触发器id
  rejectTrigger: [], // 流程驳回触发器id
})
// 流程校验规则
const infoRules = {
  name: [{ required: true, trigger: 'blur', message: '请输入流程名称' }],
  categoryId: [{ required: true, trigger: 'blur', message: '请选择' }],
  billId: [{ required: true, trigger: 'blur', message: '请输入' }],
}

const isUserTask = ref(false)
const scale = ref(1)
// 自定义汉化模块
var customTranslateModule = {
  translate: ['value', customTranslate]
}
const isdisabled = {
  labelEditingProvider: ['value', '']
}
const bpmnForm = reactive({
  nodeName: '',
  sequenceFlowName: '',
  // eslint-disable-next-line camelcase
  hk_proportion: 0,
  // 'hk_interceptor': '', // 拦截器
  // 'hk_front_trigger': [], // 前置触发器
  // 'hk_rear_trigger': [], // 后置
  // eslint-disable-next-line camelcase
  'hk_assignee_type': 1,
  'hk_assignee_abnormal': 'AGREE', // 审批人为空
  abnormalUserId: '', // 指定人员审批值
  // eslint-disable-next-line camelcase
  hk_condition: [], // 流转条件
  // eslint-disable-next-line camelcase
  hkAssignee: {
    type: 'direct_leader', // 审批人类型
    value: [], // 审批人值
  },
  // eslint-disable-next-line camelcase
  hkCcUser: {
    type: [], // 类型
    value: [], // 值
  }, // 抄送人
  'hk_prompt': '', // 提示语
})
const bpmnFormRules = ref({
  nodeName: [{ required: true, trigger: 'blur', message: '请输入节点名称' }],
  'hk_assigneeArr': [{ required: true, trigger: 'blur', message: '请选择参与人' }],
  hkAssignee: {
    type: [{ required: true, trigger: 'change', message: '请选择审批人' }],
    value: [{ required: true, trigger: 'change', message: '请选择' }],
  },
  hkCcUser: {
    value: [{ required: true, trigger: 'change', message: '请选择' }],
  },
  userIds: [{ required: true, trigger: 'change', message: '请选择人员' }],
  abnormalUserId: [{ required: true, trigger: 'change', message: '请选择' }],
  'hk_assignee_type': [{ required: true, trigger: 'change', message: '请选择' }],
  'hk_proportion': [{ required: true, trigger: 'change', validator: (rule, value, callback) => {
    const reg = /^((?!0)\d{1,2}|100)$/
    if (value && !reg.test(value)) {
      callback(new Error('请输入0-100的整数'))
    } else {
      callback()
    }
  }
  }],
})
// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 保存bpmn
    // downloadBpmn()
    sunmitFlowData()
  } else if (id === 2) { // 导入
    refFile.value.click()
  } else if (id === 3) { // 撤销
    handlerUndo()
  } else if (id === 4) { // 恢复
    handlerRedo()
  } else if (id === 5) { // 放大
    handlerZoom(0.1)
  } else if (id === 6) { // 缩小
    handlerZoom(-0.1)
  } else if (id === 7) { // 还原
    handlerZoom(0)
  } else if (id === 8) { // 保存并部署
    saveDeployFlowData()
  }
}
// 获取所有单据
function getAllBillData() {
  getAllBillList().then(res => {
    if (res.code === 200) {
      billList.value = res.data
      const obj = billList.value.find(i => i.id === infoForm.value.billId)
      if (obj) {
        const billOperationSceneList = obj.billOperationSceneList || []
        operationList.value = billOperationSceneList.map(i => ({ ...i, id: parseFloat(i.id) }))
      }
      if (obj && detailId.value === '0') {
        if (operationList.value.length === 1) {
          infoForm.value.billOperationScenario = operationList.value[0].id
        }
      }
    }
  })
}
// 获取变量list
function getValList(id) {
  getAllValListAPI(id).then(res => {
    if (res.code === 200) {
      valList.value = res.data
    }
  }).catch(() => {

  })
}
// 选择运算符
function onChangeSymbol(val, item) {
  if (val === 7 || val === 8) {
    item.value = ''
  }
}
// 右边编辑栏
const direction = ref('rtl')
const isDrawerShow = ref(false)
const activeIndex = ref(1)
onMounted(() => {
  detailId.value = route.params && route.params.flowId
  infoForm.value.billId = route.query && route.query.billId || ''
  activeIndex.value = route.query && route.query.activeIndex || 1
  setCreateData()
  init()
  initCondition()
  getAllBillData()
})


// 设置创建人和时间
function setCreateData() {
  infoForm.value.createTime = getCreateUserAndTime().createTime
  infoForm.value.createName = getCreateUserAndTime().createName
}

// 获取详情
function getDetail() {
  return new Promise((resolve) => {
    detailFlowAPI(detailId.value).then(res => {
      if (res.code === 200) {
        infoForm.value.categoryId = res.data.categoryId
        infoForm.value.name = res.data.name
        infoForm.value.description = res.data.description
        infoForm.value.billId = res.data.billId
        infoForm.value.createName = res.data.createName
        infoForm.value.createTime = res.data.createTime
        infoForm.value.agreeTrigger = res.data.agreeTrigger ? res.data.agreeTrigger.split(',') : []
        infoForm.value.cancelTrigger = res.data.cancelTrigger ? res.data.cancelTrigger.split(',') : []
        infoForm.value.rejectTrigger = res.data.rejectTrigger ? res.data.rejectTrigger.split(',') : []
        infoForm.value.billOperationScenario = res.data.billOperationScenario
        resolve(res.data)
      }
    }).catch(() => {

    })
  })
}
watch(() => infoForm.value.billId, (newVal) => {
  if (newVal) {
    getValList(newVal)
  }
}, { deep: true })
// -------------------------------------------节点设置-------------------------------------------

// 编辑节点名称
function editNodeName() {
  isEditName.value = true
  nextTick(() => {
    nodeNameRef.value.focus()
  })
}
// 改变审批人
function assigneeTypeChange(val) {
  bpmnForm.hkAssignee.value = []

  setNodeName(val)
}
// 设置节点名称
function setNodeName(v) {
  const name = []
  assigneeType.value.forEach(item => {
    name.push(item.label)
  })
  const obj = assigneeType.value.find(i => i.val === v)
  if (!bpmnForm.nodeName || name.includes(bpmnForm.nodeName)) {
    bpmnForm.nodeName = obj.label
  }
}
function assigneeTypeChange2() {
  bpmnForm.hkCcUser.value = []
}
// 改变审批为空时
function ChangeAbnormal() {
  bpmnForm.abnormalUserId = ''
}
// 保存流程表单
function sunmitFlowData() {
  proxy.$refs['flowInfoFormRef'].validate((valid, err) => {
    if (valid && getNodeInfoList()) {
      let billName = ''
      billList.value.forEach(item => {
        if (item.id === infoForm.value.billId) {
          billName = item.billName
        }
      })
      const params = {
        'bpmn': Base64.encode(infoForm.value.bpmn),
        'categoryId': infoForm.value.categoryId,
        'description': infoForm.value.description,
        'name': infoForm.value.name,
        'billId': infoForm.value.billId,
        'billName': billName,
        'agreeTrigger': infoForm.value.agreeTrigger.join(',') || '',
        'cancelTrigger': infoForm.value.cancelTrigger.join(',') || '',
        'rejectTrigger': infoForm.value.rejectTrigger.join(',') || '',
        billOperationScenario: infoForm.value.billOperationScenario,
      }
      if (detailId.value <= 0) {
        saveFlowAPI(params).then(res => {
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '添加成功！'
            )
            proxy.$tab.closeOpenPage(`/process/flow?billId=${infoForm.value.billId}&activeIndex=${activeIndex.value}`)
          }
        })
      } else {
        delete params.categoryId
        params.id = detailId.value
        saveFlowAPI(params).then(res => {
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '修改成功！'
            )
            proxy.$tab.closeOpenPage(`/process/flow?billId=${infoForm.value.billId}&activeIndex=${activeIndex.value}`)
          }
        })
      }
    } else {
      console.log(err)
    }
  })
}
// 保存并部署流程表单
function saveDeployFlowData() {
  proxy.$refs['flowInfoFormRef'].validate((valid, err) => {
    if (valid && getNodeInfoList()) {
      let billName = ''
      billList.value.forEach(item => {
        if (item.id === infoForm.value.billId) {
          billName = item.billName
        }
      })
      const params = {
        'bpmn': Base64.encode(infoForm.value.bpmn),
        'categoryId': infoForm.value.categoryId,
        'description': infoForm.value.description,
        'name': infoForm.value.name,
        'billId': infoForm.value.billId,
        'billName': billName,
        'agreeTrigger': infoForm.value.agreeTrigger.join(',') || '',
        'cancelTrigger': infoForm.value.cancelTrigger.join(',') || '',
        'rejectTrigger': infoForm.value.rejectTrigger.join(',') || '',
      }
      if (detailId.value <= 0) {
        saveDeployFlowAPI(params).then(res => {
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '部署成功！'
            )
            proxy.$tab.closeOpenPage(`/process/flow?billId=${infoForm.value.billId}&activeIndex=${activeIndex.value}`)
          }
        })
      } else {
        delete params.categoryId
        params.id = detailId.value
        saveDeployFlowAPI(params).then(res => {
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '修改成功！'
            )
            proxy.$tab.closeOpenPage(`/process/flow?billId=${infoForm.value.billId}&activeIndex=${activeIndex.value}`)
          }
        })
      }
    } else {
      console.log(err)
    }
  })
}
async function init() {
  container.value = content.value
  const canvas = canvasRef.value
  // 创建BpmnModeler
  bpmnModeler.value = markRaw(new CustomModeler({
    container: canvas,
    // 加入工具栏支持
    propertiesPanel: {
      parent: '#js-properties-panel'
    },
    keyboard: {
      bindTo: window
    },
    additionalModules: [
      // 左边工具栏以及节点
      // BpmnPropertiesProviderModule,
      // // 右边的工具栏
      // BpmnPropertiesPanelModule,
      // 国际化
      customTranslateModule,
      // 双击不可编辑
      isdisabled,

      CustomContextPad,

      // customPalette
    ],
    moddleExtensions: {
      camunda: camundaModdleDescriptor
    }
  }))
  await createNewDiagram(xmlStr)
}
// 创建新流程
async function createNewDiagram(bpmn) {
  try {
    // let result = {}
    if (detailId.value <= 0) {
      await bpmnModeler.value.importXML(bpmn)
    } else {
      const data = await getDetail()
      const xml = Base64.decode(data.bpmnStr)
      await bpmnModeler.value.importXML(xml)
    }
    // const { warnings } = result
    success()
    bpmnModeler.value.get('canvas').zoom('fit-viewport')
  } catch (err) {
    console.log(err.message, err.warnings)
  }
}
function success() {
  addBpmnListener()
  addModelerListener()
  addEventBusListener()
  // getNodeInfoList()
}
//
function addBpmnListener() {
  async function opscoffee() {
    try {
      const result = await saveXML()
      const { xml } = result
      infoForm.value.bpmn = xml
    } catch (err) {
      console.log(err)
    }
  }
  opscoffee()
  bpmnModeler.value.on('commandStack.changed', opscoffee)
}
async function saveXML(done) {
  try {
    const result = await bpmnModeler.value.saveXML({ format: true }, done)
    return result
  } catch (err) {
    console.log(err)
  }
}
// 下载bpmn格式
// 在进行元素的点击、新增、移动、删除的时候都能监听到了.
function addEventBusListener() {
  const eventBus = bpmnModeler.value.get('eventBus') // 需要使用eventBus
  const elementRegistry = bpmnModeler.value.get('elementRegistry')
  selectNodeParentType.value = ''
  const eventTypes = ['element.click', 'element.changed'] // 需要监听的事件集合
  eventTypes.forEach((eventType) => {
    eventBus.on(eventType, (e) => {
      if (!e || e.element.type === 'bpmn:Process') return // 这里我的根元素是bpmn:Process
      if (eventType === 'element.changed') {
        const node = elementRegistry.get(e.element.id) // 传递id进去
        const { previousNode } = getNextAndPreviousNodes(node)
        selectNodeParentType.value = previousNode?.type
        elementChanged(eventType, e)
      } else if (eventType === 'element.click') {
        const node = elementRegistry.get(e.element.id) // 传递id进去
        const { previousNode } = getNextAndPreviousNodes(node)
        selectNodeParentType.value = previousNode?.type
      }
    })
  })
}
// 获取当前节点的下一个节点和上一个节点
function getNextAndPreviousNodes(currentNode) {
  const elementRegistry = bpmnModeler.value.get('elementRegistry')
  const incomingFlows = currentNode?.incoming
  const outgoingFlows = currentNode?.outgoing

  let previousNode = null
  let nextNode = null

  if (incomingFlows?.length > 0) {
    const lastIncomingFlow = incomingFlows[incomingFlows?.length - 1]
    try {
      previousNode = elementRegistry.get(lastIncomingFlow?.source.id)
    } catch (error) {
      console.error('Error getting previous node:', error)
      // 处理异常情况
    }
  }

  if (outgoingFlows?.length > 0) {
    const firstOutgoingFlow = outgoingFlows[0]
    try {
      nextNode = elementRegistry.get(firstOutgoingFlow?.target.id)
    } catch (error) {
      console.error('Error getting next node:', error)
      // 处理异常情况
    }
  }

  return { previousNode, nextNode }
}
// 设置数据
function setData(data) {
  if (isUserTask.value) {
    // // 审批人为空时
    if (data.hk_assignee_abnormal !== undefined) {
      if (data.hk_assignee_abnormal?.includes('_USER#')) {
        // eslint-disable-next-line camelcase
        bpmnForm.hk_assignee_abnormal = data.hk_assignee_abnormal.split('#')[0] + '#'
        bpmnForm.abnormalUserId = data.hk_assignee_abnormal.split('#')[1]
      } else {
        // eslint-disable-next-line camelcase
        bpmnForm.hk_assignee_abnormal = data.hk_assignee_abnormal
      }
    }
    if (data.hk_cc_user !== undefined) {
      // 抄送人
      const hkCcUser = JSON.parse(data.hk_cc_user)
      bpmnForm.hkCcUser.type = hkCcUser.type ? [hkCcUser.type] : []
      bpmnForm.hkCcUser.value = hkCcUser.value
    }
    if (data.hk_assignee !== undefined) {
      bpmnForm.hkAssignee = JSON.parse(data.hk_assignee) // 审批人
    }
    // eslint-disable-next-line camelcase
    bpmnForm.hk_assignee_type = parseInt(data.hk_assignee_type) ? parseInt(data.hk_assignee_type) : 1 // 审批方式
    // eslint-disable-next-line camelcase
    bpmnForm.hk_proportion = data.hk_proportion // 比例签
    // eslint-disable-next-line camelcase
    bpmnForm.hk_prompt = data.hk_prompt // 提示语
  } else {
    conditionList.value = []
    initCondition()
    if (typeof data.hk_condition !== 'undefined' && data.hk_condition !== '') {
      conditionList.value = JSON.parse(data.hk_condition)
    }
  }

}
// 设置节点数据格式
function setNodeData() {
  setNodeName(bpmnForm.hkAssignee.type)
  let hkAssigneeAbnormal = ''
  if (bpmnForm.hk_assignee_abnormal === '_USER#') {
    hkAssigneeAbnormal = `${bpmnForm.hk_assignee_abnormal}${bpmnForm.abnormalUserId}`
  } else {
    hkAssigneeAbnormal = bpmnForm.hk_assignee_abnormal
  }
  let hkCcUserType = ''
  if (bpmnForm.hkCcUser.type?.length > 0) {
    hkCcUserType = bpmnForm.hkCcUser.type[0]
  }
  const params = {
    name: bpmnForm.nodeName,
    'hk_assignee': JSON.stringify(bpmnForm.hkAssignee), // 审批人
    'hk_assignee_type': bpmnForm.hk_assignee_type, // 审批方式
    'hk_assignee_abnormal': hkAssigneeAbnormal, // 审批人为空时
    'hk_cc_user': JSON.stringify({
      type: hkCcUserType,
      value: bpmnForm.hkCcUser.value
    }), // 审批通过后抄送
    'hk_proportion': bpmnForm.hk_proportion, // 比例签数值
    'hk_prompt': bpmnForm.hk_prompt, // 提示语
  }
  return params
}
// 提交编辑数据
function confirmClick() {
  const modeling = bpmnModeler.value.get('modeling')
  if (JSON.stringify(currentElement) === '{}') {
    console.log('请保证要更改的节点处于选中状态!')
    return false
  } else {
    if (isUserTask.value && selectNodeParentType.value === 'bpmn:StartEvent') {
      bpmnForm.nodeName = '发起人自己'
    }
    proxy.$refs['bpmnFormRef'].validate((valid, err) => {
      if (valid) {
        if (isUserTask.value) {
          const obj = setNodeData()
          modeling.updateProperties(currentElement, obj)
        } else {
          const arr = []
          conditionList.value.forEach(item => {
            if (item.symbol !== 7 && item.symbol !== 8) {
              if (isNotEmpty(item.variable) && isNotEmpty(item.symbol) && isNotEmpty(item.value)) {
                arr.push(item)
              }
            } else {
              if (isNotEmpty(item.variable) && isNotEmpty(item.symbol)) {
                arr.push(item)
              }
            }
          })
          modeling.updateProperties(currentElement, {
            name: bpmnForm.sequenceFlowName,
            'hk_condition': arr && arr.length > 0 ? JSON.stringify(arr) : '', // 流转条件
          })
          // modeling.setColor(currentElement, {
          //   stroke: 'green',
          //   fill: 'yellow'
          // })
        }
        cancelClick()
      } else {
        console.log('sunmit error', err)
      }
    })

  }
}
// 判断字符串不为空
function isNotEmpty(str) {
  return str !== '' && str != null && str !== undefined
}
// 取消事件
function cancelClick() {
  isDrawerShow.value = false
  bpmnForm.sequenceFlowName = ''
  conditionList.value = []
  initCondition()
  // proxy.resetForm('bpmnFormRef')
}
const bpmnFormRef = ref()
// 重置表单
function resetForm() {
  bpmnForm.nodeName = ''
  bpmnForm.sequenceFlowName = ''
  bpmnForm['hk_assigneeArr'] = []
  bpmnForm.hkAssignee.type = 'direct_leader'
  bpmnForm.hkAssignee.value = []
  bpmnForm.hkCcUser.type = []
  bpmnForm.hkCcUser.value = []
  bpmnForm['hk_assignee_type'] = 1
  bpmnForm['hk_assignee_abnormal'] = 'AGREE'
  bpmnForm.abnormalUserId = ''
  bpmnForm['hk_proportion'] = 0
  // bpmnForm['hk_interceptor'] = ''
  // bpmnForm['hk_front_trigger'] = []
  // bpmnForm['hk_rear_trigger'] = []
  bpmnForm['hk_condition'] = []
  bpmnForm['hk_prompt'] = ''
  nextTick(() => {
    bpmnFormRef.value.clearValidate(['bpmnForm.hkAssignee.value'])
  })
}
function elementChanged(eventType, e) {
  const shape = getShape(e.element.id)
  return
  // eslint-disable-next-line no-unreachable
  if (!shape) {
    // 若是shape为null则表示删除, 无论是shape还是connect删除都调用此处
    console.log('无效的shape')
    // 由于上面已经用 shape.removed 检测了shape的删除, 因此这里只判断是否是线
    if (isSequenceFlow(shape.type)) {
      console.log('删除了线')
    }
  }
  if (!isInvalid(shape.type)) {
    if (isSequenceFlow(shape.type)) {
      console.log('改变了线')
    }
  }
}
// // 获取流程图中所有节点信息
function getNodeInfoList() {
  const elementRegistry = bpmnModeler.value.get('elementRegistry')
  // 此时得到的userTaskList 便是流程图中所有的用户节点的集合
  const userTaskList = elementRegistry.filter(
    (item) => item.type === 'bpmn:UserTask'
  )
  let isTrue = true
  for (const i in userTaskList) {
    if (typeof userTaskList[i].businessObject.name === 'undefined' ||
      typeof userTaskList[i].businessObject.$attrs.hk_assignee === 'undefined' ||
      typeof userTaskList[i].businessObject.$attrs.hk_assignee_type === 'undefined' ||
      (userTaskList[i].businessObject.$attrs?.hk_assignee &&
      JSON.parse(userTaskList[i].businessObject.$attrs?.hk_assignee?.type !== 'author') &&
      JSON.parse(userTaskList[i].businessObject.$attrs?.hk_assignee?.value?.length <= 0))
    ) {
      proxy.$modal.msgWarning(
        '请填写并完善流程节点信息！'
      )
      isTrue = false
      break
    }
  }
  return isTrue
}
// 获取Shape
function getShape(id) {
  var elementRegistry = bpmnModeler.value.get('elementRegistry')
  return elementRegistry.get(id)
}
// 判断是否是无效的值
function isInvalid(param) {
  return param === null || param === undefined || param === ''
}
// 判断是否是线
function isSequenceFlow(type) {
  return type === 'bpmn:SequenceFlow'
}
// 监听modeler并绑定事件
function addModelerListener() {

  const events = ['shape.added', 'shape.move.end', 'shape.removed', 'connect.end', 'connect.move', 'selection.changed']
  events.forEach(event => {
    bpmnModeler.value.on(event, e => {
      const tempElement = e && e.newSelection && e.newSelection[0]
      isEditName.value = false
      if (event === 'selection.changed') {
        currentElement = tempElement
        console.log('currentElement', currentElement)
        if (tempElement && tempElement.type !== 'bpmn:Process') {
          if (tempElement.type === 'bpmn:UserTask') {
            isUserTask.value = true
            isDrawerShow.value = true
            isEndEvent.value = false
            resetForm()
            bpmnForm.nodeName = tempElement.businessObject.name
            bpmnForm.hkAssignee.type = 'direct_leader'
            setData(tempElement.businessObject.$attrs)
          } else if (tempElement.type === 'bpmn:SequenceFlow') {
            isUserTask.value = false
            // eslint-disable-next-line no-unneeded-ternary
            isDrawerShow.value = tempElement.source.type === 'bpmn:ExclusiveGateway' ? true : false
            isEndEvent.value = false
            bpmnForm.sequenceFlowName = tempElement.businessObject.name
            setData(tempElement.businessObject.$attrs)
          } else if (tempElement.type === 'bpmn:EndEvent') {
            const modeling = bpmnModeler.value.get('modeling')
            modeling.updateProperties(currentElement, {
              name: '结束'
            })
            isDrawerShow.value = false
            isUserTask.value = false
            // bpmnForm.nodeName = tempElement.businessObject.name
            // setData(tempElement.businessObject.$attrs)
          } else if (tempElement.type === 'bpmn:StartEvent') {
            const modeling = bpmnModeler.value.get('modeling')
            modeling.updateProperties(currentElement, {
              name: '开始'
            })
            isDrawerShow.value = false
            isUserTask.value = false
          } else {
            isDrawerShow.value = false
            isUserTask.value = false
          }
        } else {
          isUserTask.value = true
          isDrawerShow.value = true
          cancelClick()
        }
      } else {
        isEndEvent.value = false
      }
    })
  })
}
// 撤销
function handlerRedo() {
  bpmnModeler.value.get('commandStack').redo()
}
// 恢复
function handlerUndo() {
  bpmnModeler.value.get('commandStack').undo()
}
// 放大  缩小  还原
function handlerZoom(radio) {
  const newScale = !radio ? 1.0 : scale.value + radio
  bpmnModeler.value.get('canvas').zoom(newScale)
  scale.value = newScale
}
// 打开bpmn文件
async function openBpmn() {
  const file = refFile.value.files[0]
  var reader = new FileReader()
  // 读取File对象中的文本信息，编码格式为UTF-8
  reader.readAsText(file, 'utf-8')
  reader.onload = function() {
    // 读取完毕后将文本信息导入到Bpmn建模器
    createNewDiagram(reader.result)
  }
}
// 下载bpmn
// 下载svg
// 下载
// 获取文件名
// 增加条件
function add() {
  if (conditionList.value.length > 4 && conditionList.value) {
    return false
  }
  initCondition()
}
// 删除条件
function remove(index) {
  if (conditionList.value && conditionList.value.length <= 1) {
    return false
  }
  conditionList.value.splice(index, 1)
}
// 初始化条件
function initCondition() {
  conditionList.value.push({
    'variable': '',
    'symbol': '',
    'value': ''
  })
}
</script>
<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';
.containers{
    position: absolute;
    // background-color: #ffffff;
    // width: 100%;
    // height: 90%;
    // display: flex;

  background: white;
  overflow: auto;
  background-image: linear-gradient(
      90deg,
      rgba(220, 220, 220, 0.5) 6%,
      transparent 0
    ),
    linear-gradient(rgba(192, 192, 192, 0.5) 6%, transparent 0);
  background-size: 12px 12px;
  width: calc(100% - 35px);
  height: calc(100vh - 147px);
  -webkit-tap-highlight-color: rgba(255, 255, 255, 0);

  }
  .canvas{
    width: 100%;
    height: 100%;
  }
  .panel{
    position: absolute;
    right: 0;
    top: 0;
    width: 300px;
  }
  .buttons{
    position: absolute;
    left: 20px;
    bottom: 20px;
    &>li{
      display:inline-block;margin: 5px;
      &>a{
        color: #999;
        background: #eee;
        cursor: not-allowed;
        padding: 8px;
        border: 1px solid #ccc;
        &.active{
          color: #333;
          background: #fff;
          cursor: pointer;
        }
      }
    }
  }
  :deep(.djs-palette-entries .group) {
    &:last-child {
      display: none;
    }
  }
  :deep(.djs-context-pad .group) {
    float: left;
    &:first-child{
      .entry{
        &:last-child{
          display: none;
        }
        &:first-child{
          display: inline-block;
        }
      }
    }
  }
  // :deep(.bjs-powered-by){
  //   display: none;
  // }
  .el-col-6{
    max-width: 20%;
    flex: 0 0 20%;
  }
  .el-form{
    overflow: initial;
  }
  :deep(.gw-drawer .el-form .el-input--suffix .el-input__inner) {
    padding-right: 0px;
  }
  .head {
    position: sticky;
    top: $navbar-height + 34px;
    // z-index: 5;
    background-color: $bg-color;
  }
  .basic-info{
    background: #fff;
    // border-radius: 8px;
    padding: 20px 20px 0;
    border-bottom: 10px solid $bg-color;
  }
  .gw-form-title-info{
    display: flex;
    font-size: 14px;
    font-weight: 600;
    display: flex;
    align-items: center;
    margin-bottom: 10px;
    span{
      display: block;
      width: 3px;
      height: 16px;
      float: left;
      margin-right: 10px;
    }
  }
  .basic-head {
    padding: 0 20px;
    border-top-left-radius: 8px;
    border-top-right-radius: 8px;
    background-color: #fff;
  }
  .basic-center {
    padding: 15px 20px 5px 20px;
    border-bottom-left-radius: 8px;
    border-bottom-right-radius: 8px;
    background-color: #fff;
  }
  .gw-form{
    .product-item{
      max-width: 10%;
      flex: 0 0 10%;
      &:last-child{
        margin-right: 0;
      }
    }
  }
  .operate_ul{
    position: fixed;
    bottom: 0;
    li{
      font-size: 14px;
      color: #999;
    }
  }
  .node_form{
    :deep(.el-form-item){
      display: block;
      .el-form-item__label{
        line-height: 1.5;
        font-size: 12px !important;
        justify-content: flex-start;
        height: auto;
      }
    }
    .el-form-item--default{
      margin-bottom: 16px;
      font-size: 12px !important;

    }
    .tips{
      :deep(.el-form-item__label){
        padding-bottom: 5px;
        display: flex;
      }
    }
    .assignee-label{
      font-size: 12px;
      line-height: 1.5;
      margin-bottom: 5px;
      &:before {
        content: "*";
        color: var(--el-color-danger);
        margin-right: 4px;
      }
    }
    .no-required{
      &:before {
        content: "";
        color: var(--el-color-danger);
        margin-right: 0px;
      }
    }
    .select-assignee{
      border: 1px solid #dcdfe6;
      border-radius: 4px;
      // flex: 1;
      padding: 0 6px;
      margin-bottom: 16px;
      .assignee-item{
        :deep(.el-form-item__label){
          display: none;
        }
        margin-bottom: 10px;
      }
      .assignee-title{
        width: 100%;
        .el-col-12{
          // display: flex;
          // justify-content: center;
          align-items: center;
          color: #333;
          font-size: 12px;
          display: flex;
          .el-icon{
            margin-right: 6px;
          }
        }
      }
      .el-radio-group{
        display: flex;
        width: 100%;
        .el-radio{
          width: 90px;
          margin-right: 22%;
          height: 26px;
          &:last-child{
            margin-left: 48%;
          }
        }
      }
      .el-checkbox-group{
        width: 100%;
        .el-checkbox{
          width: 90px;
          margin-right: 22%;
          height: 26px;
          &:last-child{
            margin-left: 48%;
          }
        }
      }
    }
    :deep(.el-radio__label){
      font-size: 12px !important;
    }
    :deep(.el-checkbox__label){
      font-size: 12px !important;
    }
    .abnormal_type{
      :deep(.el-radio) {
        margin-right: 60%;
      }
    }
    .el-radio{
      height: 26px !important;
    }
    .abnormal_user{
      :deep(.el-form-item__label){
        display: none;
      }
      :deep(.el-form-item__content){
        padding-left: 24px;
        .abnormal_user_tip{
          line-height: 1.5;
          color: #696969;
        }
        .el-form-item__error{
          left: 24px;
        }
      }
    }
    :deep(.el-button--small){
      --el-button-size: 20px
    }
  }
</style>
<style lang="scss">
  .gw-drawer{
    // position: inherit !important;
    inset: 0 0 0 calc(100% - 400px) !important;
    width: 400px;
    right: 0 !important;
    .el-drawer{
      width: 400px !important;
      .el-drawer__header{
        padding-top: 100px;
        margin-bottom: 20px;
        .el-drawer__title{
          color: #404041;
          font-size: 12px;
          font-weight: 600;
        }
      }
      .el-drawer__body{
        padding-top: 0;
      }
    }
  }
</style>
