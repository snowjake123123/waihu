<template>
  <el-row style="width:100%">
    <el-select
      v-model="modelV"
      :multiple="multiple"
      filterable
      :clearable="!multiple ? true : false"
      :remote="remote"
      class="gw-select"
      popper-class="gw-select-content"
      :disabled="disabled"
      :placeholder="placeholder"
      :filter-method="selectFilter"
      :teleported="teleported"
      @change="selectChange"
      @focus="selectFocus"
      @blur="selectBlur"
      @visible-change="visibleChange"
    >
      <el-row v-if="columns.length > 0" class="gw-select-header">
        <el-col v-for="(item, index) in columns" :key="index" :span="count" class="col" :class="columns.length > 1 ? 'center' : ''" :style="item.show ? 'display:none' : ''">
          {{ item.label }}
          <span v-if="index !== columns.length - 1"></span>
        </el-col>
      </el-row>
      <el-scrollbar max-height="200px">
        <el-option v-for="item in optionsComputed" :key="item[value]" :label="handleLabel(item)" :value="item[value]" :disabled="setDisable(item[value])">
          <el-row>
            <el-col v-for="itm in columns" :key="item[itm.value]" :span="count" class="line" :class="columns.length > 1 ? 'center' : ''" :title="item[itm.value]" :style="itm.show ? 'display:none' : ''">{{ item[itm.value] }}</el-col>
          </el-row>
        </el-option>
      </el-scrollbar>
    </el-select>
    <div class="gw-select-btn" :style="disabled ? 'cursor: no-drop;' : ''" @click="searchClick">
      <img v-if="isArchive" src="@/assets/images/input_search_icon.png" class="selct-search-Icon" style="width: 16px" />
      <el-icon v-else style="color: #a8abb2;">
        <Search />
      </el-icon>
    </div>
  </el-row>
</template>
<script setup>
import { isString, isArray } from '@/utils/validate'
import { Search } from '@element-plus/icons-vue'
import { watch } from 'vue'

const props = defineProps({
  modelValue: {
    type: [String, Array, Number],
    default: null
  },
  text: {
    type: [String, Number],
    default: null
  },
  // 是否多选
  multiple: {
    type: Boolean,
    default: false
  },
  // 数据项
  data: {
    type: Array,
    default() {
      return []
    },
    required: true
  },
  // table 标题
  tableTitle: {
    type: String,
    default: '',
  },
  // 禁用数据ids
  disableIds: {
    type: Array,
    default() {
      return []
    }
  },
  placeholder: {
    type: String,
    default: '请选择'
  },
  /**
    * 数据列
    * 格式：
    * [{ label: '', value: '' }]
    */
  columns: {
    type: Array,
    default() {
      return []
    }
  },
  // 对应el-option value属性
  value: {
    type: String,
    default: '',
  },
  /**
    * String 对应el-option label属性
    * Array el-option label为多个字段使用-拼接
    */
  label: {
    type: [String, Array],
    default: ''
  },
  // 是否禁用
  disabled: {
    type: Boolean,
    default: false
  },
  clearable: {
    type: Boolean,
    default: false
  },
  isSearch: {
    type: Boolean,
    default: false
  },
  tablecolumn: {
    type: Array,
    default() {
      return []
    }
  },
  // 是否支持远程搜索
  remote: {
    type: Boolean,
    default: false
  },
  isArchive: {
    type: Boolean,
    default: false
  },
  alias: {
    type: [String, Array],
    default: '',
  },
  isUser: {
    type: Boolean,
    default: false
  },
  // 不显示的length
  noneLength: {
    type: Number,
    default: 0
  },
  teleported: {
    type: Boolean,
    default: true
  }
})
const emits = defineEmits(['onChange', 'update:modelValue', 'getPopupPageList', 'update:text', 'search', 'getData', 'visibleChange'])
const count = computed(() => Math.round(24 / (props.columns.length - props.noneLength)))
const modelV = computed({
  get: () => {
    const val = props.modelValue
    if (val === null) {
      return props.multiple ? [] : undefined
    }
    return val
  },
  set: (val) => emits('update:modelValue', val)
})
const modelN = computed({
  get: () => props.text,
  set: (val) => emits('update:text', val)
})
const options = ref([])
const inputVal = ref('')
const optionsComputed = computed(() => {
  return options.value.length === 0 && !inputVal.value ? props.data : options.value
})

watch(() => props.modelValue, newVal => {
  if (!newVal) {
    modelN.value = null
  }
})

watch(() => props.alias, newVal => {
  if(props.data.length===0) aliasFilter(newVal)
})

const aliasFilter = (newVal) =>{
  if (newVal) {
    options.value = []
    const label = isArray(props.label)?props.label[0]:props.label
    if (isString(newVal)) {
      options.value = [{
        [label]: props.alias,
        [props.value]: props.modelValue
      }]
    } else if (isArray(newVal)) {
      newVal.forEach((item, index)=>{
        options.value.push({
          [label]: item,
          [props.value]: props.modelValue[index]
        })
      })
    }
  }
}

onMounted(()=>{
  aliasFilter(props.alias)
})

// 设置禁用数据
function setDisable(id) {
  if (props.disableIds && props.disableIds.length > 0) {
    return props.disableIds.indexOf(id) !== -1
  }
}

// 选中
const selectChange = (val) => {
  modelV.value = val
  options.value = [...props.data]
  if (!props.multiple) {
    const obj = props.data.find(i => i[props.value] === val)
    if (typeof obj !== 'undefined') {
      modelN.value = obj[props.label]
    } else {
      modelN.value = ''
    }
  }
  emits('onChange', val)
}

// 自定义筛选规则
const selectFilter = (val) => {
  inputVal.value = val
  if (val) {
    const arr = props.columns.map(i => i.value)
    const array = []
    props.data.forEach(item => {
      let flag = false
      for (let i = 0; i < arr.length; i++) {
        let element = item[arr[i]] + ''
        element = element.toLocaleLowerCase()
        if (element.includes(val.toLocaleLowerCase())) {
          flag = true
          continue
        }
      }
      if (flag) {
        array.push(item)
        flag = false
      }
    })
    options.value = array
  } else {
    options.value = [...props.data]
  }
}

// 筛选输入框聚焦
const selectFocus = () => {
  emits('getData')
  options.value = [...props.data]
}

// 筛选框失去焦点
const selectBlur = () => {
  inputVal.value = ''
}
const visibleChange = (val) => {
  if (props.isUser) {
    emits('visibleChange', val)
  }
}
// 处理label显示
const handleLabel = (item) => {
  const label = props.label
  if (isString(label)) {
    return item[label] || ''
  }
  if (isArray(label)) {
    const array = []
    label.forEach(it => {
      if (item[it]) {
        array.push(item[it])
      }
    })
    return array.join('-') || ''
  }
  return ''
}

// 搜索按钮点击
const searchClick = () => {
  emits('search')
}
</script>
<style lang="scss" scoped>
@import '@/assets/styles/dept.scss';
  .common-select {
    .head {
      background: #EDF4FC;
      color: #404041;
      height: 40px;
      line-height: 40px;
      font-size: 14px;
      margin-top: -6px;
      padding: 0 20px;
      .col {
        word-break:keep-all;
        white-space:nowrap;
        overflow:hidden;
        text-overflow:ellipsis;
      }
      span{
        float: right;
        height: 22px;
        background: #dcdfe6;
        width: 1px;
        margin-top: 10px;
      }
    }
    .center {
      text-align: center;
    }
    .line {
      word-break:keep-all;
      white-space:nowrap;
      overflow:hidden;
      text-overflow:ellipsis;
      padding: 0 5px;
    }
  }
  :deep(.el-radio-group  ){
    display: flex;
    .el-radio{
      height: 16px;
      line-height: 16px;
    }
  }

</style>
