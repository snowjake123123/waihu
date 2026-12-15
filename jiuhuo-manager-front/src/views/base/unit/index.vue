<template>
  <div class="mt10">
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <div class="query">
        <el-row>
          <el-col :span="8">
            <el-input v-model="queryParams.keyword" placeholder="中文名称、英文名称" class="input-with-search">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="handleQuery" />
              </template>
            </el-input>
          </el-col>
        </el-row>
      </div>
      <el-table ref="tableRef" v-loading="loading" class="gw-table" :data="list" :height="height - 330" row-key="id" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="50" />
        <el-table-column label="中文名称" prop="unitNameCn" />
        <el-table-column label="英文名称" prop="unitNameEn" />
        <el-table-column label="单位类别" prop="unitTypeName" show-overflow-tooltip />
        <el-table-column label="字段属性" prop="isBuildIn">
          <template #default="scope">
            <span v-if="scope.row.isBuildIn">系统内置</span>
            <span v-else>用户自定义</span>
          </template>
        </el-table-column>
        <el-table-column label="单位符号" prop="unitSymbol" />
        <el-table-column label="最小比值" prop="minRatio" />
        <el-table-column>
          <template #header>
            启用状态
            <ColumnFilter
              v-model:selectValue="queryParams.status"
              :select-list="[
                {name:'启用', value: 0},
                {name:'禁用', value: 1}
              ]"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <span>
              <common-tag
                :data="[
                  { name: '启用', value: 0, type: 'success' },
                  { name: '禁用', value: 1, type: 'danger' }
                ]"
                :value="scope.row.unitStatus"
              />
            </span>
          </template>
        </el-table-column>
        <el-table-column label="创建人" prop="createName" />
        <el-table-column label="创建时间" prop="createTime" />
        <el-table-column label="备注" prop="remarks" show-overflow-tooltip />
        <el-table-column width="85">
          <template #default>
            <el-icon class="icon C404041 pointer">
              <Sort />
            </el-icon>
          </template>
          <template #header>
            <span style="display: flex; align-items: center;">
              排序&nbsp;
              <el-tooltip content="拖动图标可进行上下排序" placement="top">
                <el-icon color="#3481e3"><QuestionFilled /></el-icon>
              </el-tooltip>
            </span>
          </template>
        </el-table-column>
      </el-table>
      <pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :page-sizes="[10, 20, 30, 50, 100]"
        :total="total"
        @pagination="getList" />
    </div>
    <!-- 新增/修改计量单位 -->
    <el-dialog v-model="editShow" width="40%" class="jh-dialog" :close-on-click-modal="false" append-to-body @close="cancelSubmit">
      <template #header>
        <div class="title"><span />{{ editTitle }}</div>
      </template>
      <el-form ref="infoFormRef" :model="infoForm" label-width="100px" label-suffix="：">
        <el-row>
          <el-col :span="12">
            <el-form-item label="中文名称" prop="unitNameCn" :rules="[{ required: true, trigger: 'blur', message: '请输入中文名称' }]">
              <el-input v-model="infoForm.unitNameCn" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="英文名称" prop="unitNameEn" :rules="[{ required: true, trigger: 'blur', message: '请输入英文名称' }]">
              <el-input v-model="infoForm.unitNameEn" maxlength="20" oninput="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单位类别" prop="unitTypeNameList">
              <el-select v-model="infoForm.unitTypeNameList" multiple placeholder="请选择">
                <el-option
                  v-for="item in metering_unit_type"
                  :key="item.label"
                  :label="item.label"
                  :value="item.label">
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字段属性" prop="isBuildIn">
              <el-input v-model="infoForm.isBuildInText" disabled />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单位符号" prop="unitSymbol" :rules="[{ required: true, trigger: 'blur', message: '请输入单位符号' }]">
              <el-input v-model="infoForm.unitSymbol" maxlength="20" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最小比值" prop="minRatio">
              <el-input v-model="infoForm.minRatio" maxlength="10" oninput="value=value.replace(/[^\d.]/g,'')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人" prop="createName">
              <el-input v-model.trim="infoForm.createName" disabled placeholder="请输入创建人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建日期" prop="createTime">
              <el-input v-model.trim="infoForm.createTime" disabled placeholder="请输入创建时间" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remarks">
          <el-input v-model.trim="infoForm.remarks" type="textarea" placeholder="" maxlength="100" resize="none" :autosize="{ minRows: 2 }" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="submitForm">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search, Sort } from '@element-plus/icons-vue'
import Sortable from 'sortablejs'
import ColumnFilter from '@/components/ColumnFilter'
import { setSortApi } from '@/api/base/basic'
import { listUnit, addUnit, updateUnit, delUnit, enableOrDisableUnit, getUnitDetail } from '@/api/base/unit'
import { getCreateUserAndTime } from '@/utils/util'
import { useWindowSize } from '@vueuse/core'
import CommonTag from '@/components/CommonTag'

const { proxy } = getCurrentInstance()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:metering:unit:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:metering:unit:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:metering:unit:delete'],
  },
  {
    id: 4,
    name: '操作',
    permission: ['sys:metering:unit:buttons'],
    children: [
      {
        id: 5,
        name: '启用',
        permission: ['sys:metering:unit:enable'],
      },
      {
        id: 6,
        name: '禁用',
        permission: ['sys:metering:unit:disabled'],
      }
    ]
  },
])
const { height } = useWindowSize()
const editShow = ref(false)
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  status: null
})
const ids = ref([])
const list = ref([])
const tableRef = ref([])
const loading = ref(false)
const total = ref(0)
const editTitle = ref('')
const infoForm = ref({})
const infoFormRef = ref()
const { metering_unit_type } = proxy.useDict('metering_unit_type')

onMounted(() => {
  getList()
  nextTick(() => {
    initDropTable()
  })
})
function initDropTable() {
  // 获取到element-ui封装的表格标签
  const tbody = document.querySelector('.gw-table tbody')
  Sortable.create(tbody, {
    animation: 180,
    delay: 0,
    ghostClass: '',
    handle: '.icon',
    onEnd({ newIndex, oldIndex }) {
      const newArray = list.value
      const currRow = newArray.splice(oldIndex, 1)[0]
      newArray.splice(newIndex, 0, currRow)
      console.log(newArray, 147888)
      // tableData.value = []
      const sortVos = []
      newArray.forEach((item) => {
        sortVos.push({
          id: item.unitId,
          sort: item.sort
        })
      })
      nextTick(() => {
        setDataSort({ dataType: 2, sortVos })
      })
    }
  })
}

// 接口排序
function setDataSort(params) {
  setSortApi(params).then(res => {
    if (res.code === 200) {
      proxy.$modal.msgSuccess(`操作成功!`)
      getList()
    }
  }).catch(() => {})
}
// 查询数据
const getList = () => {
  loading.value = true
  list.value = []
  listUnit(queryParams).then(res => {
    loading.value = false
    const data = res.data
    list.value = data.list
    total.value = data.total
  })
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    editTitle.value = '新增计量单位'
    editShow.value = true
    infoForm.value.createTime = getCreateUserAndTime().createTime
    infoForm.value.createName = getCreateUserAndTime().createName
    infoForm.value.isBuildInText = '用户自定义'
    infoForm.value.isBuildIn = false
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要修改的计量单位')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('不支持多选修改')
      return
    }
    editUnit(ids.value[0])
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的计量单位')
      return
    }
    proxy.$modal.confirm('确定删除计量单位？').then(() => {
      delUnit(ids.value).then(() => {
        proxy.$modal.msgSuccess('删除成功')
        queryParams.pageNum = 1
        getList()
      })
    }).catch(() => { })
  } else if (id === 5) { // 启用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要启用的计量单位')
      return
    }
    enableOrDisable(0)
  } else if (id === 6) { // 禁用
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择要禁用的计量单位')
      return
    }
    enableOrDisable(1)
  }
}

const enableOrDisable = (status) => {
  const d = {
    idList: ids.value,
    status
  }
  enableOrDisableUnit(d).then(() => {
    const text = status === 0 ? '启用' : '禁用'
    proxy.$modal.msgSuccess(`${text}成功!`)
    getList()
  })
}

// 确认状态筛选
const filterChange = () => {
  queryParams.pageNum = 1
  getList()
}

/** 选择条数  */
const handleSelectionChange = (selection) => {
  ids.value = selection.map(item => item.unitId)
}

// 编辑计量单位
const editUnit = (unitId) => {
  getUnitDetail(unitId).then(res => {
    const data = res.data || {}
    editShow.value = true
    editTitle.value = '修改计量单位'
    nextTick(() => {
      infoForm.value = data
      if (data.unitTypeName) {
        infoForm.value.unitTypeNameList = data.unitTypeName.split(',')
      }
      if (data.isBuildIn) {
        infoForm.value.isBuildInText = '系统预制'
      } else {
        infoForm.value.isBuildInText = '用户自定义'
      }
    })
  })
}

// 搜索
const handleQuery = () => {
  queryParams.pageNum = 1
  getList()
}

/** 新增/修改保存 */
const submitForm = () => {
  infoFormRef.value.validate(valid => {
    if (valid) {
      if (!infoForm.value.unitId) {
        addUnit(infoForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          editShow.value = false
          queryParams.pageNum = 1
          getList()
          cancelSubmit()
        })
      } else {
        updateUnit(infoForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          editShow.value = false
          queryParams.pageNum = 1
          getList()
          cancelSubmit()
        })
      }
    }
  })
}

/** 取消保存 */
const cancelSubmit = () => {
  editShow.value = false
  infoFormRef.value.resetFields()
  infoForm.value.unitId = ''
}

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
</script>
<style lang="scss" scoped>
  .table {
    padding: 20px 0 20px 20px;
    background-color: #fff;
    .query {
      padding: 0 20px 20px 0;
      :deep(.el-input__inner) {
        line-height: 28px;
        height: 28px;
      }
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
  }
</style>
