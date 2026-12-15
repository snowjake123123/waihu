<template>
  <div class="node-content" :class="{inline: !showComputed && item.menuType !== 1, pl18:item.level > 1}">
    <div class="parent">
      <el-icon class="icon pointer" @click="iconClick(item)">
        <template v-if="showComputed">
          <CaretRight v-if="item.fold" />
          <CaretBottom v-else />
        </template>
      </el-icon>
      <span v-if="item.permission === 'group_advanced' || item.permission === 'group_basic' || item.permission === 'group_limitation'" class="advanced baseBtn">{{ item.menuName }}</span>
      <el-checkbox
        v-else
        :model-value="item.checked"
        :disabled="item.disabled"
        :class="{ w200: operateShow(item) }"
        @change="checkboxChange($event, item)"
      >
        <template #default>
          <span
            :class="{
              bold: item.menuType === 1 || item.menuType === 3,
            }">{{ item.menuName }}</span>
        </template>
      </el-checkbox>
      <el-button
        v-if="operateShow(item) && item.isHasFieldScheme === 1"
        size="small"
        type="primary"
        @click.stop="fieldScopeClick(item)"
      >字段权限</el-button>
    </div>
    <div v-if="showComputed" :style="item.fold ? 'display: none;' : 'display: block;'">
      <TreeNode
        v-for="itm in item.children"
        :key="itm.menuId"
        :item="itm"
        @field-click="fieldScopeClick"
        @check-change="checkboxChange"
      />
    </div>
  </div>
</template>
<script setup>
import { CaretRight, CaretBottom } from '@element-plus/icons-vue'

const props = defineProps({
  item: {
    type: Object,
    default: () => {
      return {}
    }
  }
})
const showComputed = computed(() => {
  return props.item.children && props.item.children.length > 0
})
const emits = defineEmits(['fieldClick', 'dataClick', 'checkChange'])

// 操作按钮是否显示
const operateShow = (row) => {
  let flag = false
  if (row.children && row.children.length > 0) {
    const item = row.children[0]
    flag = item.menuType === 3
  }
  return (row.menuType === 1 && !flag) || row.menuType === 3
}

// checkbox值变更
const checkboxChange = (val, data) => {
  emits('checkChange', val, data)
}

// 折叠收起子集
const iconClick = (data) => {
  data.fold = !data.fold
}

// 字段权限点击
const fieldScopeClick = (data) => {
  emits('fieldClick', data)
}
</script>
<style lang="scss" scoped>
.node-content {
  .parent {
    display: flex;
    align-items: center;
    padding-right: 5px;
    height: 36px;
  }
  .parent:hover {
    background-color: #f5f7fa;
  }
  .icon {
    padding: 6px;
    box-sizing: content-box;
    color: #a8abb2;
    font-size: 12px;
  }
  .w200 {
    width: 200px;
  }
  .pl18 {
    padding-left: 18px;
  }
  .bold {
    font-weight: 700;
  }
  .baseBtn {
    color: #999;
  }
  .advanced {
    font-size: 14px;
  }
}
.inline {
  display: inline-block;
}
</style>
