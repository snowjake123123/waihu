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
        <!-- <el-table-column prop="requestPath" label="请求地址" :show-overflow-tooltip="true"></el-table-column> -->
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
              text
              type="primary"
              icon="Plus"
              :disabled="!checkPermi(['mgr:menu:add'])"
              @click="handleAdd(scope.row)"
            >新增</el-button>
            <el-button
              text
              type="warning"
              icon="Edit"
              :disabled="!checkPermi(['mgr:menu:add'])"
              @click="handleUpdate(scope.row)"
            >修改</el-button>
            <el-button
              text
              type="danger"
              icon="Delete"
              :disabled="!checkPermi(['mgr:menu:delete'])"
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
              <el-radio-group v-model="editForm.menuType" :disabled="editForm.menuId && editForm.menuId !== ''">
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
          <!-- <el-col v-if="editForm.menuType !== 0" :span="12">
            <el-form-item label="请求地址：" prop="requestPath">
              <el-input v-model.trim="editForm.requestPath" placeholder="请输入请求地址" maxlength="100" />
            </el-form-item>
          </el-col> -->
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
          <!-- <el-col v-if="editForm.menuType === 1 || editForm.menuType === 3" :span="12">
            <el-form-item label="开启字段配置：" prop="isFieldConfig">
              <el-radio-group v-model="editForm.isFieldConfig">
                <el-radio :label="true">是</el-radio>
                <el-radio :label="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col> -->
          <!-- <el-col v-if="editForm.menuType === 1 || editForm.menuType === 3" :span="12">
            <el-form-item label="例外数据权限：" prop="isDynamicDataScope">
              <el-radio-group v-model="editForm.isDynamicDataScope">
                <el-radio :label="true">是</el-radio>
                <el-radio :label="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col> -->
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="cancelEdit">取消</el-button>
          <el-button type="primary" @click="certainEdit">确定</el-button>
        </div>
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
} from '@/api/system/menu'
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
    permission: ['mgr:menu:add'],
  },
  {
    id: 2,
    name: '批量删除',
    permission: ['mgr:menu:delete'],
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
      // { name: '页签', value: 3 },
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
    // { name: '页签', value: 3 },
    { name: '按钮', value: 2 }
  ]
})
const menuTableRef = ref()
const menuIds = ref([])

onMounted(() => {
  getListData()
})

// 查询菜单
const getListData = () => {
  loading.value = true
  listMenu().then((res) => {
    const { data = [] } = res
    data.forEach(i => { menuMap.value[i.menuId] = i })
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
    editForm.value.menuType = 0
    editForm.value.parentType = -1
    editForm.value.parentId = 0
    const orderArr = menuList.value.map(i => i.orderNum)
    editForm.value.orderNum = Math.max(...orderArr) + 1
  } else if (id === 2) { // 删除
    if (menuIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的菜单！')
      return
    }
    proxy.$modal.confirm('删除时将关联删除所有子级菜单，是否继续？', '', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消删除',
    }).then(() => {
      const ids = menuIds.value.map(i => i.menuId)
      deleteMenu(ids)
    }).catch(() => {})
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
    } else if (menuType === 1 || menuType === 2 || menuType === 3) {
      editForm.value.menuType = 2
    }
    editForm.value.isFrame = 1
    editForm.value.deleteFlag = 0
    // 设置显示排序
    if (row.children && row.children.length > 0) {
      const arr = row.children.map(i => i.orderNum)
      const max = Math.max(...arr)
      editForm.value.orderNum = max + 1
    } else {
      editForm.value.orderNum = 1
    }
  })
}

// 修改菜单
const handleUpdate = (row) => {
  getMenuDetail(row.menuId).then(res => {
    const { data } = res
    editShow.value = true
    nextTick(() => {
      editForm.value = data
    })
  })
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
</script>
<style lang="scss" scoped>
.table {
  padding: 10px 15px;
  background-color: #fff;
}
</style>
