

<template>
  <div class="advanced">
    <el-input
      v-model="searchValue"
      :placeholder="placeholder"
      style="width: 450px;"
      @keyup.enter="baseSearch"
      @input="onSearchFilter"
    >
      <template #append>
        <el-button :icon="Search" class="search-btn" title="搜索" @click="baseSearch"></el-button>
      </template>
    </el-input>
  </div>
</template>
<script setup>

import { Search } from '@element-plus/icons-vue'
import { useDebounceFn } from '@vueuse/core'

defineProps({
  inputStyle: {
    type: Object,
    require: false,
    default: () => {
      return { width: '530px' }
    }
  },
  placeholder: {
    type: String,
    require: false,
    default: ''
  }

})

const searchValue = ref('')
const emits = defineEmits(['search', 'inputSearch'])

/**
 * 查询方法回调
 * @type {(function(): void)|*}
 */
const baseSearch = useDebounceFn(() => {
  const value = searchValue.value.replace(/(^\s*)/g, '')
  emits('search', value)
}, 300)

/**
 * 清空后的回调
 * @type {(function(): void)|*}
 */
const onSearchFilter = useDebounceFn(() => {
  const value = searchValue.value.replace(/(^\s*)/g, '')
  emits('inputSearch', value)
}, 300)

// const searchClear = () => { searchValue.value = '' }
defineExpose({ searchValue })
</script>
<style lang="scss" scoped>
.advanced{
  display: flex;
  align-items: center;
  background-color: #fff;
  padding: 5px 20px 15px 0;
  :deep(.el-input__inner) {
    line-height: 28px;
    height: 28px;
  }
  :deep(.el-input-group__append) {
    padding: 0 10px;
  }
  .search-btn {
    height: 28px;
    line-height: 28px;
    padding: 0 0;
    margin: 0 0;
    display: block;
  }
}
</style>
