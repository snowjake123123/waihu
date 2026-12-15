<template>
  <div class="mt10">
    <el-row class="nav-box">
      <el-col :span="3" class="nav-left">
        <div class="list-title"><span></span>单据</div>
        <div class="content">
          <el-scrollbar :height="height - 190">
            <div class="tree">
              <el-tree
                ref="templateRef"
                :data="treeList"
                :props="{ label: 'tname', children: 'billList' }"
                node-key="tid"
                default-expand-all
                :expand-on-click-node="true"
                highlight-current
                @node-click="handleNodeClick">
                <template #default="{ node }">
                  <span class="custom-tree-node">
                    <span :class="node.level === 1 ? 'tree-label' : ''" :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                  </span>
                </template>
              </el-tree>
            </div>
          </el-scrollbar>
        </div>
      </el-col>
      <el-col :span="8" class="nav-right" style="border-right: 1px solid #dcdfe6;">
        <ActionMenu :data="actionList" @action-click="menuClick" />
        <div class="data-content" style="padding-right: 15px;">
          <el-table ref="tableRef" v-loading="loading" :data="list" highlight-current-row :height="height - 255" @row-click="rowClick" @selection-change="handleSelectionChange">
            <el-table-column type="selection" width="55" fixed />
            <el-table-column prop="dataName" label="数据源名称" />
            <el-table-column prop="dataCode" label="数据源代码" />
            <el-table-column label="操作" width="120">
              <template #default="scope">
                <el-link :underline="false" type="primary" :disabled="!checkPermi(['sys:rule:template:field:config'])" @click="fieldConfigClick(scope.row.templateDataId)">字段配置</el-link>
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
      <el-col v-if="dataId" :span="13" class="nav-right">
        <ActionMenu :data="fieldActionData" @action-click="fieldActionClick" />
        <div class="data-content">
          <el-table
            ref="fieldTableRef"
            :data="fieldList"
            row-key="dataColumnId"
            :tree-props="{ children: 'children'}"
            :height="height - 180"
            @cell-click="handleCellClick"
          >
            <el-table-column prop="columnName" label="字段名称"></el-table-column>
            <el-table-column prop="columnCode" label="字段代码"></el-table-column>
            <el-table-column prop="isArray" label="是否数组" width="90">
              <template #default="scope">
                <span v-if="scope.row.isArray">是</span>
                <span v-else>否</span>
              </template>
            </el-table-column>
            <el-table-column prop="sort" label="排序" width="70"></el-table-column>
            <el-table-column label="操作" width="270">
              <template #default="scope">
                <el-button
                  text
                  type="primary"
                  icon="Plus"
                  class="btn"
                  @click="addFieldRow(scope.row)"
                >新增</el-button>
                <el-button
                  text
                  type="primary"
                  class="btn"
                  @click="batchAddFieldRow(scope.row.dataColumnId)"
                >选择字段</el-button>
                <el-button
                  text
                  type="warning"
                  icon="Edit"
                  class="btn"
                  @click="editFieldRow(scope.row)"
                >修改</el-button>
                <el-button
                  :disabled="scope.row.children && scope.row.children.length > 0"
                  text
                  type="danger"
                  icon="Delete"
                  class="btn"
                  @click="deleteFieldRow(scope.row.dataColumnId)"
                >删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </el-col>
    </el-row>
    <!-- 新增/修改数据源 -->
    <el-dialog v-model="editShow" width="500px" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ editForm.id ? '修改' : '新增' }}数据源</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="100px" label-suffix="：">
        <el-form-item label="数据源名称" prop="dataName" :rules="[{ required: true, trigger: 'blur', message: '请输入数据源名称' }]">
          <el-input v-model="editForm.dataName" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="数据源代码" prop="dataCode" :rules="[{ required: true, trigger: 'blur', message: '请输入数据源代码' }]">
          <el-input v-model="editForm.dataCode" placeholder="请输入" />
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
      <div class="fieldConfig">
        <el-tabs v-model="activeField" @tab-click="handleTabChange">
          <el-tab-pane v-for="(item, index) in fieldList" :key="index" :label="`${item.mdlName}(${item.mdlCode})`" :name="item.templateDataMdlId"></el-tab-pane>
        </el-tabs>
        <ActionMenu :data="queryParams.billId === '-1' ? fieldMenus.slice(0, fieldMenus.length - 1) : fieldMenus" class="mt10" @action-click="fieldMenuAction" />
        <el-table :data="fieldTableList" :height="500" class="mt10" @selection-change="multiSelectField">
          <el-table-column type="selection" width="55" fixed />
          <el-table-column type="index" label="行号" width="80" fixed />
          <el-table-column label="字段名称" prop="fieldName">
            <template #default="column">
              <el-input v-model="column.row.fieldName" maxlength="100" />
            </template>
          </el-table-column>
          <el-table-column label="字段代码" prop="fieldCode">
            <template #default="column">
              <el-input v-model="column.row.fieldCode" maxlength="100" />
            </template>
          </el-table-column>
        </el-table>
      </div>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelField">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveField">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 选择字段 -->
    <el-dialog v-model="selectShow" width="50%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSelect">
      <template #header>
        <div class="title"><span />选择字段</div>
      </template>
      <el-row class="nav-box">
        <el-col :span="4" class="nav-left">
          <div class="list-title"><span></span>单据</div>
          <div class="content">
            <el-scrollbar :height="500">
              <div class="tree">
                <el-tree
                  ref="templateRef"
                  :data="selectModuleList"
                  :props="{ label: 'tname', children: 'billList' }"
                  node-key="tid"
                  :expand-on-click-node="true"
                  highlight-current
                  @node-click="selectNodeClick">
                  <template #default="{ node }">
                    <span class="custom-tree-node">
                      <span :class="node.level === 1 ? 'tree-label' : ''" :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                    </span>
                  </template>
                </el-tree>
              </div>
            </el-scrollbar>
          </div>
        </el-col>
        <el-col :span="20">
          <el-table ref="selectTableRef" :data="selectList" :max-height="500" :show-header="false" :expand-row-keys="[]" row-key="id" @cell-click="handleSelectCellClick">
            <el-table-column type="expand" width="40">
              <template #default="scope">
                <div style="padding-left: 40px;">
                  <el-table :data="scope.row.fieldList || []" :max-height="240" @selection-change="selectSelectionChange(scope.row, $event)">
                    <el-table-column type="selection" width="55" fixed />
                    <el-table-column type="index" label="行号" width="60" fixed />
                    <el-table-column label="字段名称" prop="fieldName"> </el-table-column>
                    <el-table-column label="字段代码" prop="fieldCode"></el-table-column>
                  </el-table>
                </div>
              </template>
            </el-table-column>
            <el-table-column prop="mdlName" />
          </el-table>
        </el-col>
      </el-row>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSelect">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveSelect">确定</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 字段配置新增/修改 -->
    <el-dialog v-model="fieldEditShow" width="500px" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelFieldEdit">
      <template #header>
        <div class="title"><span />{{ fieldEditForm.dataColumnId ? '修改' : '新增' }}字段</div>
      </template>
      <el-form ref="fieldEditFormRef" :model="fieldEditForm" label-width="100px" label-suffix="：">
        <el-form-item label="字段名称" prop="columnName" :rules="[{ required: true, trigger: 'blur', message: '请输入字段名称' }]">
          <el-input v-model="fieldEditForm.columnName" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="字段代码" prop="columnCode" :rules="[{ required: true, trigger: 'blur', message: '请输入字段代码' }]">
          <el-input v-model="fieldEditForm.columnCode" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="显示排序" prop="sort" :rules="[{ required: true, trigger: 'blur', message: '请输入显示排序' }]">
          <el-input-number
            v-model="fieldEditForm.sort"
            controls-position="right"
            :min="1"
            style="width:100%"
          />
        </el-form-item>
        <el-form-item label="是否数组" prop="isArray">
          <el-radio-group v-model="fieldEditForm.isArray">
            <el-radio :label="true">是</el-radio>
            <el-radio :label="false">否</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelFieldEdit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveFieldEdit">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { useWindowSize } from '@vueuse/core'
import { queryBillPrintTree, queryFieldConfigList } from '@/api/meta/bill'
import {
  queryPrintDataList,
  saveTemplateOrigin,
  deleteTemplateOrigin,
  getOriginDataById,
  saveOriginDataField,
  saveDataFieldSingle,
  deleteDataField,
  saveDataFieldBatch,
} from '@/api/meta/print_data'
import ActionMenu from '@/components/ActionMenu'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const actionList = [
  {
    id: 1,
    name: '新增',
    permission: ['sys:rule:template:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:rule:template:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:rule:template:delete'],
  },
]
const treeList = ref([])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  billId: null,
})
const list = ref([])
const loading = ref(false)
const total = ref(0)
const ids = ref([])
// 新增/修改数据源
const editShow = ref(false)
const editForm = ref({})
const editFormRef = ref()
// 字段配置
const fieldList = ref([])
const fieldActionData = ref([
  {
    id: 1,
    name: '新增'
  },
  {
    id: 2,
    name: '选择字段'
  }
])
const fieldTableRef = ref()
const fieldColumnId = ref('')
// 字段配置新增/修改
const fieldEditShow = ref(false)
const fieldEditForm = ref({})
const fieldEditFormRef = ref()

const fieldShow = ref(false)
const dataId = ref('')
const activeField = ref('')
const fieldTableList = ref([])
const fieldSelectIds = ref([])
const tableRef = ref()
const fieldMenus = ref([
  {
    id: 1,
    name: '新增'
  },
  {
    id: 2,
    name: '删除'
  },
  {
    id: 3,
    name: '选择字段'
  }
])
// 选择字段
const selectShow = ref(false)
const selectModuleList = ref([])
const selectList = ref([])
const selectMap = ref({})
const selectTableRef = ref()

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
  queryPrintDataList(queryParams).then(res => {
    loading.value = false
    const { data } = res
    list.value = data.list
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 查询菜单单据树
const getAllMenu = () => {
  queryBillPrintTree().then(res => {
    const { data } = res
    data.forEach(item => {
      item.tid = item.moduleId
      item.tname = item.moduleName
      item?.billList.forEach(itm => {
        itm.tid = itm.id
        itm.tname = itm.billName
      })
    })
    treeList.value = data
  })
}

// 菜单点击
const handleNodeClick = (data, node) => {
  if ((node.isLeaf && node.level !== 1) || data.moduleId === '-1') {
    if (queryParams.billId === data.id) {
      return
    }
    queryParams.billId = data.tid
    dataId.value = ''
    fieldList.value = []
    getPageList()
  }
}

// 操作菜单
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    if (!queryParams.billId) {
      proxy.$modal.msgWarning('请选择单据')
      return
    }
    editShow.value = true
    editForm.value.billId = queryParams.billId
    editForm.value.templateDataId = undefined
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的数据源')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('只能修改一个数据源')
      return
    }
    const item = ids.value[0]
    editForm.value.templateDataId = item.templateDataId
    editForm.value.dataName = item.dataName
    editForm.value.dataCode = item.dataCode
    editForm.value.billId = item.billId
    editShow.value = true
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的数据源')
      return
    }
    proxy.$modal.confirm('确定删除已选择的数据源？').then(() => {
      const arr = ids.value.map(i => i.templateDataId)
      deleteTemplateOrigin(arr).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        getPageList()
        fieldList.value = []
      })
    }).catch(() => { })
  }
}

// 多选
const handleSelectionChange = (val) => {
  ids.value = val
}

// 新增/修改数据源保存
const submitForm = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      saveTemplateOrigin(editForm.value).then(() => {
        const msg = editForm.value.id ? '修改成功' : '新增成功'
        proxy.$modal.msgSuccess(msg)
        cancelSubmit()
        getPageList()
      })
    }
  })
}

// 取消新增/修改数据源
const cancelSubmit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value.templateDataId = undefined
}

// 字段配置cell点击
const handleCellClick = (row, column) => {
  const arr = ['columnName', 'columnCode']
  if (arr.indexOf(column.property) !== -1) {
    fieldTableRef.value.toggleRowExpansion(row)
  }
}

// 字段配置点击
const fieldConfigClick = (templateDataId) => {
  if (dataId.value === templateDataId) {
    return
  }
  dataId.value = templateDataId
  getFieldList()
}

/** **************************************字段配置************************************* */

// 查询字段列表
const getFieldList = () => {
  getOriginDataById(dataId.value).then(res => {
    const { data } = res
    fieldList.value = data || []
  })
}

// 字段配置菜单点击
const fieldActionClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    fieldEditShow.value = true
    fieldEditForm.value.isArray = false
    fieldEditForm.value.parentId = 0
  } else if (id === 2) { // 选择字段
    selectShow.value = true
    selectModuleList.value = treeList.value.filter(i => i.moduleId !== '-1')
  }
}

// 单个新增字段
const addFieldRow = (row) => {
  fieldEditShow.value = true
  fieldEditForm.value.parentId = row.dataColumnId
  fieldEditForm.value.isArray = false
}

// 批量选择字段
const batchAddFieldRow = (dataColumnId) => {
  fieldColumnId.value = dataColumnId
  selectShow.value = true
  selectModuleList.value = treeList.value.filter(i => i.moduleId !== '-1')
}

// 单个修改字段
const editFieldRow = (row) => {
  fieldEditShow.value = true
  fieldEditForm.value = {
    dataColumnId: row.dataColumnId,
    columnCode: row.columnCode,
    columnName: row.columnName,
    isArray: row.isArray,
    parentId: row.parentId,
    sort: row.sort,
  }
}

// 单个删除字段
const deleteFieldRow = (id) => {
  proxy.$modal.confirm('确定删除该字段？').then(() => {
    deleteDataField(id).then(() => {
      proxy.$modal.msgSuccess('删除成功！')
      getFieldList()
    })
  }).catch(() => {})
}

/** **************************************字段配置新增/修改************************************* */

// 取消新增/修改
const cancelFieldEdit = () => {
  fieldEditShow.value = false
  fieldEditFormRef.value.resetFields()
  fieldEditForm.value = {}
}

// 保存新增/修改
const saveFieldEdit = () => {
  fieldEditFormRef.value.validate(valid => {
    if (valid) {
      fieldEditForm.value.dataId = dataId.value
      saveDataFieldSingle(fieldEditForm.value).then(() => {
        proxy.$modal.msgSuccess('保存成功！')
        cancelFieldEdit()
        getFieldList()
      })
    }
  })
}

// 字段配置模块切换
const handleTabChange = (tab) => {
  const name = tab.props.name
  const obj = fieldList.value.find(i => i.templateDataMdlId === name)
  if (obj) {
    fieldTableList.value = obj?.fieldList || []
  }
  fieldSelectIds.value = []
}

// 字段配置菜单点击
const fieldMenuAction = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    fieldTableList.value.push({
      fieldCode: '',
      fieldName: '',
    })
  } else if (id === 2) { // 删除
    if (fieldSelectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的字段')
      return
    }
    proxy.$modal.confirm('确定删除已选择的字段？').then(() => {
      const item = fieldList.value.find(i => i.templateDataMdlId === activeField.value)
      item.fieldList = item.fieldList?.filter(i => fieldSelectIds.value.indexOf(i) === -1)
      fieldTableList.value = item.fieldList
    }).catch(() => {})
  } else if (id === 3) { // 选择字段
    selectShow.value = true
    fieldShow.value = false
    selectModuleList.value = treeList.value.filter(i => i.moduleId !== '-1')
  }
}

// 字段配置多选
const multiSelectField = (val) => {
  fieldSelectIds.value = val
}

// 取消字段配置
const cancelField = () => {
  fieldShow.value = false
  // fieldList.value = []
}

// 保存字段配置
const saveField = () => {
  const arr = []
  fieldList.value.forEach(item => {
    item.fieldList?.forEach(itm => {
      arr.push({
        ...itm,
        dataMdlId: item.templateDataMdlId,
        dataId: item.dataId,
      })
    })
  })
  const d = {
    dataId: dataId.value,
    list: arr,
  }
  saveOriginDataField(d).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelField()
  })
}

/** **************************************选择字段************************************* */

// 字段选择单据点击
const selectNodeClick = (data, node) => {
  if (node.isLeaf && node.level !== 1) {
    queryFieldConfigList(data.id).then(res => {
      const { data } = res
      selectList.value = data || []
    })
  }
}

// 选择字段cell点击
const handleSelectCellClick = (row, column) => {
  const arr = ['mdlName', 'mdlCode']
  if (arr.indexOf(column.property) !== -1) {
    selectTableRef.value.toggleRowExpansion(row)
  }
}

// 选择字段多选
const selectSelectionChange = (row, val) => {
  selectMap.value[row.id] = val
}

// 取消选择字段
const cancelSelect = () => {
  selectShow.value = false
  selectList.value = []
  selectMap.value = {}
  fieldColumnId.value = ''
}

// 保存选择字段
const saveSelect = () => {
  const values = Object.values(selectMap.value)
  if (values.length === 0) {
    proxy.$modal.msgWarning('请选择字段！')
    return
  }
  const reduceArr = values.reduce((acc, val) => acc.concat(val))
  const array = []
  reduceArr.forEach(item => {
    if (item.id) {
      array.push({
        dataId: dataId.value,
        parentId: fieldColumnId.value ? fieldColumnId.value : 0,
        columnCode: item.fieldCode,
        columnName: item.fieldName,
        isArray: false,
        sort: 1
      })
    }
  })
  saveDataFieldBatch(array).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelSelect()
    getFieldList()
  })
}
</script>
<style lang="scss" scoped>
  .nav-box {
    background-color: #fff;
    .nav-left {
      padding: 12px 0;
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
        padding: 15px 0 0 15px;
        .btn {
          padding: 8px 0;
        }
      }
    }
  }
  .fieldConfig {
    :deep(.el-tabs__header) {
      margin-bottom: 0;
    }
    :deep(.el-tabs__nav-wrap::after) {
      height: 1px;
    }
    :deep(.el-tabs__item) {
      font-weight: 700;
      height: 40px;
      line-height: 40px;
    }
    :deep(.el-tabs__active-bar) {
      height: 3px;
    }
  }
</style>
