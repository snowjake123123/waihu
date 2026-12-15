<!-- eslint-disable vue/no-mutating-props -->
<!-- 表格下拉选择：下拉展示多列数据，右侧搜索图标打开弹窗（搜索、分页、单选/多选） -->
<template>
  <div class="select-container">
    <!-- 下拉选择 -->
    <el-select
      v-model="modelV"
      :multiple="multiple"
      filterable
      :fit-input-width="true"
      :clearable="clearable"
      :filter-method="filterMethod"
      class="gw-select"
      popper-class="gw-select-content"
      :disabled="disabled"
      :placeholder="placeholder"
      @focus="selectFocus"
      @change="selectChange"
    >
      <el-row v-if="columns.length > 0" class="gw-select-header">
        <el-col
          v-for="(item, index) in columns"
          :key="index"
          :span="count"
          :class="columns.length > 1 ? 'center' : ''"
        >
          {{ item.label }}
        </el-col>
      </el-row>
      <el-scrollbar max-height="200px">
        <el-option
          v-for="item in optionsComputed"
          :key="item[value]"
          :label="handleLabel(item)"
          :value="item[value]"
          :disabled="setDisable(item[value])"
        >
          <el-row>
            <el-col
              v-for="itm in columns"
              :key="item[itm.value]"
              :span="count"
              :class="columns.length > 1 ? 'center' : ''"
              :title="item[itm.value]"
            >{{ item[itm.value] }}</el-col>
          </el-row>
        </el-option>
      </el-scrollbar>
    </el-select>
    <!-- 打开选择弹窗 -->
    <div class="gw-select-btn" :style="disabled ? 'cursor: no-drop;' : ''" @click="openTable()">
      <img :src="inputSearchIcon" style="width: 16px" alt="" />
    </div>
    <!-- 表格选择弹窗 -->
    <el-dialog
      v-model="isShow"
      class="gw-dialog"
      :width="height > 900 ? '60%' : '75%'"
      :close-on-click-modal="true"
      :destroy-on-close="true"
      append-to-body
      :title="`选择：${tableTitle}`"
      @close="onClose"
    >
      <el-input
        v-if="isSearch"
        v-model="searchValue"
        :placeholder="placeholder || '请输入关键词'"
        style="padding-bottom: 10px;width: 260px"
        clearable
        @keyup.enter="onSearch(searchValue)"
        @input="onInput"
      >
        <template #suffix>
          <el-icon class="search-icon" @click="onSearch(searchValue)"><Search /></el-icon>
        </template>
      </el-input>
      <el-table
        ref="tableRef"
        :data="data"
        style="width: 100%"
        :height="height > 900 ? 450 : 250"
        border
        @row-click="rowClick"
        @selection-change="onSelectionChange"
      >
        <el-table-column v-if="multiple" type="selection" min-width="38" :resizable="false" />
        <el-table-column v-else width="48" :resizable="false">
          <template #default="scope">
            <el-radio-group v-model="radioVal">
              <el-radio :label="scope.row[value]" :disabled="setDisable(scope.row[value])"><span></span></el-radio>
            </el-radio-group>
          </template>
        </el-table-column>
        <el-table-column type="index" label="序号" width="55" :resizable="false">
          <template #default="scope">
            <span>{{ ((queryParams.pageNum || 1) - 1) * (queryParams.pageSize || 10) + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column
          v-for="(item, index) in tablecolumn"
          :key="item.value + index"
          :prop="item.value"
          :label="item.label"
          :width="item.width"
          show-overflow-tooltip
        >
          <template #default="scope">
            {{ scope.row[item.value] || '—' }}
          </template>
        </el-table-column>
      </el-table>
      <pagination
        v-show="total > 0"
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getPageList"
      />
      <template #footer>
        <div class="table-select-footer">
          <el-button @click="isShow = false">取消</el-button>
          <el-button type="primary" @click="onSubmitData">确定</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="TableSelect">
/* eslint-disable vue/no-mutating-props */
// queryParams 是父组件交出的查询参数对象，由本组件维护 pageNum/pageSize/keyword，
// 修改后通过 @get-popup-page-list 抛给父组件去请求，属于组件契约
import { computed, getCurrentInstance, nextTick, onMounted, ref, watch } from 'vue'
import { useDebounceFn, useWindowSize } from '@vueuse/core'
import { Search } from '@element-plus/icons-vue'
import { isArray, isString } from '@/utils/validate'
import inputSearchIcon from '@/assets/images/input_search_icon.png'

/**
 * 表格下拉选择组件
 *
 * 用法示例：
 *  <TableSelect
 *    v-model="infoForm.corporationId"
 *    :is-search="true"
 *    :data="suppliersList"
 *    table-title="供货商"
 *    placeholder="请选择供货商"
 *    :columns="[
 *      { label: '供货商编码', value: 'supplierCode', width: 150 },
 *      { label: '供货商名称', value: 'supplierName' }
 *    ]"
 *    :tablecolumn="[
 *      { label: '供货商编码', value: 'supplierCode', width: 150 },
 *      { label: '供货商名称', value: 'supplierName' }
 *    ]"
 *    :query-params="supplierParams"
 *    :total="suppliersTotal"
 *    value="supplierId"
 *    label="supplierName"
 *    @on-change="supplierChange"
 *    @get-popup-page-list="getAllSupplierPageList"
 *  />
 *
 * 说明：
 * - 下拉和弹窗表格的数据都来自 :data，由父组件负责请求：
 *   组件修改 queryParams（pageNum/pageSize/keyword）后通过 @get-popup-page-list 抛出，
 *   父组件用该参数请求接口并更新 :data 与 :total（建议父组件直接替换自己的 params 对象）
 * - @on-change 抛出选中的 value：单选为 id，多选为数组；父组件可在 :data 中反查整行数据
 * - alias：编辑回显用，传名称字符串（或数组）即可在下拉中回显，无需先请求数据
 * - 点击下拉框、输入筛选、弹窗打开/翻页/搜索/关闭时都会触发 @get-popup-page-list
 */
const props = defineProps({
  // 选中值：单选为 value 字段值，多选为数组
  modelValue: {
    type: [String, Array, Number],
    default: null
  },
  // 数据项
  data: {
    type: Array,
    default() {
      return []
    },
    required: true
  },
  // table 标题（弹窗标题、提示语使用）
  tableTitle: {
    type: String,
    default: '',
    required: true
  },
  // 是否启用弹窗内的搜索框
  isSearch: {
    type: Boolean,
    default: false
  },
  /**
   * 下拉展示列
   * 格式：[{ label: '', value: '' }]
   */
  columns: {
    type: Array,
    default() {
      return []
    }
  },
  /**
   * 弹窗表格列
   * 格式：[{ label: '', value: '', width: 150 }]
   */
  tablecolumn: {
    type: Array,
    default() {
      return []
    }
  },
  // 对应 el-option 的 value 字段
  value: {
    type: String,
    default: ''
  },
  /**
   * String：对应 el-option 的 label 字段
   * Array：多个字段用 - 拼接作为 label
   */
  label: {
    type: [String, Array],
    default: ''
  },
  // 查询参数（pageNum/pageSize/keyword 由组件维护）
  queryParams: {
    type: Object,
    default() {
      return {}
    }
  },
  // 总条数
  total: {
    type: [Number, String],
    default: 0
  },
  // 是否多选
  multiple: {
    type: Boolean,
    default: false
  },
  // 禁用数据（value 集合，选中的行置灰不可选）
  disableIds: {
    type: Array,
    default() {
      return []
    }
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
  placeholder: {
    type: String,
    default: ''
  },
  // 循环使用时的索引，会随 @get-popup-page-list / @on-change 一起抛出
  itemIndex: {
    type: Number,
    default: 0
  },
  // 编辑回显：下拉无数据时用 alias（名称）+ modelValue（id）临时构造回显项
  alias: {
    type: [String, Array],
    default: ''
  },
})

const emits = defineEmits(['update:modelValue', 'onChange', 'getPopupPageList'])

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()

const tableRef = ref(null)
const isShow = ref(false)
const radioVal = ref('')
const checkVal = ref([])
const searchValue = ref('')
// 编辑回显时临时构造的下拉项
const options = ref([])

const count = computed(() => (props.columns.length ? Math.round(24 / props.columns.length) : 24))
const modelV = computed({
  get: () => props.modelValue,
  set: (val) => emits('update:modelValue', val)
})
const optionsComputed = computed(() => (options.value.length ? options.value : props.data))

onMounted(() => {
  aliasFilter(props.alias)
})
watch(() => props.data, () => {
  radioVal.value = ''
  checkVal.value = []
})
watch(() => props.alias, (newVal) => {
  if (!newVal) return
  const state = props.data.some(item => item[props.value] === props.modelValue)
  if (props.data.length === 0 || !state) {
    aliasFilter(newVal)
  } else {
    options.value = []
  }
})

// 根据 alias（名称）和 modelValue（id）构造回显项
const aliasFilter = (newVal) => {
  if (!newVal) return
  options.value = []
  const label = isArray(props.label) ? props.label[0] : props.label
  if (isString(newVal)) {
    options.value = [{
      [label]: props.alias,
      [props.value]: props.modelValue
    }]
  } else if (isArray(newVal)) {
    newVal.forEach((item, index) => {
      options.value.push({
        [label]: item,
        [props.value]: props.modelValue[index]
      })
    })
  }
}

// 设置禁用
function setDisable(id) {
  if (props.disableIds && props.disableIds.length > 0) {
    return props.disableIds.includes(id)
  }
  return false
}

// 下拉聚焦：重置条件并请求第一页
const selectFocus = () => {
  props.queryParams.keyword = ''
  props.queryParams.pageNum = 1
  options.value = []
  searchValue.value = ''
  emits('getPopupPageList', props.queryParams, props.itemIndex)
}

// 下拉输入筛选（远程搜索）
const filterMethod = (val) => {
  props.queryParams.keyword = val
  emits('getPopupPageList', props.queryParams, props.itemIndex)
}

// 弹窗搜索（回车/点击搜索图标）
const onSearch = (value) => {
  const val = String(value ?? '').trim()
  if (val) {
    props.queryParams.keyword = val
    props.queryParams.pageNum = 1
    emits('getPopupPageList', props.queryParams, props.itemIndex)
  }
}
// 输入框清空时重新请求
const onInput = useDebounceFn((value) => {
  if (!String(value ?? '').trim()) {
    props.queryParams.keyword = ''
    props.queryParams.pageNum = 1
    emits('getPopupPageList', props.queryParams, props.itemIndex)
  }
}, 300)

// 分页
const getPageList = () => {
  emits('getPopupPageList', props.queryParams, props.itemIndex)
}

// 下拉选中
const selectChange = (val) => {
  modelV.value = val
  emits('onChange', val)
}

// 处理下拉 label 显示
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

// 打开弹窗
const openTable = () => {
  if (props.disabled) return
  isShow.value = true
  radioVal.value = ''
  checkVal.value = []
  props.queryParams.pageNum = 1
  props.queryParams.keyword = ''
  nextTick(() => {
    emits('getPopupPageList', props.queryParams, props.itemIndex)
  })
}

// 多选勾选
const onSelectionChange = (val) => {
  checkVal.value = val.map(item => item[props.value])
}

// 行单击选中
const rowClick = (row) => {
  if (setDisable(row[props.value])) return
  if (props.multiple) {
    tableRef.value.clearSelection()
    tableRef.value.toggleRowSelection(row)
  } else {
    radioVal.value = row[props.value]
  }
}

// 弹窗确定
const onSubmitData = () => {
  if (!props.multiple) {
    if (!radioVal.value) {
      proxy.$modal.msgWarning(`请选择${props.tableTitle}`)
      return
    }
  } else if (checkVal.value.length <= 0) {
    proxy.$modal.msgWarning(`请选择${props.tableTitle}`)
    return
  }
  const data = props.multiple ? checkVal.value : radioVal.value
  emits('update:modelValue', data)
  emits('onChange', data)
  isShow.value = false
}

// 弹窗关闭（点取消/遮罩/关闭按钮时重置条件并刷新列表）
const onClose = () => {
  if (!isShow.value) {
    return
  }
  isShow.value = false
  props.queryParams.keyword = ''
  searchValue.value = ''
  emits('getPopupPageList', props.queryParams, props.itemIndex)
}
</script>
<style scoped lang="scss">
.select-container {
  position: relative;
  width: 100%;

  .gw-select-btn {
    position: absolute;
    right: 0;
    top: 0;
    display: flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 30px;
    background-color: #f5f7fa;
    border: 1px solid #dcdfe6;
    border-left: 0;
    border-radius: 4px;
    border-top-left-radius: 0;
    border-bottom-left-radius: 0;
    cursor: pointer;
    text-align: center;
    z-index: 1;
  }

  :deep(.gw-select .el-input__wrapper) {
    border-top-right-radius: 0;
    border-bottom-right-radius: 0;
  }
  :deep(.gw-select .el-input__suffix) {
    right: 22px;

    .el-input__suffix-inner i:nth-child(1) {
      display: none !important;
    }
  }
  :deep(.gw-select .el-input__inner) {
    padding-right: 48px;
  }
  :deep(.gw-select .el-select__tags) {
    max-width: calc(100% - 48px) !important;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    word-break: keep-all;
  }

  .search-icon {
    cursor: pointer;
  }
}

.table-select-footer {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: flex-end;

  :deep(.el-button) {
    height: 30px;
    padding: 6px 15px;
    border-radius: 8px;
    font-size: 12px;
  }
}
</style>
