<template>
  <div v-if="!item.hidden">
    <template v-if="hasOneShowingChild(item.children, item) && (!onlyOneChild.children || onlyOneChild.noShowingChildren) && !item.alwaysShow">
      <app-link v-if="onlyOneChild.meta" :to="resolvePath(onlyOneChild.path, onlyOneChild.query)">
        <el-menu-item :index="resolvePath(onlyOneChild.path)" :class="{ 'submenu-title-noDropdown': !isNest }">
          <svg-icon v-if="showIcon" :icon-class="onlyOneChild.meta.icon || (item.meta && item.meta.icon)"/>
          <template #title>
            <!-- 带标签的菜单（例如打印模板的「新」「旧」）：标签在名称右侧上下居中，不占菜单宽度，名称不会被挤成省略号 -->
            <span v-if="onlyOneChild.meta.tag" class="menu-title-tagged" :style="!showIcon ? 'margin-left: 20px' : ''">
              {{ onlyOneChild.meta.title }}<span class="menu-tag" :class="onlyOneChild.meta.tag === '新' ? 'is-new' : 'is-old'">{{ onlyOneChild.meta.tag }}</span>
            </span>
            <span v-else class="menu-title" :title="hasTitle(onlyOneChild.meta.title)" :style="!showIcon ? 'padding-left: 20px' : ''">{{ onlyOneChild.meta.title }}</span>
          </template>
        </el-menu-item>
      </app-link>
    </template>

    <el-sub-menu v-else ref="subMenu" :index="resolvePath(item.path)" teleported>
      <template v-if="item.meta" #title>
        <svg-icon :icon-class="item.meta && item.meta.icon" />
        <span class="menu-title" :title="hasTitle(item.meta.title)">{{ item.meta.title }}</span>
      </template>

      <sidebar-item
        v-for="child in item.children"
        :key="child.path"
        :is-nest="true"
        :item="child"
        :base-path="resolvePath(child.path)"
        class="nest-menu"
      />
    </el-sub-menu>
  </div>
</template>

<script setup>
import { isExternal } from '@/utils/validate'
import AppLink from './Link'
import { getNormalPath } from '@/utils/util'

const props = defineProps({
  // route object
  item: {
    type: Object,
    required: true
  },
  isNest: {
    type: Boolean,
    default: false
  },
  basePath: {
    type: String,
    default: ''
  }
})

const onlyOneChild = ref({})
const showIcon = computed(() => {
  return onlyOneChild.value.meta.icon
})
function hasOneShowingChild(children = [], parent) {
  if (!children) {
    children = []
  }
  const showingChildren = children.filter(item => {
    if (item.hidden) {
      return false
    } else {
      // Temp set(will be used if only has one showing child)
      onlyOneChild.value = item
      return true
    }
  })

  // When there is only one child router, the child router is displayed by default
  if (showingChildren.length === 1) {
    return true
  }

  // Show parent if there are no child router to display
  if (showingChildren.length === 0) {
    onlyOneChild.value = { ...parent, path: '', noShowingChildren: true }
    return true
  }

  return false
}

function resolvePath(routePath, routeQuery) {
  if (isExternal(routePath)) {
    return routePath
  }
  if (isExternal(props.basePath)) {
    return props.basePath
  }
  if (routeQuery) {
    let query = JSON.parse(routeQuery)
    return { path: getNormalPath(props.basePath + '/' + routePath), query: query }
  }
  return getNormalPath(props.basePath + '/' + routePath)
}

function hasTitle(title){
  if (title.length > 5) {
    return title
  } else {
    return ''
  }
}
</script>

<style scoped>
/* 菜单名后面的小标签（例如打印模板的「新」「旧」，路由 meta.tag）：绝对定位在名称右侧、上下居中（用户 2026-11-06），不参与排版、不挤占名称宽度 */
.menu-title-tagged { position: relative; flex: none; white-space: nowrap; color: #fff; }
.menu-tag { position: absolute; left: 100%; top: 50%; margin-left: 6px; transform: translateY(-50%); padding: 0 4px; border-radius: 3px; font-size: 10px; font-weight: 500; line-height: 15px; white-space: nowrap; }
.menu-tag.is-new { background: #409eff; color: #fff; }
.menu-tag.is-old { background: rgba(255, 255, 255, .16); color: #c0c4cc; }
</style>
