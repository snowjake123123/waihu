<template>
  <!-- 顶部操作栏 -->
  <div v-if="computedData.length > 0" class="">

    <div class="set-content">
      <span
        v-for="(item, index) in computedData"
        :key="item.id"
        class="item"

      >
        <span v-debounce="()=> onClickType(item.type)" class="flex">
          <template v-if="!item.children || item.children.length == 0">
            <el-icon
              v-if="item.icon"
              :size="18"
              color="#008FF4"
              class="firstIcon"
            >
              <DocumentAdd v-if="item.icon == 'DocumentAdd'" />
              <Plus v-if="item.icon == 'Plus'" />
              <Edit v-if="item.icon == 'Edit'" />
              <Pointer v-if="item.icon == 'Pointer'" />
              <Delete v-if="item.icon == 'Delete'" />
              <Remove v-if="item.icon == 'Remove'" />
              <FolderAdd v-if="item.icon == 'FolderAdd'" />
              <!-- <img
                v-if="item.icon == 'enable_icon'"
                :src="enableIcon"
                style="width: 18px"
              />
              <img
                v-if="item.icon == 'history_icon'"
                :src="historyIcon"
                style="width: 18px"
              />
              <img
                v-if="item.icon == 'batch_icon'"
                :src="batchIcon"
                style="width: 18px"
              /> -->
            </el-icon>
            <span> {{ item.name }}</span>
          </template>
          <template v-else>
            <el-dropdown>
              <span class="el-dropdown-link">
                {{ item.name }}
                <el-icon v-if="item.type === 'addProduct'" :size="12" :color="theme" class="ml3 pointer" style="margin-right: 10px;">
                  <DArrowRight />
                </el-icon>
                <el-icon v-else :size="12" color="#999">
                  <ArrowDown />
                </el-icon>
              </span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="item2 in item.children"
                    :key="item2.id"
                  >
                    <span v-debounce="()=> onClickType(item2.type)"> {{ item2.name }}</span>
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <span v-if="index != computedData.length - 1" class="solid"></span>
        </span>
      </span>
    </div>
  </div>
</template>

<script setup>
// import enableIcon from '@/assets/images/enable-icon.png'
// import historyIcon from '@/assets/images/history-icon.png'
// import batchIcon from '@/assets/images/batch_icon.png'
import { checkPermi } from '@/utils/permission'
import useSettingsStore from '@/store/modules/settings'

const settingsStore = useSettingsStore()
const theme = computed(() => settingsStore.theme)
const props = defineProps({
  // 数量限制
  data: {
    type: Array,
    default() {
      return []
    }
  },
})

const computedData = computed(() => {
  const array = [...props.data]
  array.forEach((item) => {
    item.permission = checkPermi(item.permission)
    if (item.children && item.children.length > 0) {
      item.children.forEach((itm) => {
        itm.permission = checkPermi(itm.permission)
      })
      item.children = item.children.filter((i) => i.permission)
      if (item.children.length === 0) {
        item.permission = false
      } else {
        item.permission = true
      }
    }
  })

  return array.filter((i) => i.permission)
})

const emits = defineEmits([
  'onAdd',
  'onUpdate',
  'onDelect',
  'onAuth',
  'onPreview',
  'onCopy',
  'onDisable',
  'onEnable',
  'onSearchDisable',
  'onSave',
  'onUpdatePassword',
  'onAddRoleGroup',
  'onUpdateRoleGroup',
  'assign',
  'assignRecord',
  'onHistory',
  'onCost',
  'onPay',
  'onBatch',
  'onExport',
  'onAddProduct',
  'onRelevanceFile'
])
function onClickType(type) {
  console.log(type)
  const data = {}
  if (type === 'add') {
    // 新增
    emits('onAdd', data)
  } else if (type === 'update') {
    // 修改
    emits('onUpdate', data)
  } else if (type === 'delect') {
    // 删除
    emits('onDelect', data)
  } else if (type === 'auth') {
    // 授权
    emits('onAuth', data)
  } else if (type === 'preview') {
    // 浏览
    emits('onPreview', data)
  } else if (type === 'copy') {
    // 复制
    emits('onCopy', data)
  } else if (type === 'disable') {
    // 禁用
    emits('onDisable', data)
  } else if (type === 'enable') {
    // 启用
    emits('onEnable', data)
  } else if (type === 'searchDisable') {
    // 搜索禁用
    emits('onSearchDisable', data)
  } else if (type === 'save') {
    // 保存
    emits('onSave', data)
  } else if (type === 'updatePassword') {
    // 设置密码
    emits('onUpdatePassword', data)
  } else if (type === 'assign') {
    // 分配
    emits('assign', data)
  } else if (type === 'assignRecord') {
    // 分配记录
    emits('assignRecord', data)
  } else if (type === 'addRoleGroup') {
    // 新增角色组
    emits('onAddRoleGroup')
  } else if (type === 'updateRoleGroup') {
    // 修改角色组
    emits('onUpdateRoleGroup')
  } else if (type === 'history') {
    // 历史记录
    emits('onHistory')
  } else if (type === 'cost') {
    // 费用
    emits('onCost')
  } else if (type === 'pay') {
    // 付款
    emits('onPay')
  } else if (type === 'batch') {
    // 批量
    emits('onBatch')
  } else if (type === 'export') {
    // 导出
    emits('onExport')
  } else if (type === 'addProduct') {
    // 新增产品
    emits('onAddProduct')
  } else if (type === 'relevanceFile') {
    // 关联文件
    emits('onRelevanceFile')
  }
}
</script>

<style lang="scss" scoped>
.set-content {
  height: 40px;
  // line-height: 40px;
  overflow: hidden;
  display: flex;
  align-items: center;
  .item {
    font-size: 14px;
    font-style: normal;
    color: #404041;
    padding: 0 15px;
    color: #404041;
    cursor: pointer;
    position: relative;
    display: flex;
    align-items: center;
    .firstIcon {
      position: relative;
      margin-right: 3px;
      // top: 3px;
    }

    // &:hover {
    //   background-color: gray;
    // }

    .el-dropdown {
      // line-height: 40px !important;
      .el-dropdown-link {
        color: #404041 !important;
        font-size: 14px;
      }
    }
    .solid {
      height: 18px;
      width: 1px;
      background: rgba(157, 162, 167, 0.2901960784313726);
      display: inline-block;
      position: absolute;
      top: 0;
      right: 0;
    }
    .down {
      transform: rotate(-90deg);
    }
    .flex {
      display: flex;
      align-items: center;
    }
  }
}
.ml3 {
  transform: rotate(90deg);
  position: relative;
  bottom: -2px;
}
</style>
