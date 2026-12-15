<template>
  <div class="permission mt10">
    <div class="content">
      <div class="left">
        <div class="head1 C404041">
          当前角色：
          <span style="font-weight: 700;">{{ roleName }}</span>
        </div>
        <div class="top">
          <div class="flex">
            <div class="divide B3481E3"></div>
            <div class="text C404041">模块</div>
          </div>
          <el-input
            v-model="moduleKeyword"
            placeholder="模块名称"
            size="small"
            class="input"
            :suffix-icon="Search"
            clearable
          />
        </div>
        <div class="tree">
          <el-scrollbar :height="height - 295">
            <el-tree
              ref="leftTreeRef"
              :data="leftMenuList"
              show-checkbox
              node-key="menuId"
              default-expand-all
              expand-on-click-node
              :check-on-click-node="false"
              highlight-current
              :check-strictly="leftStrictly"
              :props="{label: 'menuName', children: 'children'}"
              :filter-node-method="filterLeftNode"
              @check="leftCheck"
              @node-click="leftNodeClick"
            >
              <template #default="{ node, data }">
                <span :style="node.level === 1 ? 'font-weight: 700;' : ''">{{ data.menuName }}</span>
              </template>
            </el-tree>
          </el-scrollbar>
        </div>
      </div>
      <div class="right">
        <ActionMenu :data="actionData" @action-click="menuClick" />
        <el-form ref="dataFormRef" :model="dataForm" label-width="115px" label-position="right" class="dataform">
          <el-row :gutter="15">
            <el-col :span="7">
              <el-form-item
                label="角色数据范围："
                prop="dataScopeType"
                :rules="[{ required: true, trigger: 'change', message: '请选择角色数据范围' }]"
              >
                <el-select v-model="dataForm.dataScopeType" placeholder="请选择" :disabled="isView()">
                  <el-option v-for="item in dataSelectList" :key="item.value" :label="item.label" :value="item.value" />
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="4">
              <el-form-item label-width="0">
                <el-tooltip placement="bottom">
                  <el-icon class="question">
                    <QuestionFilled />
                  </el-icon>
                  <template #content>
                    <div class="tooltip">
                      <span class="name">仅自己：</span>能查看自己的数据<br />
                      <span class="name">全部：</span>能查看全公司所有用户的数据<br />
                      <span class="name">分管员工及下属：</span>能查看自己分管的所有下级用户数据<br />
                      <span class="name">直属员工及下属：</span>能查看自己直属的所有下级用户数据<br />
                      <span class="name">直属及分管下属：</span>能查看自己所有下级用户数据<br />
                      <span class="name">所在部门：</span>能查看所在部门的所有用户数据<br />
                      <span class="name">所在部门及子部门：</span>能查看所在部门及其下级部门的所有用户数据<br />
                      <span class="name">主管部门：</span>能查看自己作为部门负责人所在部门的所有用户数据<br />
                      <span class="name">主管部门及子部门：</span>能查看自己作为部门负责人所在部门及其下级部门的所有用户数据<br />
                      <span class="name">全部下属员工：</span>能查看自己分管的所有下级用户数据和自己直属的所有下级用户数据<br />和
                      自己作为部门负责人所在部门及其下级部门的所有用户数据总和
                    </div>
                  </template>
                </el-tooltip>
              </el-form-item>
            </el-col>
          </el-row>
        </el-form>
        <div class="menu-tree">
          <el-scrollbar :height="height - 260">
            <TreeNode
              v-for="item in rightMenuList"
              :key="item.menuId"
              :item="item"
              @field-click="fieldAuthScope"
              @check-change="rightCheckboxChange"
            />
          </el-scrollbar>
        </div>
      </div>
    </div>
    <!-- 字段权限 -->
    <el-dialog
      v-model="fieldShow"
      :append-to-body="true"
      class="jh-dialog"
      width="800px"
      :close-on-click-modal="false"
      @close="cancelField"
    >
      <template #header>
        <div class="title"><span></span>字段权限</div>
      </template>
      <div class="field">
        <el-tabs v-model="fieldTab" style="width: 100%">
          <el-tab-pane v-for="(item, index) in fieldList" :key="item.id" :label="item.schemeName" :name="index + 1"></el-tab-pane>
        </el-tabs>
        <el-scrollbar :max-height="600">
          <template v-if="fieldList.length > 0">
            <div v-for="(item, index) in fieldList[fieldTab - 1].moduleList" :key="index">
              <div class="name C404041" :style="item.mdlCode ? '' : 'padding-top: 0;'">{{ item.mdlName }}</div>
              <el-table :data="item.fieldList" :max-height="240">
                <el-table-column prop="fieldName" label="字段名称" />
                <el-table-column label="字段类型" prop="fieldType">
                  <template #default="scope">
                    <span v-if="scope.row.fieldType === 1">系统</span>
                    <span v-else-if="scope.row.fieldType === 2">自定义</span>
                  </template>
                </el-table-column>
                <el-table-column prop="isShow" width="180">
                  <template #default="scope">
                    <el-switch
                      v-model="scope.row.isShow"
                      :active-value="true"
                      :inactive-value="false"
                      :disabled="isView()"
                    />
                  </template>
                  <template #header>
                    <span style="display: flex; align-items: center;">
                      显示/隐藏&nbsp;
                      <el-tooltip content="开启后，该字段将在当前模块对应的页面中展示；关闭后，页面将隐藏该字段" placement="top">
                        <svg-icon icon-class="question" class="svg" />
                      </el-tooltip>
                    </span>
                  </template>
                </el-table-column>
                <el-table-column v-if="fieldList[fieldTab - 1].schemeType === 2" prop="isEdit" label="可编辑" width="180">
                  <template #default="scope">
                    <el-switch
                      v-model="scope.row.isEdit"
                      :active-value="true"
                      :inactive-value="false"
                      :disabled="isView()"
                    />
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-scrollbar>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelField">取消</el-button>
          <el-button v-if="!isView()" type="primary" @click="saveField">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="AccountRolePermission">
import { Search, QuestionFilled } from '@element-plus/icons-vue'
import { useWindowSize } from '@vueuse/core'
import {
  getFieldByRoleMenu,
  saveFieldPermission,
  saveRolePermission,
  queryDataScopeByRoleId,
} from '@/api/base/role'
import { queryUserMenuList } from '@/api/meta/menu'
import { useRoute } from 'vue-router'
import TreeNode from './tree-node'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const route = useRoute()
const roleId = route.params && route.params.roleId
const type = route.params && route.params.type
const actionData = ref([
  {
    id: 1,
    name: '保存',
  },
  {
    id: 2,
    name: '取消'
  }
])
const roleName = ref('')
const moduleKeyword = ref('')
const leftMenuList = ref([])
const leftTreeRef = ref()
const rightMenuList = ref([])
const currentMenuId = ref('') // 当前点击的菜单
const handledMenuList = ref([]) // 处理成树结构的菜单
const hasMenus = ref([]) // 自己的权限
const leftStrictly = ref(true) // 左侧tree是否严格模式
// 字段权限
const fieldShow = ref(false)
const fieldList = ref([])
const fieldTab = ref(1)
// 数据权限
const dataSelectList = [
{
    label: '仅自己',
    value: 1,
  },
  {
    label: '全部',
    value: 0,
  },
  {
    label: '分管员工及下属',
    value: 2,
  },
  {
    label: '直属员工及下属',
    value: 3,
  },
  {
    label: '直属及分管下属',
    value: 8,
  },
  {
    label: '所在部门',
    value: 4,
  },
  {
    label: '所在部门及子部门',
    value: 5,
  },
  {
    label: '主管部门',
    value: 6,
  },
  {
    label: '主管部门及子部门',
    value: 7,
  },
  {
    label: '全部下属员工',
    value: 9,
  },
]
const dataForm = ref({})
const dataFormRef = ref()

onMounted(() => {
  getMenuList()
  if (isView()) {
    actionData.value.forEach(item => {
      if (item.id === 1) {
        item.disabled = true
      }
    })
  }
})

// 是否仅查看
const isView = () => {
  return type === '1'
}

/** ***************************功能权限**************************** */

// 查询全部菜单
const getMenuList = () => {
  queryUserMenuList().then(res => {
    const { data = [] } = res
    // 左侧树结构
    handleLeftTree(JSON.parse(JSON.stringify(data)))

    // 生成树结构
    const array = deepHandleMenu([...data])
    handledMenuList.value = array

    // 查询已授权菜单
    getCheckedPermissions()
  })
}

watch(moduleKeyword, val => {
  leftTreeRef.value.filter(val)
})

// 处理左侧树结构
const handleLeftTree = (list = []) => {
  const arr = list.filter(i => i.parentId === '0')
  arr.forEach(item => {
    item.children = list.filter(i => i.parentId === item.menuId && i.menuType === 0)
  })
  leftMenuList.value = [...arr]
  function deepDisable(list = []) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      i.disabled = true
      deepDisable(i.children)
    })
  }
  if (isView()) {
    deepDisable(leftMenuList.value)
  }
}

// 根据角色id查询已授权菜单
const getCheckedPermissions = () => {
  queryDataScopeByRoleId(roleId).then(res => {
    const { data } = res
    roleName.value = data.roleName || ''
    hasMenus.value = data.hasMenus || []
    dataForm.value.dataScopeType = data.dataScopeType || undefined

    // 处理已授权的菜单
    function handlePermis(list = []) {
      if (list.length === 0) {
        return
      }
      list.forEach(i => {
        if (hasMenus.value.indexOf(i.menuId) !== -1) {
          i.checked = true
        }
        handlePermis(i.children)
      })
    }
    handlePermis(handledMenuList.value)

    // 处理基础按钮、高级按钮选中
    function handleBasicAdvanced(list = []) {
      if (list.length === 0) {
        return
      }
      list.forEach(i => {
        if (i.permission === 'group_basic' || i.permission === 'group_advanced' || i.permission === 'group_limitation') {
          const arr = i.children?.filter(j => j.checked)
          if (arr.length > 0) {
            i.checked = true
          }
        }
        handleBasicAdvanced(i.children)
      })
    }
    handleBasicAdvanced(handledMenuList.value)

    leftTreeRef.value.setCheckedKeys(hasMenus.value)
    leftStrictly.value = false

    defaultClickFirst()
  })
}

// 将菜单处理成树结构
const deepHandleMenu = (list = []) => {
  const result = []
  const hash = {}
  list.forEach(i => { hash[i.menuId] = i })
  list.forEach(item => {
    const hasItem = hash[item.parentId]
    if (hasItem) {
      if (!hasItem.children) {
        hasItem.children = []
      }
      hasItem.children.push(item)
    } else {
      result.push(item)
    }
  })
  return result
}

// 默认选中第一个菜单
const defaultClickFirst = () => {
  const item = leftMenuList.value[0]
  leftTreeRef.value.setCurrentKey(item.menuId)
  if (typeof item.checked === 'undefined') {
    item.checked = false
  }
  handleRightTreeList(item)
}

// 左侧模块筛选
const filterLeftNode = (value, data) => {
  if (!value) return true
  return data.menuName.indexOf(value) !== -1
}

// 左侧模块点击
const leftNodeClick = (data, node) => {
  if (data.children && data.children.length > 0) {
    return
  }
  data.checked = node.checked
  handleRightTreeList(data)
}

// 处理右侧树结构
const handleRightTreeList = (data) => {
  const rightArr = []
  // 查找子菜单
  function deepFind(list = []) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      if (data.menuId === i.parentId) {
        rightArr.push(i)
      }
      deepFind(i.children, data)
    })
  }

  // 处理子菜单
  function deepDeal(list = [], level) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      if (!data.checked) {
        i.checked = data.checked
      }
      // if (typeof i.checked === 'undefined') {
      //   i.checked = false
      // }
      if (typeof i.disabled === 'undefined') {
        i.disabled = false
      }
      i.level = level
      if (hasMenus.value.indexOf(i.menuId) !== -1) {
        i.checked = true
      }
      if (i.children && i.children.length > 0) {
        i.fold = false
      }
      if (isView()) {
        i.disabled = true
      }
      deepDeal(i.children, level + 1)
    })
  }
  deepFind(handledMenuList.value)
  deepDeal(rightArr, 1)
  rightMenuList.value = rightArr
}

// 右侧点击checkbox
const rightCheckboxChange = (val, item) => {
  item.checked = val
  handleSubCheck(val, item.children)
  // if (item.menuType === 2 && !val) {
  //   return
  // }
  handleParentCheck(val, item)
  handleParentLeftCheck()
}

// 处理子级联动
const handleSubCheck = (value, children = []) => {
  if (children && children.length > 0) {
    children.forEach(item => {
      if (value) {
        if (typeof item.btnType === 'undefined' || item.btnType !== 2) {
          item.checked = value
        }
      } else {
        item.checked = value
      }
      handleSubCheck(value, item.children)
    })
  }
}

// 处理父级联动
const handleParentCheck = (value, row) => {
  if (row.level === 1) {
    return
  }
  const array = []
  // 将树状结构展开
  function openMenu(list = []) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      array.push(i)
      openMenu(i.children)
    })
  }
  let item = { ...row }
  openMenu(rightMenuList.value)
  do {
    const obj = array.find(i => i.menuId === item.parentId)
    if (value) {
      obj.checked = true
    } else {
      const arr = array.filter(i => i.parentId === item.parentId).map(i => i.checked)
      if (arr.includes(true)) {
        obj.checked = true
      } else {
        obj.checked = false
      }
    }
    item = { ...obj }
  } while (item.level !== 1)
}

// 处理父级左侧联动
const handleParentLeftCheck = () => {
  const parentId = rightMenuList.value[0].parentId
  const arr = rightMenuList.value.filter(i => i.checked === true)
  if (arr.length > 0) {
    leftTreeRef.value.setChecked(parentId, true)
  } else {
    leftTreeRef.value.setChecked(parentId, false)
  }
}

// 左侧tree复选框变更
const leftCheck = (data, node) => {
  const { checkedKeys } = node
  linkageRightCheckbox(data, checkedKeys.indexOf(data.menuId) !== -1)
}

// 左侧checkbox变更联动右侧树结构
const linkageRightCheckbox = (data, val) => {
  const arr = []
  // 查找子菜单
  function deepFind(list = []) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      if (data.menuId === i.parentId) {
        arr.push(i)
      }
      deepFind(i.children, data)
    })
  }
  // 处理子菜单
  function deepCircle(list = []) {
    if (list.length === 0) {
      return
    }
    list.forEach(i => {
      if (val) {
        if (typeof i.btnType === 'undefined' || i.btnType !== 2) {
          i.checked = val
        }
      } else {
        i.checked = val
      }
      deepCircle(i.children, val)
    })
  }
  deepFind(handledMenuList.value)
  deepCircle(arr)
}

// 操作按钮点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 保存
    const checks = leftTreeRef.value.getCheckedKeys()
    const halfs = leftTreeRef.value.getHalfCheckedKeys()
    const arr = []
    deepHasCheckedMenu(handledMenuList.value, arr)
    if (checks.length === 0 || arr.length === 0) {
      proxy.$modal.msgWarning('请选择要授权的功能！')
      return
    }
    dataFormRef.value.validate(valid => {
      if (valid) {
        proxy.$modal.loading('授权中...')
        const d = {
          roleId: roleId,
          hasMenus: checks.concat(halfs, arr),
          dataScopeType: dataForm.value.dataScopeType
        }
        saveRolePermission(d).then(() => {
          proxy.$modal.msgSuccess('授权成功！')
          proxy.$modal.closeLoading()
        }).catch(() => {
          proxy.$modal.msgError('授权失败！')
          proxy.$modal.closeLoading()
        })
      }
    })
  } else if (id === 2) { // 取消
    proxy.$tab.closeCurrentPage(route)
  }
}

// 递归获取右侧菜单授权
const deepHasCheckedMenu = (list = [], array = []) => {
  if (!list || list.length === 0) {
    return
  }
  list.forEach(i => {
    if (i.checked && i.menuType !== 0 && i.permission !== 'group_basic' && i.permission !== 'group_advanced'&& i.permission !== 'group_limitation') {
      array.push(i.menuId)
    }
    deepHasCheckedMenu(i.children, array)
  })
}

/** ***************************字段权限**************************** */

// 字段授权
const fieldAuthScope = (row) => {
  if (!roleId) {
    return false
  }
  currentMenuId.value = row.menuId
  fieldShow.value = true
  getFieldByRoleMenu(roleId, row.menuId).then(res => {
    const { data } = res
    fieldList.value = data || []
  })
}

// 取消字段权限
const cancelField = () => {
  fieldShow.value = false
  fieldList.value = []
  fieldTab.value = 1
}

// 保存字段权限
const saveField = () => {
  const array = []
  fieldList.value.forEach(item => {
    const arr = []
    const editArr = []
    item.moduleList.forEach(item1 => {
      item1.fieldList.forEach(item2 => {
        if (!item2.isShow) {
          arr.push(item2.fieldId)
        }
        if (item2.isEdit) {
          editArr.push(item2.fieldId)
        }
      })
    })
    array.push({
      schemeId: item.id,
      fieldIdList: arr,
      editFieldIdList: editArr,
    })
  })
  const d = {
    roleId: roleId,
    schemeList: array
  }
  saveFieldPermission(d).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelField()
  })
}
</script>
<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';
.permission {
  background-color: #fff;
  // el-tree每行样式
  :deep(.el-tree-node__content) {
    height: 36px;
    font-size: 14px;
  }
  :deep(.el-tree-node__content:hover) {
    color: var(--el-color-primary);
  }
  .flex {
    display: flex;
    align-items: center;
  }
  .content {
    display: flex;
    .left {
      width: 270px;
      padding: 0 0 20px 0;
      .head1 {
        display: flex;
        align-items: center;
        padding: 15px 15px;
        font-size: 14px;
        border-bottom: 1px solid $bg-color;
      }
      .top {
        padding: 20px 10px 15px 15px;
        .divide {
          width: 3px;
          height: 16px;
        }
        .text {
          font-size: 14px;
          font-weight: 650;
          margin-left: 10px;
        }
        .input {
          margin-top: 20px;
          :deep(.el-input__inner){
            line-height: 28px;
            height: 28px;
          }
        }
      }
      .tree {
        overflow: hidden;
        padding: 0 10px;
      }
    }
    .right {
      flex: 1;
      border-left: 10px solid $bg-color;
      .dataform {
        padding: 15px 10px 0 10px;
      }
      .question {
        font-size: 14px;
        outline: none;
        height: 32px;
        line-height: 32px;
        margin-right: 8px;
        color: #666;
      }
      .menu-tree {
        padding: 5px 10px 20px 10px;
      }
    }
  }
}
.field {
  :deep(.el-tabs__header) {
    margin-bottom: 0;
  }
  :deep(.el-tabs__item) {
    font-weight: 700;
    height: 40px;
    line-height: 40px;
  }
  :deep(.el-tabs__active-bar) {
    height: 3px;
  }
  .name {
    padding: 20px 0;
    font-size: 14px;
    font-weight: 600;
  }
  .svg {
    font-size: 13px;
    color: var(--el-color-primary);
    outline: none;
  }
}
.data {
  .btn-group {
    padding: 15px 0;
  }
  .text {
    padding: 15px 0;
    font-size: 14px;
  }
  .group {
    padding: 5px 0 20px 0;
    border-bottom: 1px solid var(--el-border-color-dark);
    .tag {
      margin: 0 10px 10px 0;
    }
  }
}
.search {
  padding: 0 0 10px 0;
  :deep(.el-input-group__append){
    padding: 0 10px;
    .search-btn{
      height: 26px;
      padding: 0 0;
      margin: 0 0;
      display: block;
    }
  }
}
.tooltip {
  .name {
    font-weight: 700;
  }
}
</style>
