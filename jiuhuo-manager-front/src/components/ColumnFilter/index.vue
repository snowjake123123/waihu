<template>
  <el-popover ref="popoverRef" trigger="click" placement="bottom">
    <div class="content">
      <div v-if="title" class="title">{{ title }}</div>
      <!-- 全部 -->
      <el-scrollbar :style="filterList.length > 9 ? 'height:200px' : 'auto'" v-if="filterList.length > 0">
        <el-checkbox v-if="hasAllObj.hasAll" v-model="allCheck" @change="checkChange">{{ hasAllObj.name }}</el-checkbox>
        <el-checkbox-group v-if="isCheckbox" v-model="value">
          <el-checkbox v-for="(item, index) in filterList" :key="index" :label="item.value">{{ item.name || item.label || '' }}</el-checkbox>
        </el-checkbox-group>
        <el-radio-group v-else v-model="value">
          <el-radio v-for="(item, index) in filterList" :key="index" :label="item.value" style="width:100%">{{ item.name || item.label || '' }}</el-radio>
        </el-radio-group>
      </el-scrollbar>
      <div :class="{'singleBtnStyle': hasClearBtn, 'defaultStyle': !hasClearBtn }">
        <el-button v-show="!hasClearBtn" size="small"  @click="clear">清空</el-button>
        <el-button size="small" type="primary" @click="confirm">确认</el-button>
      </div>
    </div>
    <template #reference>
      <el-icon class="filterIcon" :class="visible ? '' : 'hidden'" @click="changeVisible">
        <Filter />
      </el-icon>
    </template>
  </el-popover>
</template>

<script setup>
import { isArray } from '@/utils/validate'
import { Filter } from '@element-plus/icons-vue'

const props = defineProps({
  selectValue: {
    type: [String, Number, Boolean, Array],
    default: undefined
  },
  selectList: {
    type: Array,
    default() {
      return []
    }
  },
  // 是否多选
  isCheckbox: {
    type: Boolean,
    default: false
  },
  // 是否显示清空按钮
  hasClearBtn: {
    type: Boolean,
    default: false
  },
  title: {
    type: String,
    default: ''
  }
})

const emits = defineEmits(['clear', 'confirm', 'update:selectValue', 'onChange', 'onClick'])

// 处理包含全部
const filterList = computed(() => {
  return props.selectList.filter(i => i.value !== 'all')
})
const hasAllObj = computed(() => {
  const obj = props.selectList.find(i => i.value === 'all')
  return obj ? { name: obj.name, hasAll: true } : { name: '', hasAll: false }
})

const value = computed({
  get: () => props.selectValue,
  set: (val) => {
    if (isArray(val) && val.length === filterList.value.length) {
      allCheck.value = true
    } else {
      allCheck.value = false
    }
    emits('update:selectValue', val)
  }
})
watch(value, val => {
  if (isArray(val) && val.length === 0) {
    allCheck.value = false
  }
})
const popoverRef = ref()
const visible = ref(false)
const allCheck = ref(false) // 全部是否选中

// 漏斗切换显示隐藏
function changeVisible() {
  visible.value = !visible.value
  if (visible.value) {
    emits('onClick')
  }
}

// 全部checkbox选中
const checkChange = (val) => {
  if (val) {
    value.value = filterList.value.map(i => i.value)
  } else {
    value.value = []
  }
}

// 清空
function clear() {
  if (isArray(props.selectValue)) {
    value.value = []
  } else {
    value.value = null
  }
  emits('clear')
  emits('onChange')
  visible.value = false
  popoverRef.value.hide()
}

// 确定
function confirm() {
  emits('confirm')
  emits('onChange')
  visible.value = false
  popoverRef.value.hide()
}
</script>

<style lang="scss" scoped>
.filterIcon {
  cursor: pointer;
  position: relative;
  top: 3px;
}
.is-leaf :hover {
  .hidden {
    display: inline-flex;
  }
}

.defaultStyle {
  display: flex;
  justify-content: space-between;
  margin-top: 8px;
}

.singleBtnStyle {
  text-align: right;
}
// .hidden {
//   display: none;
// }
.content {
  margin: -12px;
  padding: 12px;
}
:deep(.el-checkbox-group){
  .el-checkbox{
    display: flex;
    margin-right: 0;
  }
}
.title{
  color: #404041;
  font-weight: bold;
  margin-bottom: 5px;
}
</style>
