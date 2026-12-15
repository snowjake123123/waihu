<template>
  <el-input
    v-model="modelV"
    :placeholder="placeholder"
    :maxlength="maxlengthComputed"
    :disabled="disabled"
    :show-word-limit="showWordLimit"
    :input-style="inputStyle"
    :class="{ 'no-border': noBorder }"
    @input="inputInput"
    @blur="inputBlur"
    @change="inputChange"
    @focus="inputFocus"
  >
    <template v-if="append" #append>
      <slot name="append"></slot>
    </template>
    <template v-if="prepend" #prepend>
      <slot name="prepend" />
    </template>
  </el-input>
</template>
<script setup>

// 枚举
// const enumObj = {
//   'text': null, // 默认，无任何限制
//   'chinese': /[^\u4e00-\u9fa5]/g, // 限制只能输入中文
//   'chinese-name': /[^\u4e00-\u9fa50-9]/g, // 限制只能输入中文、数字
//   'not-chinese': /[\u4e00-\u9fa5]/g, // 限制只能输入非中文
//   'english': /[^a-zA-Z]/g, // 限制只能输入英文字母
//   'english-name': /[^a-zA-Z\s\d',]/g, // 限制只能输入英文字母、空格、数字、,和'
//   'chinese-english': /[^\u4e00-\u9fa5a-zA-Z0-9\s]/g, // 限制只能输入中文、英文、数字(排除特殊字符)
//   'number': /[^0-9]/g, // 限制只能输入数字
//   'not-number': /[0-9]/g, // 限制只能输入非数字
//   'decimal-number': /[^0-9.]/g, // 限制只能输入带小数点的数字
//   'day-number': /^0|[^0-9]/g, // 限制只能输入数字，且首位不可为0
//   'landline': /[^0-9-]/g, // 固定座机-限制只能输入数字和-
//   'telephone': /^0|[^0-9]/g, // 手机号-限制只能输入数字，且首位不可为0
//   'email': /[^a-zA-Z0-9@._]/g, // 邮箱-限制只能输入英文字母、数字、@和.
//   'usual': /[^a-zA-Z0-9]/g, // 常规-限制只能输入英文字母、数字
//   'credit-code': /[^A-Z0-9]/g, // 限制只能输入大写英文字母，数字
//   'code': /[^a-zA-Z0-9-]/g, // 限制只能输入英文字母、数字和-
// }

const enumObj = {
  'text': null, // 默认，无任何限制
  'chinese': null, // 限制只能输入中文
  'chinese-name': null, // 限制只能输入中文、数字
  'not-chinese': /[\u4e00-\u9fa5]/g, // 限制只能输入非中文
  'english': null, // 限制只能输入英文字母
  'english-name': null, // 限制只能输入英文字母、空格、数字、,和'
  'chinese-english': null, // 限制只能输入中文、英文、数字(排除特殊字符)
  'number': /[^0-9]/g, // 限制只能输入数字
  'not-number': null, // 限制只能输入非数字
  'decimal-number': /[^0-9.]/g, // 限制只能输入带小数点的数字
  'day-number': /^0|[^0-9]/g, // 限制只能输入数字，且首位不可为0
  'landline': null, // 固定座机-限制只能输入数字和-
  'telephone': null, // 手机号-限制只能输入数字，且首位不可为0
  'email': null, // 邮箱-限制只能输入英文字母、数字、@和.
  'usual': null, // 常规-限制只能输入英文字母、数字
  'credit-code': null, // 限制只能输入大写英文字母，数字
  'code': null, // 限制只能输入英文字母、数字和-
  'remove-spaces': /[\u4E00-\u9FA5\s]/g,
  'code-rule': /[^a-zA-Z\s\d]/g, // 限制只能输入英文字母、数字、空格
  'bill-code': /[^a-zA-Z\s\d\-.:]/g, // 限制只能输入英文字母、数字、空格、-、.、:
}
/**
 * 用法示例：
 *  <CustomInput v-model="xxx" type="chinese" maxlength="50" placeholder="请输入" />
 */
const props = defineProps({
  modelValue: {
    type: [String, Number],
    default: ''
  },
  // 输入框类型，可选值如上枚举
  type: {
    type: String,
    default: 'text',
  },
  // 最大长度(手机号默认11，固定电话默认12，其它默认100)
  maxlength: {
    type: [String, Number],
    default: 100
  },
  // 占位符
  placeholder: {
    type: String,
    default: ''
  },
  // 是否禁用
  disabled: {
    type: Boolean,
    default: false
  },
  // 是否显示前缀
  prepend: {
    type: Boolean,
    default: false
  },
  // 是否显示后缀
  append: {
    type: Boolean,
    default: false
  },
  // 是否显示统计数字
  showWordLimit: {
    type: Boolean,
    default: false
  },
  // style
  inputStyle: {
    type: [String, Object],
    default: () => {
      return {}
    }
  },
  noBorder: {
    type: Boolean,
    default: false
  },
})
const emits = defineEmits(['input', 'blur', 'focus', 'change', 'update:modelValue'])

const modelV = computed({
  get: () => props.modelValue,
  set: (val) => emits('update:modelValue', val)
})
const maxlengthComputed = computed(() => {
  const type = props.type
  if (type === 'landline') {
    return 20
  } else if (type === 'telephone') {
    return 11
  } else if (type === 'bill-code') {
    return 50
  }
  return props.maxlength || 100
})

const inputInput = (value) => {
  value = value.replace(/(^\s*)/g, '') // 清除前面的空格
  emits('input', value)
  const keys = Object.keys(enumObj)
  if (!keys.includes(props.type) || props.type === 'text') {
    return
  }
  const reg = enumObj[props.type]
  if (reg) {
    value = value.replace(reg, '')
    modelV.value = value
  }
}

const inputBlur = (event) => {
  const value = event.target.value
  // value = value.replace(/(\s*$)/g, '') // 清除后面空格
  if (value) {
    modelV.value = value.trim()
  } else {
    modelV.value = value
  }
  emits('blur', value)
}

const inputFocus = () => {
  emits('focus')
}

const inputChange = (value) => {
  emits('change', value)
}
</script>
<style lang="scss" scoped>
.no-border {
  :deep(.el-input__inner) {
    box-shadow: none;
    width: 220px;
  }
}
</style>
