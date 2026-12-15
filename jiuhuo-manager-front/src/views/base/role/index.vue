<template>
  <div class="app-container">
    <div class="mt10">
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <el-row>
        <el-col :span="3" class="col-l">
          <div class="top flex" @click="getAll">
            <div class="flex">
              <div class="divide B3481E3"></div>
              <div class="text C404041">部门</div>
            </div>
          </div>
          <div class="content">
            <el-scrollbar :height="height - 245">
              <el-tree
                ref="treeRef"
                :data="treeList"
                draggable
                :props="{label: 'deptName', children: 'children'}"
                highlight-current
                node-key="deptId"
                :expand-on-click-node="false"
                :indent="10"
                default-expand-all
                @node-click="treeNodeClick"
              >
                <template #default="{ node }">
                  <span class="custom-tree-node">
                    <span
                      :class="node.level === 1 ? 'tree-label' : ''"
                      :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                    <span class="divider"></span>
                  </span>
                </template>
              </el-tree>
            </el-scrollbar>
          </div>
        </el-col>
        <el-col :span="21" class="col-r">
          <div class="table">
            <div class="search">
              <CommonSearch ref="commonSearchRef" placeholder="角色名称、部门名称" @search="onSearch" @input-search="onSearchFilter" />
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
              <el-table-column prop="deptNames" label="所属部门" show-overflow-tooltip></el-table-column>
              <el-table-column prop="" label="权限">
                <template #default="scope">
                  <el-link type="primary" :underline="false" :disabled="!checkPermi(['sys:buildin:role:view'])" @click="viewPermi(scope.row)">查看</el-link>
                </template>
              </el-table-column>
              <el-table-column prop="dataScopeType" label="数据范围">
                <template #default="scope">
                  <span>{{ dataSelectList.find(j => j.value === scope.row.dataScopeType)?.label || '' }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="" width="100">
                <template #header>
                  状态
                  <ColumnFilter
                    v-model:selectValue="queryParams.roleStatusList"
                    is-checkbox
                    :select-list="[
                      { name:'全部', value: 'all' },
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
              </el-table-column>
              <el-table-column prop="" label="操作" align="center">
                <template #default="scope">
                  <el-link type="primary" :underline="false" :disabled="!checkPermi(['sys:buildin:role:distribute'])" @click="distributePermi(scope.row)">分配权限</el-link>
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
        </el-col>
      </el-row>
    </div>
    <!-- 新增/修改角色 -->
    <el-dialog v-model="editRoleShow" class="jh-dialog" :width="'760px'" :close-on-click-modal="false" @close="cancelSaveRole">
      <template #header>
        <div class="title"><span></span>{{ editRoleAdd ? '新增' : '修改' }}角色</div>
      </template>
      <el-form ref="editRoleFormRef" :model="editRoleForm" :rules="editRules" label-width="100px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="角色名称：" prop="roleName" :rules="[{required: true, trigger: 'blur', message: '请输入角色名称'}]">
              <el-input v-model.trim="editRoleForm.roleName" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="所属部门：" prop="deptIds" class="gw-select-wrap">
              <CommonSelect
                v-model="editRoleForm.deptIds"
                :data="allDeptList"
                multiple
                :columns="[
                  { label: '部门名称', value: 'deptName' },
                  { label: '英文名称', value: 'deptEnName' },
                ]"
                value="deptId"
                label="deptName"
              />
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
  </div>
</template>
<script setup>
import {
  listRole,
  delRole,
  queryRoleDetail,
  addRoleApi,
  updateRoleApi,
  enableOrDisableRoleAPI,
} from '@/api/base/role'
import { queryAllDeptApi } from '@/api/base/dept'
import { useWindowSize } from '@vueuse/core'
import CommonTag from '@/components/CommonTag'
import { getCreateUserAndTime, handleTree } from '@/utils/util'
import ColumnFilter from '@/components/ColumnFilter'
import { useRouter } from 'vue-router'
import { checkPermi } from '@/utils/permission'
import CommonSearch from '@/components/CommonSearch'
import CommonSelect from '@/components/CommonSelect'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const router = useRouter()
const isLoading = ref(false)
const total = ref(0)
const pageList = ref([])
const roleIds = ref([])
const tableRef = ref([])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  roleStatusList: [],
  deptId: '',
})
const commonSearchRef = ref()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:buildin:role:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:buildin:role:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:buildin:role:delete'],
  },
  {
    name: '操作',
    permission: ['sys:buildin:role:buttons'],
    id: 4,
    children: [
      {
        id: 40,
        name: '启用',
        permission: ['sys:buildin:role:enable'],
      },
      {
        id: 41,
        name: '禁用',
        permission: ['sys:buildin:role:disabled'],
      },
    ]
  }
])
const allDeptList = ref([])
const treeList = ref([])
const treeRef = ref()
// 新增/修改角色
const editRoleShow = ref(false)
const editRoleForm = ref({})
const editRoleFormRef = ref()
const editRoleAdd = ref(false)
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
  {
    label: '自定义',
    value: 99,
  },
]
const editRules = {
  roleName: [{ required: true, trigger: 'blur', message: '请输入角色名称' }],
  deptIds: [{ required: true, trigger: 'blur', message: '请选择所属部门' }]
}

onMounted(() => {
  getDeptTree()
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

const getDeptTree = () => {
  queryAllDeptApi().then(res => {
    const data = res.data || []
    allDeptList.value = data
    treeList.value = handleTree(data, 'deptId', 'parentId', 'children')
  })
}

// 查询列表数据
const getPageList = () => {
  listRole(queryParams).then(res => {
    const { data } = res
    total.value = data.total
    pageList.value = data.list || []
    pageList.value.forEach(item => {
      const deptList = item.deptList || []
      item.deptNames = deptList.map(item => item.deptName).join(',')
    })
  })
}

// 确认状态筛选
const filterChange = () => {
  queryParams.pageNum = 1
  getPageList()
}

// 部门树点击
const treeNodeClick = (data) => {
  queryParams.deptId = data.deptId
  commonSearchRef.value.searchValue = ''
  queryParams.keyword = ''
  getPageList()
}

// 查询全部
const getAll = () => {
  queryParams.deptId = ''
  treeRef.value.setCurrentKey()
  getPageList()
}

// 操作栏事件
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    editRoleShow.value = true
    editRoleAdd.value = true
    editRoleForm.value.roleStatus = 0
    editRoleForm.value.createTime = getCreateUserAndTime().createTime
    editRoleForm.value.createName = getCreateUserAndTime().createName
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
      const p = {
        id: roleIds.value[0]
      }
      delRole(p).then(() => {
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
      const deptList = data.deptList || []
      editRoleForm.value.deptIds = deptList.map(item => item.deptId)
    })
  })
}

// 输入框搜索
const onSearch = (value) => {
  queryParams.pageNum = 1
  queryParams.keyword = value
  getPageList()
}

// 输入框输入
function onSearchFilter(value) {
  if (!value) {
    queryParams.keyword = ''
    onSearch()
  }
}

// 选择角色多选
const onSelectionChange = (val) => {
  roleIds.value = val.map(i => i.roleId)
}

// 点击查看权限
const viewPermi = (row) => {
  try {
    router.push({ name: 'BaseRolePermission', params: { roleId: row.roleId, type: 1 }})
  } catch (err) {
    proxy.$modal.msgWarning('暂无权限，请联系管理员开通！')
  }
}

// 点击分配权限
const distributePermi = (row) => {
  try {
    router.push({ name: 'BaseRolePermission', params: { roleId: row.roleId }})
  } catch (err) {
    proxy.$modal.msgWarning('暂无权限，请联系管理员开通！')
  }
}

/** **************************新增/修改角色********************** */

// 取消保存新增/修改角色
const cancelSaveRole = () => {
  editRoleShow.value = false
  editRoleAdd.value = false
  editRoleFormRef.value.resetFields()
  editRoleForm.value.roleId = ''
}

// 保存新增/修改角色
const saveRole = () => {
  editRoleFormRef.value.validate(valid => {
    if (valid) {
      let msg = ''
      let api = null
      if (editRoleAdd.value) {
        msg = '新增成功！'
        api = addRoleApi
      } else {
        msg = '修改成功！'
        api = updateRoleApi
      }
      api(editRoleForm.value).then(() => {
        proxy.$modal.msgSuccess(msg)
        cancelSaveRole()
        getPageList()
      })
    }
  })
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
</script>
<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';

.app-container {
  background-color: #fff;

  .flex {
    display: flex;
    align-items: center;
  }

  .col-l {
    border-right: 1px solid #dcdfe6;
    max-width: 169px;

    .top {
      padding: 15px;
      border-bottom: 1px solid #dcdfe6;
      cursor: pointer;
      justify-content: space-between;

      .divide {
        width: 3px;
        height: 16px;
      }

      .text {
        font-size: 14px;
        font-weight: 650;
        margin-left: 10px;
      }
    }

    .content {
      padding: 10px 0 20px 10px;

      .custom-tree-node {
        white-space: nowrap;
        overflow: hidden;
        text-overflow: ellipsis;
      }

      .tree-label {
        color: #404041;
      }

      // 每行样式
      :deep(.el-tree-node__content) {
        height: 36px;
        font-size: 14px;
      }

      :deep(.el-tree-node__content:hover) {
        color: var(--el-color-primary);
      }
    }
  }

  .col-r {
    max-width: calc(100% - 169px);
    flex: 0 0 calc(100% - 169px);

    .top {
      line-height: 40px;
      border-bottom: 10px solid $bg-color;
    }

    .table {
      padding: 10px 0 0 20px;
    }
  }
}
</style>
