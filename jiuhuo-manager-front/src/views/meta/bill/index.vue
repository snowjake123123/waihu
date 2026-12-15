<template>
  <div>
    <div class="nav-box mt10">
      <div class="nav-left">
        <div class="list-title"><span></span>模块</div>
        <ul class="nav-ul">
          <li
            v-for="item in moduleList"
            :key="item.menuId"
            class="C404041"
            :class="currentItem.menuId == item.menuId ? 'selectedItem' : ''"
            @click="onSelectModule(item)"
          >
            {{ item.menuName }}
          </li>
        </ul>
      </div>
      <div class="nav-right">
        <ActionMenu :data="actionList" @action-click="menuClick" />
        <div class="data-content">
          <div class="search">
            <el-input v-model="billParams.keyword" placeholder="单据名称" input-style="width: 500px">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="handleQuery" />
              </template>
            </el-input>
          </div>
          <el-table
            ref="tableRef"
            v-loading="loading"
            :data="list"
            :height="height - 300"
            row-key="id"
            :tree-props="{ children: 'subList'}"
            @row-click="rowClick"
            @selection-change="handleSelectionChange"
          >
            <el-table-column type="selection" width="55" />
            <el-table-column label="单据名称" prop="billName" />
            <el-table-column label="单据代码" prop="billCode" :min-width="200" show-overflow-toolitp />
            <el-table-column label="菜单名称" prop="menuName" />
            <el-table-column label="配置审批流" prop="isApproveEnable">
              <template #default="scope">
                <span v-if="scope.row.isApproveEnable === null">一</span>
                <span v-else-if="scope.row.isApproveEnable">是</span>
                <span v-else>否</span>
              </template>
            </el-table-column>
            <el-table-column label="配置编码规则" prop="isCodeRuleEnable">
              <template #default="scope">
                <span v-if="scope.row.isCodeRuleEnable === null">一</span>
                <span v-else-if="scope.row.isCodeRuleEnable">是</span>
                <span v-else>否</span>
              </template>
            </el-table-column>
          </el-table>
          <pagination
            v-show="total > 0"
            v-model:page="billParams.pageNum"
            v-model:limit="billParams.pageSize"
            :total="total"
            @pagination="getList" />
        </div>
      </div>
    </div>
    <!-- 新增/修改单据 -->
    <el-dialog v-model="editShow" width="30%" class="jh-dialog" :close-on-click-modal="false" @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ !isAdd ? '修改' : '新增' }}单据</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="100px" label-suffix="：">
        <el-form-item label="模块名称">
          <el-input v-model="editForm.menuName" disabled />
        </el-form-item>
        <el-form-item label="菜单名称" :rules="[{ required: true, trigger: 'change', message: '请选择菜单名称' }]">
          <el-select v-model="editForm.menuId" placeholder="请选择" style="width: 100%;">
            <el-option
              v-for="item in menuList"
              :key="item.menuId"
              :label="item.menuName"
              :value="item.menuId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="单据代码" prop="billCode" :rules="[{ required: true, trigger: 'blur', message: '请输入单据代码' }]">
          <el-input v-model="editForm.billCode" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="单据名称" prop="billName" :rules="[{ required: true, trigger: 'blur', message: '请输入单据名称' }]">
          <el-input v-model="editForm.billName" placeholder="请输入" />
        </el-form-item>
        <el-form-item label="" prop="isApproveEnable">
          <template #label>
            <span class="tooltip">
              审批流&nbsp;
              <el-tooltip content="开启后租户可配置该单据的审批流，关闭则不可配置审批流" placement="top">
                <el-icon><question-filled /></el-icon>
              </el-tooltip>
              ：
            </span>
          </template>
          <template #default>
            <el-switch
              v-model="editForm.isApproveEnable"
              :active-value="true"
              :inactive-value="false"
            />
          </template>
        </el-form-item>
        <el-form-item label="" prop="isCodeRuleEnable">
          <template #label>
            <span class="tooltip">
              编码规则&nbsp;
              <el-tooltip content="开启后租户可配置该单据的编码规则，关闭则不可配置编码规则" placement="top">
                <el-icon><question-filled /></el-icon>
              </el-tooltip>
              ：
            </span>
          </template>
          <template #default>
            <el-switch
              v-model="editForm.isCodeRuleEnable"
              :active-value="true"
              :inactive-value="false"
            />
          </template>
        </el-form-item>
        <el-form-item label="" prop="isPrintEnable">
          <template #label>
            <span class="tooltip">
              打印模板&nbsp;
              <el-tooltip content="开启后租户可配置该单据的打印模板，关闭则不可配置打印模板" placement="top">
                <el-icon><question-filled /></el-icon>
              </el-tooltip>
              ：
            </span>
          </template>
          <template #default>
            <el-switch
              v-model="editForm.isPrintEnable"
              :active-value="true"
              :inactive-value="false"
            />
          </template>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="submitForm">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 模块配置 -->
    <el-dialog v-model="modeShow" width="50%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelMode">
      <template #header>
        <div class="title"><span />模块配置</div>
      </template>
      <ActionMenu :data="modeMenus" :border="false" @action-click="modeMenuClick" />
      <el-table :data="modeList" :max-height="500" @selection-change="multiSelectMode">
        <el-table-column type="selection" width="55" fixed />
        <el-table-column type="index" label="行号" width="60" />
        <el-table-column label="模块名称" prop="mdlName">
          <template #default="scope">
            <el-input v-model="scope.row.mdlName" maxlength="100" />
          </template>
        </el-table-column>
        <el-table-column label="模块代码" prop="mdlCode">
          <template #default="scope">
            <el-input v-model="scope.row.mdlCode" maxlength="100" />
          </template>
        </el-table-column>
        <el-table-column label="数据表" prop="dbTables">
          <template #default="scope">
            <el-input v-model="scope.row.dbTables" placeholder="多个以','分割" maxlength="500" />
          </template>
        </el-table-column>
        <el-table-column label="基本信息" width="80">
          <template #default="scope">
            <el-switch
              v-model="scope.row.isBase"
              :active-value="true"
              :inactive-value="false"
              @change="baseSwitchChange($event, scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="封装对象" width="80">
          <template #default="scope">
            <el-switch
              v-model="scope.row.isPackage"
              :active-value="true"
              :inactive-value="false"
            />
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelMode">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveMode">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 字段配置 -->
    <el-dialog v-model="fieldShow" width="65%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelField">
      <template #header>
        <div class="title"><span />字段配置</div>
      </template>
      <el-table ref="fieldTableRef" :data="fieldList" :max-height="500" :show-header="false" :expand-row-keys="[]" row-key="id" @expand-change="fieldExpandChange" @cell-click="handleCellClick">
        <el-table-column type="expand" width="40">
          <template #default="scope">
            <div style="padding-left: 40px;">
              <el-table :data="scope.row.fieldList || []" :max-height="400" @selection-change="multiSelectField(scope.row, $event)">
                <el-table-column type="selection" width="55" fixed :selectable="(row) => { return !row.stable }" />
                <el-table-column type="index" label="行号" width="60" />
                <el-table-column label="表" prop="stable"></el-table-column>
                <el-table-column label="源字段名称" prop="sfieldName"></el-table-column>
                <el-table-column label="源字段代码" prop="sfieldCode"></el-table-column>
                <el-table-column label="字段名称" prop="fieldName">
                  <template #default="scop">
                    <el-input v-model="scop.row.fieldName" type="textarea" />
                  </template>
                </el-table-column>
                <el-table-column label="字段代码" prop="fieldCode">
                  <template #default="scop">
                    <el-input v-model="scop.row.fieldCode" type="textarea" />
                  </template>
                </el-table-column>
                <el-table-column width="100">
                  <template #default="scop">
                    <el-switch
                      v-model="scop.row.isEnableConfig"
                      :active-value="true"
                      :inactive-value="false"
                    />
                  </template>
                  <template #header>
                    <span style="display: flex; align-items: center;">
                      租户配置
                      <el-tooltip content="勾选后，允许租户在公司全局配置中设置字段 ‘启用禁用’与‘是否必录’；不勾选时，字段作为系统字段，租户无权限配置。例如：系统必录的字段不建议勾选。此功能不影响字段方案。" placement="top">
                        <el-icon><question-filled /></el-icon>
                      </el-tooltip>
                    </span>
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="mdlName" width="120" />
        <el-table-column prop="dbTables"></el-table-column>
        <el-table-column width="200">
          <template #default="scope">
            <span>
              <el-button text class="btn" :icon="DocumentAdd" type="primary" @click="addNewField(scope.row)">新增字段</el-button>
              <el-button text class="btn" :icon="Delete" type="danger" @click="deleteField(scope.row)">删除字段</el-button>
            </span>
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
import { listMenu } from '@/api/meta/menu'
import { useWindowSize } from '@vueuse/core'
import {
  queryBillPage,
  addUpdateBill,
  deleteBill,
  queryModuleConfigList,
  saveModuleConfig,
  queryFieldConfigList,
  saveFieldConfig,
} from '@/api/meta/bill'
import { Search, DocumentAdd, Delete } from '@element-plus/icons-vue'
import { queryMenuListByFirst } from '@/api/meta/menu'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const actionList = [
  {
    id: 1,
    name: '新增',
    permission: ['sys:bill:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:bill:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:bill:delete'],
  },
  {
    id: 4,
    name: '模块配置',
    permission: ['sys:bill:module:config'],
  },
  {
    id: 5,
    name: '字段配置',
    permission: ['sys:bill:field:config'],
  }
]
const editShow = ref(false)
const isAdd = ref(true)
const currentItem = ref(0)
const list = ref([])
const loading = ref(false)
const total = ref(0)
const ids = ref([])
const tableRef = ref()
const billParams = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 20,
  moduleId: ''
})
const editFormDefault = {
  moduleId: '',
  isApproveEnable: false,
  isCodeRuleEnable: false,
  isPrintEnable: false,
}
const editForm = ref({ ...editFormDefault })
const editFormRef = ref()
const moduleList = ref([])
const menuList = ref([]) // 菜单列表
// 模块配置
const modeShow = ref(false)
const modeList = ref([])
const modeMenus = ref([
  {
    name: '新增行',
    id: 1,
    type: 'add',
    children: [],
    icon: 'DocumentAdd'
  },
  {
    name: '删除行',
    id: 2,
    type: 'delect',
    children: [],
    icon: 'Delete'
  }
])
const modeIds = ref([])
const modeDeleteIds = ref([])
// 字段配置
const fieldShow = ref(false)
const fieldList = ref([])
const fieldTableRef = ref()
const fieldDeleteIds = ref([])

onMounted(() => {
  getAllMenu()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}

// 查询数据
const getList = () => {
  loading.value = true
  billParams.moduleId = currentItem.value.menuId
  queryBillPage(billParams).then(res => {
    loading.value = false
    const data = res.data
    list.value = data.list
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 查询全部菜单
const getAllMenu = () => {
  listMenu().then(res => {
    const { data } = res
    if (data && data.length > 0) {
      moduleList.value = data.filter(i => i.parentId === '0')
      if (moduleList.value.length > 0) {
        currentItem.value = moduleList.value[0]
        getList()
      }
    }
  })
}

// 选择模块
const onSelectModule = (item) => {
  currentItem.value = item
  getList()
}

// 操作菜单
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAdd.value = true
    editShow.value = true
    editForm.value.moduleId = currentItem.value.menuId
    editForm.value.menuName = currentItem.value.menuName
    getMenuList()
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的单据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改')
      return
    }
    isAdd.value = false
    editShow.value = true
    const item = ids.value[0]
    editForm.value = { ...item }
    editForm.value.moduleId = currentItem.value.menuId
    editForm.value.menuName = currentItem.value.menuName
    editForm.value.parentId = item.parentId === '0' ? '' : item.parentId
    getMenuList()
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的单据')
      return
    }
    proxy.$modal.confirm('确定删除已选择的单据？').then(() => {
      const idList = ids.value.map(i => i.id)
      deleteBill(idList).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        getList()
      })
    }).catch(() => { })
  } else if (id === 4) { // 模块配置
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择单据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选')
      return
    }
    modeShow.value = true
    const item = ids.value[0]
    getModeList(item.id)
  } else if (id === 5) { // 字段配置
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择单据')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选')
      return
    }
    fieldShow.value = true
    const item = ids.value[0]
    getFieldList(item.id)
  }
}

// 查询
const handleQuery = () => {
  billParams.pageNum = 1
  getList()
}

// 多选
const handleSelectionChange = (val) => {
  ids.value = val
}

/** ****************************************单据新增/修改*************************************** */

// 获取menuList
const getMenuList = () => {
  queryMenuListByFirst(currentItem.value.menuId).then(res => {
    menuList.value = res.data
  })
}

// 新增/修改保存
const submitForm = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      let msg = ''
      if (editForm.value.id) {
        msg = '修改成功！'
      } else {
        msg = '新增成功！'
      }
      addUpdateBill(editForm.value).then(() => {
        proxy.$modal.msgSuccess(msg)
        getList()
        cancelSubmit()
      })
    }
  })
}

// 取消保存
const cancelSubmit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  editForm.value = { ...editFormDefault }
}

/** ****************************************模块配置*************************************** */

// 根据单据id查询模块列表
const getModeList = (billId) => {
  queryModuleConfigList(billId).then(res => {
    modeList.value = res.data || []
  })
}

// 模块配置菜单点击
const modeMenuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    modeList.value.push({
      mdlName: '',
      mdlCode: '',
      dbTables: '',
    })
  } else if (id === 2) { // 删除
    if (modeIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的模块！')
      return
    }
    proxy.$modal.confirm('确定删除已选择的模块？').then(() => {
      const arr = modeIds.value.map(i => i.id)
      modeDeleteIds.value = [...arr]
      modeList.value = modeList.value.filter(i => modeIds.value.indexOf(i) === -1)
    }).catch(() => {})
  }
}

// 模块配置基本信息按钮改变
const baseSwitchChange = (val, row) => {
  if (val) {
    modeList.value.forEach(item => {
      if (item.id !== row.id) {
        item.isBase = false
      }
    })
  }
}

// 模块配置多选
const multiSelectMode = (val) => {
  modeIds.value = val
}

// 取消模块配置
const cancelMode = () => {
  modeShow.value = false
  modeList.value = []
  modeDeleteIds.value = []
}

// 保存模块配置
const saveMode = () => {
  if (modeList.value.length === 0) {
    proxy.$modal.msgWarning('请增加模块配置！')
    return
  }
  const item = ids.value[0]
  const d = {
    billId: item.id,
    list: modeList.value,
    deleteList: modeDeleteIds.value
  }
  saveModuleConfig(d).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelMode()
  })
}

/** ****************************************字段配置*************************************** */

// 根据单据id查询字段配置列表
const getFieldList = (billId) => {
  queryFieldConfigList(billId).then(res => {
    fieldList.value = res.data || []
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

// 字段配置多选
const multiSelectField = (row, val) => {
  row.ids = val
}

// 新增字段
const addNewField = (row) => {
  row.fieldList = row.fieldList || []
  row.fieldList.push({
    id: '',
    mdlId: row.id,
    stable: '',
    sfieldCode: '',
    sfieldName: '',
    fieldCode: '',
    fieldName: '',
    isEnableConfig: false,
    isPrint: 0
  })
}

// 删除字段
const deleteField = (row) => {
  if (!row.ids || row.ids.length === 0) {
    proxy.$modal.msgWarning('请选择要删除的字段')
    return
  }
  proxy.$modal.confirm('确定删除已选择的字段？').then(() => {
    const arr = row.ids?.map(i => i.id).filter(i => i !== '')
    fieldDeleteIds.value = [...arr]
    row.fieldList = row.fieldList.filter(i => row.ids?.indexOf(i) === -1)
  }).catch(() => {})
}

// 取消字段配置
const cancelField = () => {
  fieldShow.value = false
  fieldList.value = []
  fieldDeleteIds.value = []
}

// 保存字段配置
const saveField = () => {
  const arr = []
  fieldList.value.forEach(item => {
    item.fieldList?.forEach(itm => {
      arr.push(itm)
    })
  })
  if (arr.length === 0) {
    proxy.$modal.msgWarning('请增加字段配置！')
    return
  }
  const item = ids.value[0]
  const d = {
    billId: item.id,
    list: arr,
    deleteList: fieldDeleteIds.value
  }
  saveFieldConfig(d).then(() => {
    proxy.$modal.msgSuccess('保存成功！')
    cancelField()
  })
}

</script>
<style lang="scss" scoped>
  .nav-box {
    display: flex;
    background-color: #fff;
    .nav-left {
      padding: 15px 0;
      width: 170px;
      border-right: 1px solid rgb(235, 238, 241);
      .list-title {
        display: flex;
        font-weight: 600;
        font-size: 14px;
        align-items: center;
        margin: 0 0;
        padding: 0 0 10px 15px;

        span {
          width: 3px;
          height: 16px;
          margin-right: 10px;
          background: #3481E3;
        }
      }

      .nav-ul {
        padding: 5px 0 0;
        margin: 0 0;
        overflow: hidden;

        li {
          height: 36px;
          line-height: 36px;
          margin-bottom: 0;
          padding-left: 35px;
          font-size: 14px;

          &:hover {
            color: #008FF4;
            cursor: pointer;
          }
        }

        .selectedItem {
          color: #fff;
          background-color: var(--el-color-primary);

          &:hover {
            color: #fff;
          }
        }
      }
    }

    .nav-right {
      flex: 1;

      .data-content {
        padding: 15px 0 0 20px;
        .search {
          padding-bottom: 15px;
        }
      }
    }
  }
  .btn {
    padding: 0;
  }
  .tooltip {
    display: flex;
    align-items: center;
  }
</style>
