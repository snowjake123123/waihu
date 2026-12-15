<template>
  <div class="app-container">
    <div class="mt10">
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <div class="search">
        <el-input
          v-model.trim="queryParams.keyword"
          placeholder="角色名称"
          style="width:520px"
          @keyup.enter="onSearch"
        >
          <template #append>
            <el-button :icon="Search" @click="onSearch"></el-button>
          </template>
        </el-input>
      </div>
      <el-table
        ref="tableRef"
        v-loading="isLoading"
        :data="pageList"
        :height="height - 300"
        @row-click="rowClick"
        @selection-change="onSelectionChange">
        <el-table-column type="selection" width="38" />
        <el-table-column type="index" width="55" label="行号" fixed>
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="roleName" label="角色名称" show-overflow-tooltip></el-table-column>
        <el-table-column prop="" label="用户">
          <template #default="scope">
            <el-link type="primary" :underline="false" :disabled="!checkPermi(['mgr:role:user:view'])" @click="viewUserClick(scope.row)">查看</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="" label="权限">
          <template #default="scope">
            <el-link type="primary" :underline="false" :disabled="!checkPermi(['mgr:role:permi:view'])" @click="viewPermi(scope.row)">查看</el-link>
          </template>
        </el-table-column>
        <!-- <el-table-column prop="" width="100">
          <template #header>
            状态
            <ColumnFilter
              v-model:selectValue="queryParams.roleStatusList"
              is-checkbox
              :select-list="[
                { name:'启用', value: 0 },
                { name:'禁用', value: 1 }
              ]"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <CommonTag
              :data="[
                { name: '启用', value: 0, type: 'success' },
                { name: '禁用', value: 1, type: 'danger' }
              ]"
              :value="scope.row.roleStatus"
            />
          </template>
        </el-table-column> -->
        <el-table-column prop="" label="操作" align="center">
          <template #default="scope">
            <el-link type="primary" :underline="false" :disabled="!checkPermi(['mgr:role:permi:distribute'])" @click="distributePermi(scope.row)">分配权限</el-link>
            <el-link type="primary" :underline="false" style="margin-left: 20px;" :disabled="!checkPermi(['mgr:role:user:distribute'])" @click="addUserClick(scope.row)">选择用户</el-link>
          </template>
        </el-table-column>
        <el-table-column prop="createName" label="创建人" show-overflow-tooltip></el-table-column>
        <el-table-column prop="createTime" label="创建时间"></el-table-column>
        <el-table-column prop="remarks" label="描述" :min-width="100" show-overflow-tooltip></el-table-column>
      </el-table>
      <pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getPageList" />
    </div>
    <!-- 新增/修改角色 -->
    <el-dialog v-model="editRoleShow" class="jh-dialog" :width="'760px'" :close-on-click-modal="false" @close="cancelSaveRole">
      <template #header>
        <div class="title"><span></span>{{ editRoleAdd ? '新增' : '修改' }}角色</div>
      </template>
      <el-form ref="editRoleFormRef" :model="editRoleForm" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="角色名称：" prop="roleName" :rules="[{required: true, trigger: 'blur', message: '请输入角色名称'}]">
              <el-input v-model.trim="editRoleForm.roleName" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人：">
              <el-input v-model="editRoleForm.createName" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建时间：">
              <el-input v-model="editRoleForm.createTime" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="描述：" prop="remarks">
              <el-input
                v-model.trim="editRoleForm.remarks"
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
          <el-button @click="cancelSaveRole">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveRole">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 查看用户 -->
    <el-dialog v-model="viewUserShow" class="jh-dialog" width="55%" append-to-body @close="cancelViewUser">
      <template #header>
        <div class="title"><span></span>查看用户</div>
      </template>
      <div class="search">
        <div class="modal-search">
          <CommonSearch ref="viewUserSearchRef" placeholder="员工工号、中文姓名、工作电话" @search="viewUserSearch" />
        </div>
      </div>
      <el-table v-loading="viewUserLoading" :data="viewUserList" height="500">
        <el-table-column type="index" width="80" label="行号" fixed>
          <template #default="scope">
            <span>{{ (viewUserParams.pageNum - 1) * viewUserParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="userNo" label="员工工号"></el-table-column>
        <el-table-column prop="nameCn" label="中文姓名" show-overflow-tooltip></el-table-column>
        <el-table-column prop="nameEn" label="英文名" show-overflow-tooltip></el-table-column>
        <el-table-column prop="phone" label="工作电话"></el-table-column>
        <!-- <el-table-column prop="createName" label="创建人" show-overflow-tooltip></el-table-column>
        <el-table-column prop="createTime" label="创建时间"></el-table-column> -->
      </el-table>
      <pagination
        v-show="viewUserTotal > 0"
        v-model:page="viewUserParams.pageNum"
        v-model:limit="viewUserParams.pageSize"
        :total="viewUserTotal"
        @pagination="getViewUserList" />
    </el-dialog>
    <!-- 选择用户 -->
    <el-dialog v-model="addUsrShow" class="jh-dialog" width="55%" :close-on-click-modal="false" append-to-body @close="cancelAddUsr">
      <template #header>
        <div class="title"><span></span>选择用户</div>
      </template>
      <div class="search">
        <div class="modal-search">
          <CommonSearch ref="addUsrSearchRef" placeholder="员工工号、中文姓名、工作电话" @search="addUsrSearch" />
        </div>
      </div>
      <el-table ref="addUsrTableRef" v-loading="addUsrLoading" :data="addUsrList" height="500" @selection-change="onSelectionAddUsr">
        <el-table-column type="selection" min-width="38" />
        <el-table-column type="index" width="80" label="行号" fixed>
          <template #default="scope">
            <span>{{ (addUsrParams.pageNum - 1) * addUsrParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="userNo" label="员工工号"></el-table-column>
        <el-table-column prop="nameCn" label="中文姓名" show-overflow-tooltip></el-table-column>
        <el-table-column prop="nameEn" label="英文名" show-overflow-tooltip></el-table-column>
        <el-table-column prop="phone" label="工作电话"></el-table-column>
        <el-table-column prop="createName" label="创建人" show-overflow-tooltip></el-table-column>
        <el-table-column prop="createTime" label="创建时间"></el-table-column>
      </el-table>
      <pagination
        v-show="addUsrTotal > 0"
        v-model:page="addUsrParams.pageNum"
        v-model:limit="addUsrParams.pageSize"
        :total="addUsrTotal"
        @pagination="getAddUsrList" />
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelAddUsr">取消</el-button>
          <el-button :loading="addUsrSaveLoading" type="primary" style="margin-left: 30px;" @click="certainAddUsr">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 查看权限/分配权限 -->
    <el-dialog v-model="permiShow" width="40%" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelPermi">
      <template #header>
        <div class="title"><span />{{ permiType === 2 ? '查看权限' : '分配权限' }}</div>
      </template>
      <el-form ref="permiFormRef" :model="permiForm" label-width="100px" label-suffix="：">
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="permiForm.roleName" placeholder="" disabled />
        </el-form-item>
        <el-form-item label="菜单配置">
          <el-scrollbar :height="height * 0.5" style="width: 100%;">
            <el-tree
              ref="permiTreeRef"
              :data="menuList"
              class="tree-border"
              show-checkbox
              default-expand-all
              :check-on-click-node="true"
              :expand-on-click-node="false"
              node-key="menuId"
              :disabled="permiType === 2"
              :props="{ label: 'menuName', children: 'children' }"
            ></el-tree>
          </el-scrollbar>
        </el-form-item>
      </el-form>
      <template v-if="permiType === 1" #footer>
        <span class="dialog-footer">
          <el-button @click="cancelPermi">取消</el-button>
          <el-button :loading="permiSubmitLoading" type="primary" style="margin-left: 30px;" @click="submitPermi">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { Search } from '@element-plus/icons-vue'
import {
  listRole,
  delRole,
  queryRoleDetail,
  addUpdateRoleApi,
  enableOrDisableRoleAPI,
  addUserToRoleApi,
  queryUsrByRoleId,
  saveRolePermission,
  queryPermiByRoleId,
} from '@/api/system/role'
import { queryUserMenuListApi } from '@/api/system/menu'
import { queryUserPageApi } from '@/api/system/user'
import { useWindowSize } from '@vueuse/core'
// import CommonTag from '@/components/CommonTag'
import { getCreateUserAndTime, handleTree } from '@/utils/util'
// import ColumnFilter from '@/components/ColumnFilter'
import CommonSearch from '@/components/CommonSearch'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const isLoading = ref(false)
const total = ref(0)
const pageList = ref([])
const roleIds = ref([])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  roleStatusList: [],
})
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['mgr:role:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['mgr:role:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['mgr:role:delete'],
  },
  // {
  //   name: '操作',
  //   permission: ['mgr:role:buttons'],
  //   id: 4,
  //   children: [
  //     {
  //       id: 40,
  //       name: '启用',
  //       permission: ['mgr:role:enable'],
  //     },
  //     {
  //       id: 41,
  //       name: '禁用',
  //       permission: ['mgr:role:disabled'],
  //     },
  //   ]
  // }
])
// 新增/修改角色
const editRoleShow = ref(false)
const editRoleForm = ref({})
const editRoleFormRef = ref()
const editRoleAdd = ref(false)
// 查看用户
const viewUserShow = ref(false)
const viewUserList = ref([])
const viewUserTotal = ref(0)
const viewUserLoading = ref(false)
const viewUserParams = reactive({
  roleIds: [],
  pageNum: 1,
  pageSize: 20,
  keyword: ''
})
const viewUserSearchRef = ref()
// 添加用户
const addUsrShow = ref(false)
const addUsrList = ref([])
const addUsrTotal = ref(0)
const addUsrLoading = ref(false)
const addUsrParams = reactive({
  roleId: '',
  pageNum: 1,
  pageSize: 20,
  keyword: ''
})
const addUsrSearchRef = ref()
const addUsrIds = ref([])
const addUsrSaveLoading = ref(false)
const addUsrTableRef = ref()
// 分配/查看权限
const permiShow = ref(false)
const permiType = ref(-1) // 1-分配权限 2-查看权限
const permiForm = ref({})
const menuList = ref([])
const permiFormRef = ref()
const permiTreeRef = ref()
const tableRef = ref()
const permiSubmitLoading = ref(false)

onMounted(() => {
  getPageList()
})

const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 查询列表数据
const getPageList = () => {
  listRole(queryParams).then(res => {
    const { data } = res
    total.value = data.total
    pageList.value = data.records
  })
}

// 确认状态筛选
// const filterChange = () => {
//   queryParams.pageNum = 1
//   getPageList()
// }

// 操作栏事件
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    editRoleShow.value = true
    editRoleAdd.value = true
    editRoleForm.value.roleStatus = 0
    editRoleForm.value.createTime = getCreateUserAndTime().createTime
    editRoleForm.value.createName = getCreateUserAndTime().createName
    editRoleForm.value.roleId = null
  } else if (id === 2) { // 修改
    if (roleIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的角色！')
      return
    }
    if (roleIds.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改！')
      return
    }
    editRoleAdd.value = false
    getRoleDetail()
  } else if (id === 3) { // 删除
    if (roleIds.value.length <= 0) {
      proxy.$modal.msgWarning('请选择要删除的角色！')
      return
    }
    if (roleIds.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选删除！')
      return
    }
    proxy.$modal.confirm('您确定要删除选中的角色吗？').then(() => {
      delRole(roleIds.value).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        getPageList()
      }).catch(() => { })
    }).catch(() => { })
  } else if (id === 40) { // 启用
    if (roleIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要启用的角色！')
      return
    }
    proxy.$modal.confirm('您确定要启用选中的角色吗？').then(() => {
      setEnableOrDisableRole(0)
    }).catch(() => { })
  } else if (id === 41) { // 禁用
    if (roleIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要禁用的角色！')
      return
    }
    proxy.$modal.confirm('您确定要禁用选中的角色吗？').then(() => {
      setEnableOrDisableRole(1)
    }).catch(() => { })
  }
}

// 启用/禁用
const setEnableOrDisableRole = (status) => {
  const d = {
    idList: roleIds.value,
    status
  }
  enableOrDisableRoleAPI(d).then(() => {
    const text = status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(
      `${text}成功!`
    )
    getPageList()
  }).catch(() => {})
}

// 查询角色详情
const getRoleDetail = () => {
  queryRoleDetail(roleIds.value[0]).then(res => {
    editRoleShow.value = true
    const { data = {}} = res
    nextTick(() => {
      editRoleForm.value = data
    })
  })
}

// 输入框搜索
const onSearch = () => {
  queryParams.pageNum = 1
  getPageList()
}

// 选择角色多选
const onSelectionChange = (val) => {
  roleIds.value = val.map(i => i.roleId)
}

// 点击查看用户
const viewUserClick = (row) => {
  viewUserParams.roleIds = [row.roleId]
  viewUserShow.value = true
  getViewUserList()
}

// 点击选择用户
const addUserClick = (row) => {
  addUsrParams.roleId = row.roleId
  addUsrShow.value = true
  queryUsrByRoleId(row.roleId).then(res => {
    const { data = [] } = res
    getAddUsrList(data?.map(i => i.userId))
  }).catch(() => {
    getAddUsrList()
  })
}

// 点击查看权限
const viewPermi = (row) => {
  permiType.value = 2
  permiForm.value.roleId = row.roleId
  permiForm.value.roleName = row.roleName
  queryPermiByRoleId(row.roleId).then(res => {
    const { data } = res
    permiForm.value.hasMenus = data?.hasMenus || []
    getPermiMenu()
  }).catch(() => {
    getPermiMenu()
  })
}

// 点击分配权限
const distributePermi = (row) => {
  permiType.value = 1
  permiForm.value.roleId = row.roleId
  permiForm.value.roleName = row.roleName
  queryPermiByRoleId(row.roleId).then(res => {
    const { data } = res
    permiForm.value.hasMenus = data?.hasMenus || []
    getPermiMenu()
  }).catch(() => {
    getPermiMenu()
  })
}

/** **************************新增/修改角色********************** */

// 取消保存新增/修改角色
const cancelSaveRole = () => {
  editRoleShow.value = false
  editRoleAdd.value = false
  editRoleFormRef.value.resetFields()
  editRoleForm.value.roleId = null
}

// 保存新增/修改角色
const saveRole = () => {
  editRoleFormRef.value.validate(valid => {
    if (valid) {
      let msg = ''
      if (editRoleAdd.value) {
        msg = '新增成功！'
      } else {
        msg = '修改成功！'
      }
      addUpdateRoleApi(editRoleForm.value).then(() => {
        proxy.$modal.msgSuccess(msg)
        cancelSaveRole()
        getPageList()
      })
    }
  })
}


/** **************************查看用户********************** */

// 根据角色id查询用户列表
const getViewUserList = () => {
  viewUserLoading.value = true
  queryUserPageApi(viewUserParams).then(res => {
    const { data } = res
    viewUserLoading.value = false
    viewUserList.value = data.records || []
    viewUserTotal.value = data.total
  }).catch(() => { viewUserLoading.value = false })
}

// 取消查看用户
const cancelViewUser = () => {
  viewUserShow.value = false
  viewUserParams.roleId = ''
  viewUserParams.keyword = ''
  viewUserSearchRef.value.searchValue = ''
}

// 查看用户搜索
const viewUserSearch = (value) => {
  viewUserParams.keyword = value
  viewUserParams.pageNum = 1
  getViewUserList()
}

/** **************************选择用户********************** */

// 根据角色id查询用户列表
const getAddUsrList = (list = []) => {
  addUsrLoading.value = true
  queryUserPageApi(addUsrParams).then(res => {
    const { data } = res
    addUsrLoading.value = false
    addUsrList.value = data.records || []
    addUsrTotal.value = data.total
    addUsrList.value.forEach(item => {
      if (list.indexOf(item.userId) !== -1) {
        nextTick(() => {
          addUsrTableRef.value.toggleRowSelection(item)
        })
      }
    })
  }).catch(() => { addUsrLoading.value = false })
}

// 用户多选
const onSelectionAddUsr = (val) => {
  addUsrIds.value = val.map(i => i.userId)
}

// 取消查看用户
const cancelAddUsr = () => {
  addUsrShow.value = false
  addUsrParams.roleId = ''
  addUsrParams.keyword = ''
  addUsrSearchRef.value.searchValue = ''
}

// 查看用户搜索
const addUsrSearch = (value) => {
  addUsrParams.keyword = value
  addUsrParams.pageNum = 1
  getAddUsrList()
}

// 确定选择用户
const certainAddUsr = () => {
  if (addUsrIds.value.length === 0) {
    proxy.$modal.msgWarning('请选择要添加的用户！')
    return
  }
  const d = {
    roleId: addUsrParams.roleId,
    userIds: addUsrIds.value,
  }
  addUsrSaveLoading.value = true
  addUserToRoleApi(d).then(() => {
    addUsrSaveLoading.value = false
    proxy.$modal.msgSuccess('添加成功！')
    cancelAddUsr()
  }).catch(() => {
    addUsrSaveLoading.value = false
  })
}

/** **************************授权/查看权限********************** */

// 查询全部菜单
const getPermiMenu = () => {
  queryUserMenuListApi().then(res => {
    const { data } = res
    permiShow.value = true
    if (data && data.length > 0) {
      if (permiType.value === 2) {
        data.forEach(i => {
          i.disabled = true
        })
      }
      menuList.value = handleTree(data, 'menuId', 'parentId', 'children')
    }
    if (permiForm.value.hasMenus && permiForm.value.hasMenus.length > 0) {
      permiForm.value.hasMenus.forEach((v) => {
        nextTick(() => {
          permiTreeRef.value.setChecked(v, true, false)
        })
      })
    }
  })
}

// 保存授权
const submitPermi = () => {
  permiFormRef.value.validate(valid => {
    if (valid) {
      // 被选中的菜单节点
      const checkedKeys = permiTreeRef.value.getCheckedKeys()
      // 半选中的菜单节点
      const halfCheckedKeys = permiTreeRef.value.getHalfCheckedKeys()
      const menuIds = checkedKeys.concat(halfCheckedKeys)
      if (menuIds.length === 0) {
        proxy.$modal.msgWarning('请选择要授权的菜单！')
        return
      }
      const d = {
        hasMenus: menuIds,
        roleId: permiForm.value.roleId,
        roleName: permiForm.value.roleName
      }
      permiSubmitLoading.value = true
      saveRolePermission(d).then(() => {
        permiSubmitLoading.value = false
        proxy.$modal.msgSuccess('保存成功！')
        cancelPermi()
      }).catch(() => {
        permiSubmitLoading.value = false
      })
    }
  })
}
// 取消授权
const cancelPermi = () => {
  permiShow.value = false
  permiFormRef.value.resetFields()
  permiForm.value.roleId = ''
  permiForm.value.roleName = ''
  permiForm.value.hasMenus = []
}
</script>
<style lang="scss" scoped>
.app-container {
  .search {
    background-color: #fff;
    padding: 15px 20px;
  }
}
</style>
