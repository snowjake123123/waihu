<template>
  <div class="mt10">
    <el-row class="nav-box">
      <el-col :span="3" class="nav-left">
        <div class="list-title"><span></span>菜单</div>
        <div class="content">
          <el-scrollbar :height="height - 190">
            <div class="tree">
              <el-tree
                :data="menuList"
                :props="{ value: 'menuId', label: 'menuName', children: 'children' }"
                :default-expanded-keys="['0']"
                highlight-current
                node-key="menuId"
                @node-click="handleNodeClick"
              >
                <template #default="{ node, data }">
                  <span class="custom-tree-node">
                    <span :class="{ 'active': data.menuId === queryParams.menuId }" :style="node.level === 1 || !node.isLeaf ? 'font-weight: 600;' : ''">
                      {{ node.label }}
                    </span>
                  </span>
                </template>
              </el-tree>
            </div>
          </el-scrollbar>
        </div>
      </el-col>
      <el-col :span="21" class="nav-right">
        <ActionMenu :data="actionList" @action-click="menuClick" />
        <div class="data-content">
          <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 255" @row-click="rowClick" @selection-change="handleSelectionChange">
            <el-table-column type="selection" width="55" fixed />
            <el-table-column prop="schemeName" label="方案名称" />
            <el-table-column prop="schemeCode" label="方案标识" show-overflow-toolitp />
            <el-table-column prop="schemeType" label="方案类型" width="100">
              <template #default="scope">
                <span>{{ ['', '列表', '详情', '其他'][scope.row.schemeType] }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="createName" label="创建人" width="110" />
            <el-table-column prop="createTime" label="创建时间" width="110" />
            <el-table-column label="操作" width="120">
              <template #default="scope">
                <el-link type="primary" :underline="false" :disabled="!checkPermi(['sys:rule:field:config'])" @click="filedConfigRow(scope.row)">字段配置</el-link>
              </template>
            </el-table-column>
          </el-table>
          <pagination
            v-show="total >= 0"
            v-model:page="queryParams.pageNum"
            v-model:limit="queryParams.pageSize"
            :total="total"
            @pagination="getPageList" />
        </div>
      </el-col>
    </el-row>
    <!-- 新增/修改方案 -->
    <el-dialog v-model="editShow" width="500px" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ editForm.id ? '修改' : '新增' }}方案</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="100px" label-suffix="：">
        <el-form-item label="方案名称" prop="schemeName" :rules="[{ required: true, trigger: 'blur', message: '请输入方案名称' }]">
          <el-input v-model="editForm.schemeName" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="方案标识" prop="schemeCode" :rules="[{ required: true, trigger: 'blur', message: '请输入方案标识' }]">
          <el-input v-model="editForm.schemeCode" placeholder="请输入" :disabled="editForm.schemeType !== 3" />
        </el-form-item>
        <el-form-item label="方案类型" prop="schemeType" :rules="[{ required: true, trigger: 'change', message: '请选择方案类型' }]">
          <el-select v-model="editForm.schemeType" placeholder="请选择" style="width: 100%;" @change="schemeTypeChange">
            <el-option label="列表" :value="1"></el-option>
            <el-option label="详情" :value="2"></el-option>
            <el-option label="其他" :value="3"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item v-if="editForm.schemeType === 1 || editForm.schemeType === 3" label="模块代码" prop="mdlId" :rules="[{ required: true, trigger: 'change', message: '请选择模块' }]">
          <el-select v-model="editForm.mdlId" placeholder="请选择" style="width: 100%;">
            <el-option v-for="item in moduleList" :key="item.id" :label="item.mdlCode" :value="item.id">
              <span>{{ item.mdlName }}</span>
              <span style="float: right;">{{ item.mdlCode }}</span>
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="submitForm">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 字段配置 -->
    <el-dialog v-model="fieldShow" width="50%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelField">
      <template #header>
        <div class="title"><span />字段配置</div>
      </template>
      <el-table ref="fieldTableRef" :data="fieldList" :max-height="500" :show-header="false" :expand-row-keys="[]" row-key="id" @expand-change="fieldExpandChange" @cell-click="handleCellClick">
        <el-table-column type="expand" width="40">
          <template #default="scope">
            <div style="padding-left: 40px;">
              <el-table :data="scope.row.fieldList || []" :max-height="400">
                <el-table-column type="index" label="行号" width="60" />
                <el-table-column label="字段名称" prop="fieldName"></el-table-column>
                <el-table-column label="字段代码" prop="fieldCode"></el-table-column>
                <el-table-column width="100">
                  <template #default="column">
                    <el-switch
                      v-model="column.row.isEnableConfig"
                      :active-value="true"
                      :inactive-value="false"
                      @change="fieldEnableChange($event, column.row)"
                    />
                  </template>
                  <template #header>
                    <span style="display: flex; align-items: center;">
                      启用
                      <el-tooltip content="开启后，将在租户字段配置展示该字段。" placement="top">
                        <el-icon><question-filled /></el-icon>
                      </el-tooltip>
                    </span>
                  </template>
                </el-table-column>
                <el-table-column width="100">
                  <template #default="column">
                    <el-switch
                      v-model="column.row.tenantEnable"
                      :disabled="!column.row.isEnableConfig"
                      :active-value="true"
                      :inactive-value="false"
                      @change="fieldTenantChange($event, column.row)"
                    />
                  </template>
                  <template #header>
                    <span style="display: flex; align-items: center;">
                      租户配置
                      <el-tooltip content="开启后，允许租户在角色字段权限中进行配置是否展示。" placement="top">
                        <el-icon><question-filled /></el-icon>
                      </el-tooltip>
                    </span>
                  </template>
                </el-table-column>
                <el-table-column v-if="schemeType === 1" width="100">
                  <template #default="column">
                    <el-switch
                      v-model="column.row.isHiddenConfig"
                      :disabled="!column.row.isEnableConfig || !column.row.tenantEnable"
                      :active-value="true"
                      :inactive-value="false"
                    />
                  </template>
                  <template #header>
                    <span style="display: flex; align-items: center;">
                      默认隐藏
                      <el-tooltip content="开启后，允许租户在字段配置中配置列表是否默认隐藏该字段" placement="top">
                        <el-icon><question-filled /></el-icon>
                      </el-tooltip>
                    </span>
                  </template>
                </el-table-column>
                <el-table-column label="排序" width="130">
                  <template #default="scop">
                    <el-input-number v-model="scop.row.sort" controls-position="right" :min="1" style="width: 90px;" />
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="mdlName" width="120" />
        <el-table-column prop="mdlCode"></el-table-column>
        <el-table-column width="100">
          <template #default="scope">
            <el-link :underline="false" type="primary" :disabled="!scope.row.fieldList || scope.row.fieldList.length === 0" @click="enableAllField(scope.row)">一键启用</el-link>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelField">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveField">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import {
  queryFieldList,
  deleteField,
  addUpdateField,
  queryFieldConfigList,
  saveFieldConfig,
  queryModuleByMenuId,
  querySchemeDetail,
  copyScheme,
} from '@/api/meta/field'
import { listMenuForScheme } from '@/api/meta/menu'
import { handleTree } from '@/utils/util'
import { useWindowSize } from '@vueuse/core'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const actionList = [
  {
    id: 1,
    name: '新增',
    permission: ['sys:rule:field:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:rule:field:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:rule:field:delete'],
  },
  {
    id: 4,
    name: '复制方案',
    permission: ['sys:rule:field:copy'],
  }
]
const menuList = ref([])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  menuId: null,
  permission: ''
})
const list = ref([])
const loading = ref(false)
const total = ref(0)
const ids = ref([])
const tableRef = ref()
// 新增/修改
const editShow = ref(false)
const editForm = ref({})
const editFormRef = ref()
const moduleList = ref([]) // 模块列表
// 字段配置
const fieldShow = ref(false)
const fieldList = ref([])
const fieldTableRef = ref()
const schemeId = ref('')
const schemeType = ref(-1)

onMounted(() => {
  getAllMenu()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 查询数据
const getPageList = () => {
  loading.value = true
  queryFieldList(queryParams).then(res => {
    loading.value = false
    const { data } = res
    list.value = data.list
    total.value = data.total
  }).catch(() => (loading.value = false))
}

// 查询全部菜单
const getAllMenu = () => {
  listMenuForScheme().then(res => {
    const { data } = res
    if (data && data.length > 0) {
      const array = data.filter(i => i.menuType !== 2)
      menuList.value = handleTree(array, 'menuId', 'parentId', 'children')
    }
  })
}

// 菜单点击
const handleNodeClick = (item) => {
  if (!item.children || item.children.length === 0) {
    if (queryParams.menuId === item.menuId) {
      return
    }
    queryParams.menuId = item.menuId
    queryParams.permission = item.permission
    getPageList()
  }
}

// 操作菜单
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    if (!queryParams.menuId) {
      proxy.$modal.msgWarning('请选择菜单')
      return
    }
    editShow.value = true
    editForm.value.menuId = queryParams.menuId
    editForm.value.id = undefined
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的方案')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('只能修改一个方案')
      return
    }
    getSchemeDetail()
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的方案')
      return
    }
    proxy.$modal.confirm('确定删除已选择的方案？').then(() => {
      const arr = ids.value.map(i => i.id)
      deleteField(arr).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        getPageList()
      })
    }).catch(() => { })
  } else if (id === 4) { // 复制方案
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要复制的方案')
      return
    }
    proxy.$modal.confirm('确定复制已选择的方案？').then(() => {
      const arr = ids.value.map(i => i.id)
      copyScheme(arr).then(() => {
        proxy.$modal.msgSuccess('复制成功')
      })
    }).catch(() => { })
  }
}

// 查询方案详情
const getSchemeDetail = () => {
  const item = ids.value[0]
  querySchemeDetail(item.id).then(res => {
    const { data } = res
    editShow.value = true
    const schemeType = data.schemeType
    if (schemeType === 1 || schemeType === 3) {
      getModuleList()
    }
    nextTick(() => {
      editForm.value = data
    })
  })
}

// 多选
const handleSelectionChange = (val) => {
  ids.value = val
}

// 方案类型改变
const schemeTypeChange = (val) => {
  if (val === 1) {
    editForm.value.schemeCode = `${queryParams.permission}:list`
    getModuleList()
  } else if (val === 2) {
    editForm.value.schemeCode = `${queryParams.permission}:detail`
  } else if (val === 3) {
    editForm.value.schemeCode = `${queryParams.permission}:`
    getModuleList()
  }
}

// 查询可选择的模块
const getModuleList = () => {
  queryModuleByMenuId(queryParams.menuId).then(res => {
    moduleList.value = res.data || []
  })
}

// 新增/修改方案
const submitForm = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      addUpdateField(editForm.value).then(() => {
        const msg = editForm.value.id ? '修改成功' : '新增成功'
        proxy.$modal.msgSuccess(msg)
        cancelSubmit()
        getPageList()
      })
    }
  })
}

// 取消新增/修改方案
const cancelSubmit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value.id = undefined
}

// 字段配置点击
const filedConfigRow = (row) => {
  fieldShow.value = true
  schemeId.value = row.id
  schemeType.value = row.schemeType
  queryFieldConfigList(row.id).then(res => {
    const { data } = res
    fieldList.value = data || []
  })
}
// 字段配置展开/折叠
const fieldExpandChange = () => {

}

// 字段配置cell点击
const handleCellClick = (row, column) => {
  const arr = ['mdlName', 'mdlCode', 'dbTables']
  if (arr.indexOf(column.property) !== -1) {
    fieldTableRef.value.toggleRowExpansion(row)
  }
}

// 启用/禁用点击
const fieldEnableChange = (val, row) => {
  if (!val) {
    row.tenantEnable = false
    row.isHiddenConfig = false
  }
}

// 租户配置点击
const fieldTenantChange = (val, row) => {
  if (!val) {
    row.isHiddenConfig = false
  }
}

// 一键启用点击
const enableAllField = (row) => {
  const list = row.fieldList || []
  list.forEach(item => {
    item.isEnableConfig = true
    item.tenantEnable = true
  })
}

// 取消字段配置
const cancelField = () => {
  fieldShow.value = false
  schemeType.value = -1
  schemeId.value = ''
  fieldList.value = []
}

// 保存字段配置
const saveField = () => {
  const arr = []
  fieldList.value.forEach(item => {
    item.fieldList?.forEach(itm => {
      arr.push(itm)
    })
  })
  const d = {
    schemeId: schemeId.value,
    list: arr,
  }
  saveFieldConfig(d).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelField()
  })
}

</script>
<style lang="scss" scoped>
  .nav-box {
    background-color: #fff;
    .nav-left {
      padding: 12px 0;
      width: 200px;
      border-right: 1px solid rgb(235, 238, 241);
      .list-title {
        display: flex;
        font-weight: 600;
        font-size: 14px;
        align-items: center;
        margin: 0 0;
        padding: 0 0 15px 15px;

        span {
          width: 3px;
          height: 16px;
          margin-right: 10px;
          background: #3481E3;
        }
      }

      .content {
        padding: 10px 10px 0 10px;
        border-top: 1px solid #dcdfe6;
        .tree {
          // 每行样式
          :deep(.el-tree-node__content) {
            height: 36px;
            font-size: 14px;
          }
          :deep(.el-tree-node__content:hover) {
            color: var(--el-color-primary);
          }
          .active {
            color: var(--el-color-primary);
          }
        }
      }
    }

    .nav-right {
      .data-content {
        padding: 15px 0 0 20px;
      }
    }
  }
</style>
