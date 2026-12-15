<template>
  <el-input
    ref="inputRef"
    :model-value="modelValue"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    @input="handleInput"
    @blur="handleBlur"
    @change="handleChange"
    @focus="handleFocus"
  />
</template>
<script setup name="AmountInput">
import { ref } from 'vue'
import Decimal from 'decimal.js'

/**
 * 金额/小数输入框（只能输入数字，默认最多两位小数）
 *
 * 特性：
 * 1. 只能输入数字和小数点，其它字符（字母、汉字、符号、空格等）直接被过滤，输入不进去
 * 2. 小数位默认最多 2 位，可通过 precision 调整；自动去掉多余的前导 0 和重复的小数点
 * 3. 支持 min / max：超出范围的输入直接不生效（大于或小于都输入不进去），
 *    失焦时若值仍小于 min / 大于 max，自动纠正为 min / max
 * 4. 性能：校验不通过时不向父组件发送任何更新，由 el-input 自身的受控机制
 *    把输入框还原为上一次合法值（不操作 DOM、不触发多余渲染）；无任何 watch
 *
 * 用法示例：
 *  <AmountInput v-model="price" :min="0" :max="99999999" placeholder="请输入" clearable />
 *
 * 说明：
 * - 失焦时用 decimal.js 四舍五入补齐 precision 位小数（123 -> 123.00）
 * - 输入过程存在 "5." 这类中间态，组件向外抛出的是字符串，提交时可自行 Number() 转换
 * - 外部通过 v-model 赋值不做拦截（只拦截用户的输入行为）
 */
const props = defineProps({
  // v-model 绑定值
  modelValue: {
    type: [String, Number],
    default: ''
  },
  // 最小值，小于该值输入不生效，失焦时自动纠正为最小值
  min: {
    type: [Number, String],
    default: undefined
  },
  // 最大值，大于该值输入不生效，失焦时自动纠正为最大值
  max: {
    type: [Number, String],
    default: undefined
  },
  // 小数位数，默认 2 位
  precision: {
    type: [Number, String],
    default: 2
  },
  placeholder: {
    type: String,
    default: ''
  },
  disabled: {
    type: Boolean,
    default: false
  },
  clearable: {
    type: Boolean,
    default: false
  }
})

const emits = defineEmits(['update:modelValue', 'input', 'change', 'blur', 'focus'])

const inputRef = ref(null)
// 最近一次对外提交的值，用于 change 事件
let latestValue = String(props.modelValue ?? '')

const toNum = (v) => {
  if (v === undefined || v === null || v === '') return null
  const n = Number(v)
  return Number.isFinite(n) ? n : null
}

// 清洗：只保留数字和小数点，小数点只保留第一个，小数位超出 precision 直接截断
const sanitize = (raw) => {
  let s = String(raw ?? '').replace(/[^\d.]/g, '')
  const dotIndex = s.indexOf('.')
  if (dotIndex > -1) {
    s = s.slice(0, dotIndex + 1) + s.slice(dotIndex + 1).replace(/\./g, '')
    const precision = Math.max(0, Number(props.precision) || 0)
    if (s.length - dotIndex - 1 > precision) {
      s = s.slice(0, dotIndex + 1 + precision)
    }
  }
  // 多余的前导 0 去掉（"00" -> "0"，"01" -> "1"）
  s = s.replace(/^0+(?=\d)/, '')
  return s
}

// 范围校验：返回 false 表示本次输入不生效
const checkRange = (s) => {
  if (s === '') return true
  const n = parseFloat(s)
  if (Number.isNaN(n)) return true
  const max = toNum(props.max)
  if (max !== null && n > max) return false
  const min = toNum(props.min)
  if (min !== null && n < min) {
    // 还没输完整（无小数点或小数位未满）时放行，否则永远输不出大于 min 的数；
    // 小数位已满还小于 min，说明不可能再变大，直接拦截
    const dotIndex = s.indexOf('.')
    const precision = Math.max(0, Number(props.precision) || 0)
    return dotIndex === -1 || s.length - dotIndex - 1 < precision
  }
  return true
}

const handleInput = (raw) => {
  const s = sanitize(raw)
  if (!checkRange(s)) {
    // 不向父组件发任何更新，el-input 会在 nextTick 后把输入框还原为上一次合法值
    return
  }
  if (s !== String(props.modelValue ?? '')) {
    emits('update:modelValue', s)
  }
  latestValue = s
  emits('input', s)
}

// 失焦规范化：去前导 0、去末尾小数点、补前导 0，超范围纠正为 min / max，
// 最后用 decimal.js 四舍五入补齐 precision 位小数（如 123 -> 123.00）
const handleBlur = () => {
  let s = String(props.modelValue ?? '').trim()
  if (s !== '') {
    s = s.replace(/^0+(?=\d)/, '')
    s = s.replace(/\.$/, '')
    if (s.startsWith('.')) s = '0' + s
    const n = parseFloat(s)
    if (!Number.isNaN(n)) {
      const max = toNum(props.max)
      const min = toNum(props.min)
      let num = n
      if (max !== null && num > max) num = max
      else if (min !== null && num < min) num = min
      const precision = Math.max(0, Number(props.precision) || 0)
      s = new Decimal(num).toFixed(precision, Decimal.ROUND_HALF_UP)
    }
  }
  if (s !== String(props.modelValue ?? '')) {
    emits('update:modelValue', s)
  }
  latestValue = s
  emits('blur', s)
}

const handleChange = () => {
  emits('change', latestValue)
}

const handleFocus = () => {
  emits('focus')
}

defineExpose({
  focus: () => inputRef.value?.focus(),
  blur: () => inputRef.value?.blur(),
  select: () => inputRef.value?.select()
})
</script>
