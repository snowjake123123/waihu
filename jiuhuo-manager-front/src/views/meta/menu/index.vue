<template>
  <div>
    <ActionMenu class="mt10" :data="actionData" @action-click="menuClick" />
    <div class="table">
      <el-table
        ref="menuTableRef"
        v-loading="loading"
        :data="menuList"
        row-key="menuId"
        :tree-props="{ children: 'children'}"
        :height="height - 185"
        @cell-click="handleCellClick"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="55" fixed />
        <el-table-column type="index" width="80" label="行号" fixed />
        <el-table-column prop="menuName" label="菜单名称" :show-overflow-tooltip="true"></el-table-column>
        <el-table-column prop="orderNum" label="排序" width="100px"></el-table-column>
        <el-table-column label="类型" width="100px">
          <template #default="scope">
            <span>{{ ['目录', '菜单', '按钮', '页签'][scope.row.menuType] }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="permission" label="权限标识" :show-overflow-tooltip="true"></el-table-column>
        <el-table-column prop="requestPath" label="请求地址" :show-overflow-tooltip="true"></el-table-column>
        <el-table-column prop="groupNames" label="功能组" :show-overflow-tooltip="true"></el-table-column>
        <el-table-column prop="status" label="状态" width="110" align="center">
          <template #default="scope">
            <CommonTag
              :data="[
                { name: '启用', value: 0, type: 'success' },
                { name: '禁用', value: 1, type: 'danger' },
              ]"
              :value="scope.row.deleteFlag"
            />
          </template>
        </el-table-column>
        <!-- <el-table-column label="创建时间" prop="createTime"></el-table-column> -->
        <el-table-column label="操作" width="330" class-name="small-padding fixed-width" align="center">
          <template #default="scope">
            <el-button
              :disabled="!checkPermi(['sys:menu:add'])"
              text
              type="primary"
              icon="Plus"
              @click="handleAdd(scope.row)"
            >新增</el-button>
            <el-button
              :disabled="!checkPermi(['sys:menu:add'])"
              text
              type="warning"
              icon="Edit"
              @click="handleUpdate(scope.row)"
            >修改</el-button>
            <el-button
              :disabled="!checkPermi(['sys:menu:delete'])"
              text
              type="danger"
              icon="Delete"
              @click="handleDelete(scope.row)"
            >删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <!-- 新增/修改菜单 -->
    <el-dialog
      v-model="editShow"
      class="jh-dialog"
      :close-on-click-modal="false"
      :width="'800px'"
      append-to-body
      @close="cancelEdit">
      <template #header>
        <div class="title"><span></span>{{ editForm.menuId ? '修改' : '新增' }}菜单</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" :rules="rules" label-width="104px">
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="上级菜单：" prop="parentId">
              <el-input v-model.trim="parentMenuComputed" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单类型：" prop="menuType">
              <el-radio-group v-model="editForm.menuType" :disabled="editForm.menuId && editForm.menuId !== ''" @change="menuTypeChange">
                <el-radio v-for="(item, index) in menuTypeList" :key="index" :label="item.value">{{ item.name }}</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="菜单名称：" prop="menuName">
              <el-input v-model.trim="editForm.menuName" placeholder="请输入菜单名称" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="显示排序：" prop="orderNum">
              <el-input-number
                v-model="editForm.orderNum"
                :controls="false"
                :min="0"
                :max="99999"
                style="width:100%"
              />
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType !== 0" :span="12">
            <el-form-item label="权限标识：" prop="permission">
              <el-input v-model.trim="editForm.permission" placeholder="请输入权限标识" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType !== 0" :span="12">
            <el-form-item label="请求地址：" prop="requestPath">
              <el-input v-model.trim="editForm.requestPath" placeholder="请输入请求地址" maxlength="100" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="功能组：" prop="requestPath">
              <el-select v-model="editForm.groupIds" placeholder="功能组" multiple>
                <el-option
                  v-for="item in menuGroupOptions"
                  :key="item.groupId"
                  :label="item.groupName"
                  :value="item.groupId"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <!-- <el-col v-if="editForm.menuType == 2" :span="12">
            <el-form-item label="按钮标识" prop="btnFlag">
              <el-input v-model.trim="editForm.btnFlag" placeholder="请输入按钮标识" maxlength="100" />
            </el-form-item>
          </el-col> -->
          <el-col v-if="editForm.menuType != 2" :span="12">
            <el-form-item label="菜单状态：" prop="deleteFlag">
              <el-radio-group v-model="editForm.deleteFlag">
                <el-radio :label="0">启用</el-radio>
                <el-radio :label="1">禁用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType != 2" :span="12">
            <el-form-item label="是否隐藏：" prop="isHidden">
              <el-radio-group v-model="editForm.isHidden">
                <el-radio :label="false">否</el-radio>
                <el-radio :label="true">是</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType === 1 || editForm.menuType === 3" :span="12">
            <el-form-item label="开启字段配置：" prop="isFieldConfig">
              <el-radio-group v-model="editForm.isFieldConfig">
                <el-radio :label="true">是</el-radio>
                <el-radio :label="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType === 1 || editForm.menuType === 3" :span="12">
            <el-form-item label="例外数据权限：" prop="isDynamicDataScope">
              <el-radio-group v-model="editForm.isDynamicDataScope">
                <el-radio :label="true">是</el-radio>
                <el-radio :label="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col v-if="editForm.menuType === 2 && !editForm.hideBtnType" :span="12">
            <el-form-item label="按钮等级：" prop="btnType">
              <el-radio-group v-model="editForm.btnType">
                <el-radio :label="1">基础</el-radio>
                <el-radio :label="2">高级</el-radio>
                <el-radio :label="3">限制</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="cancelEdit">取消</el-button>
          <el-button type="primary" @click="certainEdit">确定</el-button>
        </div>
      </template>
    </el-dialog>
    <!-- 功能组列表 -->
    <el-dialog
      v-model="groupShow"
      class="jh-dialog"
      :close-on-click-modal="false"
      :width="'1000px'"
      append-to-body
      @close="cancelGroup"
    >
      <template #header>
        <div class="title"><span></span>功能组</div>
      </template>
      <ActionMenu :data="groupTabList" :border="false" @action-click="groupMenuClick" />
      <el-table v-loading="groupLoading" :data="groupList" height="450" @selection-change="groupSelectionChange">
        <el-table-column type="selection" width="38" align="center" />
        <el-table-column prop="groupName" label="名称" show-overflow-tooltip></el-table-column>
        <el-table-column prop="description" label="描述" show-overflow-tooltip></el-table-column>
        <el-table-column prop="remarks" label="备注" show-overflow-tooltip></el-table-column>
      </el-table>
    </el-dialog>
    <!-- 新增/修改功能组 -->
    <el-dialog
      v-model="groupEditShow"
      class="jh-dialog"
      :width="'760px'"
      :close-on-click-modal="false"
      @close="cancelGroupEdit"
    >
      <template #header>
        <div class="title"><span></span>{{ groupForm.groupId ? '修改' : '新增' }}功能组</div>
      </template>
      <el-form ref="groupFormRef" :model="groupForm" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="名称：" prop="groupName" :rules="[{required: true, trigger: 'blur', message: '请输入功能组名称'}]">
              <el-input v-model.trim="groupForm.groupName" maxlength="20" />
            </el-form-item>
          </el-col>
          <!-- <el-col :span="12">
            <el-form-item label="创建人：">
              <el-input v-model="groupForm.createName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建时间：">
              <el-input v-model="groupForm.createTime" disabled />
            </el-form-item>
          </el-col> -->
          <el-col :span="24">
            <el-form-item label="描述：" prop="description">
              <el-input
                v-model.trim="groupForm.description"
                type="textarea"
                :rows="2"
                placeholder="请输入"
                maxlength="100"
                resize="none"
                show-word-limit
                :autosize="{ minRows: 2 }"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注：" prop="remarks">
              <el-input
                v-model.trim="groupForm.remarks"
                type="textarea"
                :rows="2"
                placeholder="请输入"
                maxlength="100"
                resize="none"
                show-word-limit
                :autosize="{ minRows: 2 }"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelGroupEdit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" :loading="groupEditLoading" @click="saveGroupEdit">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import CommonTag from '@/components/CommonTag'
import {
  addMenu,
  getMenuDetail,
  listMenu,
  updateMenu,
  batchDeleteMenuApi,
  queryMenuGroupListApi,
  addMenuGroupApi,
  updateMenuGroupApi,
  deleteMenuGroupApi,
} from '@/api/meta/menu'
import { handleTree } from '@/utils/util'
import { useWindowSize } from '@vueuse/core'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const menuList = ref([])
const menuMap = ref({})
const loading = ref(false)
const actionData = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:menu:add'],
  },
  {
    id: 2,
    name: '批量删除',
    permission: ['sys:menu:delete'],
  },
  {
    id: 3,
    name: '功能组',
    permission: ['sys:menu:delete'],
  }
])
const editShow = ref(false)
const editForm = ref({})
const editFormRef = ref()
const rules = {
  menuName: [{ required: true, message: '菜单名称不能为空', trigger: 'blur' }],
  menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }],
  orderNum: [{ required: true, message: '菜单顺序不能为空', trigger: 'blur' }],
  permission: [{ required: true, message: '权限标识不能为空', trigger: 'blur' }],
}
const menuTypeList = computed(() => {
  const type = editForm.value.parentType
  if (type === -1) {
    return [{ name: '目录', value: 0 }]
  } else if (type === 0) {
    return [
      { name: '目录', value: 0 },
      { name: '菜单', value: 1 }
    ]
  } else if (type === 1) {
    return [
      { name: '页签', value: 3 },
      { name: '按钮', value: 2 }
    ]
  } else if (type === 2 || type === 3) {
    return [
      { name: '按钮', value: 2 }
    ]
  }
  return [
    { name: '目录', value: 0 },
    { name: '菜单', value: 1 },
    { name: '页签', value: 3 },
    { name: '按钮', value: 2 }
  ]
})
const menuTableRef = ref()
const menuIds = ref([])
const menuGroupOptions = ref([])
// 功能组
const groupShow = ref(false)
const groupList = ref([])
const groupLoading = ref(false)
const groupSelectItems = ref([])
const groupEditShow = ref(false)
const groupEditLoading = ref(false)
const groupForm = ref({})
const groupFormRef = ref()
const groupTabList = ref([
  {
    id: 1,
    name: '新增',
    permission: true,
  },
  {
    id: 2,
    name: '修改',
    permission: true,
  },
  {
    id: 3,
    name: '删除',
    permission: true,
  },
])

onMounted(() => {
  getListData()
})

// 查询菜单
const getListData = () => {
  loading.value = true
  listMenu().then((res) => {
    const { data = [] } = res
    data.forEach(i => {
      menuMap.value[i.menuId] = i
      const menuGroups = i.menuGroups || []
      i.groupNames = menuGroups.map(i => i.groupName).join(',')
    })
    menuList.value = handleTree(data, 'menuId')
    loading.value = false
  }).catch(() => { loading.value = false })
}

// 菜单点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    editShow.value = true
    editForm.value.deleteFlag = 0
    editForm.value.isHidden = false
    editForm.value.menuType = 0
    editForm.value.parentType = -1
    editForm.value.parentId = 0
    editForm.value.groupIds = []
    const orderArr = menuList.value.map(i => i.orderNum)
    editForm.value.orderNum = Math.max(...orderArr) + 1
    menuGroupFocus()
  } else if (id === 2) { // 删除
    if (menuIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的菜单！')
      return
    }
    proxy.$modal.confirm('删除时将关联删除所有子级菜单，是否继续？', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消删除',
    }).then(() => {
      const ids = menuIds.value.map(i => i.menuId)
      deleteMenu(ids)
    }).catch(() => {})
  } else if (id === 3) { // 功能组
    groupShow.value = true
    getMenuGroupList()
  }
}

// 处理上级菜单
const parentMenuComputed = computed(() => {
  const parentId = editForm.value.parentId
  if (!parentId) {
    return '主目录'
  } else {
    const obj = menuMap.value[parentId]
    return obj ? obj.menuName : '主目录'
  }
})

// 选中某行
const handleCellClick = (row, column) => {
  if (column.property === 'menuName') {
    menuTableRef.value.toggleRowExpansion(row)
  }
}

// 选择条数
const handleSelectionChange = (val) => {
  menuIds.value = val
}

// 新增子菜单
const handleAdd = (row) => {
  getMenuDetail(row.menuId).then(res => {
    const { data } = res
    editShow.value = true
    editForm.value.parentId = row.menuId
    const menuType = data.menuType
    editForm.value.parentType = menuType
    if (menuType === 0) {
      editForm.value.menuType = 1
    } else if (menuType === 2) {
      editForm.value.menuType = 2
      editForm.value.btnType = data.btnType
    } else if (menuType === 3) {
      editForm.value.menuType = 2
      editForm.value.btnType = 1
    }
    editForm.value.isFrame = 1
    editForm.value.deleteFlag = 0
    editForm.value.isHidden = false
    // 设置显示排序
    if (row.children && row.children.length > 0) {
      const arr = row.children.map(i => i.orderNum)
      const max = Math.max(...arr)
      editForm.value.orderNum = max + 1
    } else {
      editForm.value.orderNum = 1
    }
  })
  menuGroupFocus()
}

// 修改菜单
const handleUpdate = (row) => {
  getMenuDetail(row.menuId).then(res => {
    const { data } = res
    editShow.value = true
    const menuGroups = data.menuGroups || []
    nextTick(() => {
      editForm.value = data
      editForm.value.groupIds = menuGroups.map(i => i.groupId)
      delete editForm.value.menuGroups
      // if (row.menuType === 2 && row.children && row.children.length > 0) {
      //   editForm.value.hideBtnType = true
      // }
    })
  })
  menuGroupFocus()
}

// 删除菜单
const handleDelete = (row) => {
  if (row.children && row.children.length > 0) {
    proxy.$modal.confirm('删除时将关联删除所有子级菜单，是否继续？', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消删除',
    }).then(() => {
      deleteMenu([row.menuId])
    }).catch(() => {})
  } else {
    proxy.$modal.confirm('确定删除这个菜单？').then(() => {
      deleteMenu([row.menuId])
    }).catch(() => {})
  }
}

// 删除菜单
const deleteMenu = (list = []) => {
  if (!list || list.length === 0) {
    return
  }
  batchDeleteMenuApi(list).then(() => {
    proxy.$modal.msgSuccess('删除成功')
    getListData()
  }).catch(() => {})
}

// 取消编辑菜单
const cancelEdit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value.parentType = undefined
  editForm.value.menuId = undefined
  editForm.value.orderNum = undefined
}

// 确定编辑菜单
const certainEdit = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      if (editForm.value.menuId) {
        onUpdate()
      } else {
        onAdd()
      }
    }
  })
}

//  新增菜单
const onAdd = () => {
  addMenu(editForm.value).then(() => {
    proxy.$modal.msgSuccess('新增成功！')
    cancelEdit()
    getListData()
  })
}

// 修改菜单
const onUpdate = () => {
  updateMenu(editForm.value).then(() => {
    proxy.$modal.msgSuccess('修改成功！')
    cancelEdit()
    getListData()
  })
}

// 菜单类型更改
const menuTypeChange = (val) => {
  if (val === 2) {
    editForm.value.btnType = 1
  }
}

// 菜单功能组
const menuGroupFocus = () => {
  queryMenuGroupListApi().then(res => {
    const { data = [] } = res
    menuGroupOptions.value = data
  })
}

// 查询功能组列表
const getMenuGroupList = () => {
  groupLoading.value = true
  queryMenuGroupListApi().then(res => {
    groupLoading.value = false
    const { data = [] } = res
    groupList.value = data
  }).catch(() => {
    groupLoading.value = false
  })
}

// 取消功能组列表
const cancelGroup = () => {
  groupShow.value = false
  groupList.value = []
  groupLoading.value = false
}

// 功能组多选
const groupSelectionChange = (val) => {
  groupSelectItems.value = val
}

// 功能组按钮点击
const groupMenuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    groupEditShow.value = true
  } else if (id === 2) { // 修改
    if (groupSelectItems.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的功能组！')
      return
    }
    if (groupSelectItems.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改！')
      return
    }
    const item = groupSelectItems.value[0]
    groupEditShow.value = true
    groupForm.value = {
      groupId: item.groupId,
      groupName: item.groupName,
      description: item.description,
      remarks: item.remarks
    }
  } else if (id === 3) { // 删除
    if (groupSelectItems.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的功能组！')
      return
    }
    proxy.$modal.confirm('确定要删除选中的功能组？').then(() => {
      const ids = groupSelectItems.value.map(i => i.groupId)
      deleteMenuGroupApi(ids).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getMenuGroupList()
      }).catch(() => { })
    }).catch(() => { })
  }
}

// 取消新增/修改功能组
const cancelGroupEdit = () => {
  groupEditShow.value = false
  groupFormRef.value.resetFields()
  groupForm.value.groupId = ''
}

// 确定新增/修改功能组
const saveGroupEdit = () => {
  groupFormRef.value.validate(valid => {
    if (valid) {
      if (groupForm.value.groupId) {
        groupEditLoading.value = true
        updateMenuGroupApi(groupForm.value).then(() => {
          groupEditLoading.value = false
          cancelGroupEdit()
          getMenuGroupList()
        }).catch(() => {
          groupEditLoading.value = false
        })
      } else {
        addMenuGroupApi(groupForm.value).then(() => {
          groupEditLoading.value = false
          cancelGroupEdit()
          getMenuGroupList()
        }).catch(() => {
          groupEditLoading.value = false
        })
      }
    }
  })
}
</script>
<style lang="scss" scoped>
.table {
  padding: 10px 15px;
  background-color: #fff;
}
</style>
