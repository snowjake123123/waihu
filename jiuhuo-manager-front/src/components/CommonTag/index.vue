<template>
  <div class="commontag">
    <el-tag
      v-if="itemComputed"
      :type="itemComputed.type || ''"
      effect="light"
      round
      :style="{ backgroundColor: itemComputed.color && itemComputed.color.backgroundColor, color: itemComputed.color && itemComputed.color.color }"
    >
      {{ itemComputed.name || itemComputed.label || '' }}
    </el-tag>
    <span v-else></span>
  </div>
</template>
<script setup>
const props = defineProps({
  /**
   * 可选的类型
   * 数据结构：[{ name: '', value: 0, type: '', color: { backgroundColor: '', color: '' } }]
   * 注：type类型包含''、success、info、danger、warning五类，默认主题色，不在四类之中可使用color自定义颜色
   */
  data: {
    type: Array,
    default() {
      return []
    }
  },
  /**
   * 从接口获取的状态值
   */
  value: {
    type: [String, Number, Boolean],
    default: null
  }
})

const itemComputed = computed(() => {
  let val = undefined
  if (typeof props.value === 'boolean') {
    val = props.value
  } else {
    val = parseInt(props.value)
  }
  const arr = props.data.filter(i => typeof i.value === 'boolean' ? i.value === val : parseInt(i.value) === val)

  return arr.length > 0 ? arr[0] : null
})
</script>
<style lang="scss" scoped>
  .commontag {
    :deep(.el-tag--light) {
      border: none;
      min-width: 64px;
      height: 26px;
    }
    :deep(.el-tag--default) {
      background-color: #EBF5FF;
      color: #61AAFF;
    }
    :deep(.el-tag--success) {
      background-color: #e7f8e0;
      color: #70D445;
    }
    :deep(.el-tag--warning) {
      background-color: #fff4e1;
      color: #FDAA02;
    }
    :deep(.el-tag--danger) {
      background-color: #fff3f3;
      color: #FF5A59;
    }
  }
</style>
