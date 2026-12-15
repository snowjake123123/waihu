<template>
  <div v-if="computedData.length > 0" class="actionMenu" :class="{ 'bd': border }">
    <el-scrollbar>
      <div class="set-content">
        <div v-for="(item, index) in computedData" :key="index" class="item">
          <template v-if="!item.children || item.children.length == 0">
            <el-link :underline="false" :disabled="item.disabled" class="button" :class="!item.disabled ? 'C404041' : ''" :style="!border && index === 0 ? 'padding-left: 0;' : ''" @click="menuClick(item)">
              <el-icon v-if="item.icon" class="mr5" :size="18" :color="item.disabled ? '' : theme || '#008FF4'">
                <component :is="item.icon" />
              </el-icon>
              {{ item.name }}
            </el-link>
          </template>
          <template v-else>
            <template v-if="item.isTrue">
              <el-link :underline="false" :disabled="item.disabled" class="button C404041 ml15 mr15" style="padding: 0 0;margin: 0 15px;">
                <div class="drop" @click="menuClick(item)">{{ item.name }}</div>
              </el-link>
              <el-dropdown placement="bottom-end">
                <el-icon :size="12" :color="theme" class="ml3 pointer" style="margin-right: 10px;">
                  <DArrowRight />
                </el-icon>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                      v-for="item2 in item.children"
                      :key="item2.id"
                      :disabled="item2.disabled"
                      @click="dropMenuClick(item2)"
                    >
                      {{ item2.name }}
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </template>
            <template v-else>
              <el-dropdown :disabled="item.disabled">
                <el-link :underline="false" :disabled="item.disabled" class="button C404041">
                  <div class="drop">{{ item.name }}</div>
                  <el-icon :size="12" color="#999" style="margin-left: 10px;">
                    <ArrowDown />
                  </el-icon>
                </el-link>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item
                      v-for="item2 in item.children"
                      :key="item2.id"
                      :disabled="item2.disabled"
                      @click="dropMenuClick(item2)"
                    >
                      {{ item2.name }}
                    </el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </template>
          </template>
          <div v-if="index != computedData.length - 1" class="solid"></div>
        </div>
      </div>
    </el-scrollbar>
  </div>
</template>

<script setup>
import useSettingsStore from '@/store/modules/settings'
import { checkPermi } from '@/utils/permission'
import { useDebounceFn } from '@vueuse/core'

const settingsStore = useSettingsStore()
const theme = computed(() => settingsStore.theme)
const props = defineProps({
  /**
    * 操作菜单数据，如：
    * {
    *  id: 1,
    *  name: '',
    *  disabled: true,
    *  icon: '',
    *  children: []
    * }
  */
  data: {
    type: Array,
    default() {
      return []
    }
  },
  border: {
    type: Boolean,
    default: true
  }
})
const computedData = computed(() => {
  const array = [...props.data]
  array.forEach(item => {
    item.permission = checkPermi(item.permission)
    if (item.children && item.children.length > 0) {
      item.children.forEach(itm => {
        itm.permission = checkPermi(itm.permission)
      })
      item.children = item.children.filter(i => i.permission)
      if (item.children.length === 0) {
        item.permission = false
      } else {
        item.permission = true
      }
    }
  })

  return array.filter(i => i.permission)
})

const emits = defineEmits(['actionClick'])

// 按钮点击
const menuClick = (item) => {
  if (item.disabled) {
    return
  }
  if (!item.isTrue) {
    if (item.children && item.children.length > 0) {
      return
    }
  }
  if (item.click && typeof item.click === 'function') {
    clickFn(item.click)
    return
  }
  debouncedFn({ id: item.id })
}

// 下拉按钮点击
const dropMenuClick = (item) => {
  if (item.disabled) {
    return
  }
  if (item.click && typeof item.click === 'function') {
    clickFn(item.click)
    return
  }
  debouncedFn({ id: item.id })
}

// 节流
const debouncedFn = useDebounceFn((item) => {
  emits('actionClick', item)
}, 500)

// click防抖
const clickFn = useDebounceFn((func) => {
  if (func) {
    func()
  }
}, 500)
</script>

<style lang="scss" scoped>
  @import '@/assets/styles/variables.module.scss';
  @mixin flex {
    display: flex;
    align-items: center;
  }
  .bd {
    border-bottom: 10px solid $bg-color;
  }
  .actionMenu {
    background-color: #fff;
    .set-content {
      height: 40px;
      @include flex;
      .mr5 {
        margin-right: 5px;
      }
      .ml3 {
        margin-left: -4px;
        transform: rotate(90deg)
      }
      .item {
        @include flex;
        font-size: 14px;
        .button {
          padding: 0 15px;
        }
        .icon {
          margin-right: 5px;
        }
        .drop {
          white-space: nowrap;
        }
        .solid {
          height: 18px;
          width: 1px;
          background: rgba(157, 162, 167, 0.29);
        }
      }
    }
  }
</style>
