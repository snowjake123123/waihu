<!-- eslint-disable vue/v-on-event-hyphenation -->
<template>
  <div>
    <!-- 分类table -->
    <el-dialog v-model="tableShow" width="760px" class="jh-dialog" append-to-body :before-close="clonseTable">
      <template #header>
        <div class="title"><span></span>分类设置</div>
      </template>
      <ActionMenu class="menu" :data="actionMenu" @action-click="menuClick" />
      <el-table
        ref="tableRef"
        v-loading="tableLoading"
        :data="tableList"
        :height="440"
        @row-click="rowClick"
        @selection-change="onSelectionChange">
        <el-table-column type="selection" width="45" />
        <el-table-column type="index" width="55" label="行号" fixed>
          <template #default="scope">
            <span>{{
              (tableParams.pageNum - 1) * tableParams.pageSize +
                scope.$index +
                1
            }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="categoryName" label="分类名称" :min-width="120" show-overflow-tooltip></el-table-column>
        <el-table-column prop="aliasName" label="分类别名" :min-width="120" show-overflow-tooltip></el-table-column>
        <el-table-column prop="createName" label="创建人"></el-table-column>
        <el-table-column prop="createTime" label="创建时间"></el-table-column>
      </el-table>
      <pagination
        v-show="tableTotal > 0"
        v-model:page="tableParams.pageNum"
        v-model:limit="tableParams.pageSize"
        :total="tableTotal"
        @pagination="getPageList"
      />
    </el-dialog>
    <!-- 新增/修改分类 -->
    <el-dialog v-model="updateShow" :close-on-click-modal="false" width="500px" class="jh-dialog" append-to-body :before-close="updateClassifyCancel">
      <template #header>
        <div class="title"><span></span>{{ isAdd ? '新增' : '修改' }}分类</div>
      </template>
      <el-form ref="updateFormRef" :model="updateForm" label-width="110px" label-suffix="：">
        <el-form-item label="分类名称" prop="categoryName" :rules="[{required: true, trigger: 'blur', message: '请输入分类名称'}]">
          <el-input v-model.trim="updateForm.categoryName" type="text" placeholder="请输入" maxlength="20" />
        </el-form-item>
        <el-form-item label="分类别名" prop="aliasName">
          <el-input v-model.trim="updateForm.aliasName" type="english-name" placeholder="请输入" maxlength="50" />
        </el-form-item>
        <el-form-item label="创建人" prop="createName">
          <el-input v-model.trim="updateForm.createName" disabled placeholder="请输入" />
        </el-form-item>
        <el-form-item label="创建人" prop="createTime">
          <el-input v-model.trim="updateForm.createTime" disabled placeholder="请输入" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="updateClassifyCancel">取消</el-button>
          <el-button type="primary" :loading="updateLoading" @click="updateClassifyOk">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { getCreateUserAndTime } from '@/utils/util'
import {
  getClassifyPageApi,
  addClassifyApi,
  updateClassifyApi,
  getClassifyDetailApi,
  delClassifyApi,
} from '@/api/website/content'

const emits = defineEmits(['getClassify'])
const { proxy } = getCurrentInstance()
const tableLoading = ref(false)
const tableList = ref([])
const tableParams = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 20
})
const tableTotal = ref(0)
const tableIds = ref([])
const tableShow = ref(false)
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
  },
  {
    id: 2,
    name: '修改',
  },
  {
    id: 3,
    name: '删除',
  }
])
const updateShow = ref(false)
const updateForm = reactive({
  categoryId: null,
  aliasName: '',
  categoryName: '',
  createName: getCreateUserAndTime().createName,
  createTime: getCreateUserAndTime().createTime,
})
const updateLoading = ref(false)
const updateFormRef = ref()
const isAdd = ref(false)

onMounted(() => {
  // getTreeList()
  // getPageList()
})

const open = () => {
  tableShow.value = true
  getPageList()
}
// 关闭table
function clonseTable() {
  tableShow.value = false
  emits('getClassify',)
}
// 查询table数据
const getPageList = () => {
  tableLoading.value = true
  getClassifyPageApi(tableParams).then((res) => {
    tableLoading.value = false
    tableList.value = res.data.records
    tableTotal.value = res.data.total
  }).catch(() => { tableLoading.value = false })
}

// 行单击事件
const tableRef = ref()
const rowClick = (row) => {
  tableRef.value.toggleRowSelection(row)
}
// 多选
const onSelectionChange = (val) => {
  tableIds.value = val
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAdd.value = true
    updateShow.value = true
  } else if (id === 2) { // 修改
    if (tableIds.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的分类！`)
      return
    }
    if (tableIds.value.length !== 1) {
      proxy.$modal.msgWarning(`只能选择一个分类！`)
      return
    }
    isAdd.value = false
    updateShow.value = true
    getDetail(tableIds.value[0].categoryId)
  } else if (id === 3) { // 删除
    if (tableIds.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的分类！`)
      return
    }
    const ids = tableIds.value.map(i => i.categoryId)
    proxy.$modal.confirm('确定删除已选择的分类？').then(() => {
      deleteCategoyByIds(ids)
    }).catch(() => {})
  }
}
// 获取详情
const getDetail = (id) => {
  getClassifyDetailApi(id).then(res => {
    if (res.code === 200) {
      updateForm.categoryId = res.data.categoryId
      updateForm.aliasName = res.data.aliasName
      updateForm.categoryName = res.data.categoryName
      updateForm.createName = res.data.createName
      updateForm.createTime = res.data.createTime
    }
  }).catch(() => {})
}
// 删除文档分类
const deleteCategoyByIds = (ids) => {
  delClassifyApi(ids).then((res) => {
    if (res.code === 200) {
      proxy.$modal.msgSuccess('删除成功！')
      getPageList()
    }
  }).catch(() => {})
}

// // 上级分类新增修改选择树点击
// const handleCateNodeClick = (node) => {
//   updateForm.parentId = node.categoryId
// }
function updateValue(val) {
  updateForm.parentId = val
}
// 新增/修改分类取消
const updateClassifyCancel = () => {
  updateShow.value = false
  updateFormRef.value.resetFields()
}

// 新增/修改分类确定
const updateClassifyOk = () => {
  updateFormRef.value.validate((valid) => {
    if (valid) {
      if (updateLoading.value) return
      updateLoading.value = true
      if (isAdd.value) {
        addClassifyApi(updateForm).then(() => {
          proxy.$modal.msgSuccess('新增成功！')
          updateLoading.value = false
          updateClassifyCancel()
          getPageList()
        }).catch(() => {
          updateLoading.value = false
        })
      } else {
        // 修改子类产品
        updateClassifyApi(updateForm).then(() => {
          proxy.$modal.msgSuccess('修改成功！')
          updateLoading.value = false
          updateClassifyCancel()
          getPageList()
        }).catch(() => {
          updateLoading.value = false
        })
      }
    }
  })
}
// 递归处理数据
function recursion(data) {
  data = data.map(i => ({
    id: i.categoryId,
    childList: i.children ? recursion(i.children) : []
  }))
  return data
}

defineExpose({ open })
</script>
<style lang="scss" scoped>
.flex {
  display: flex;
  align-items: center;
}
.classify {
  background-color: #fff;
  width: 170px;
  .image {
    height: 16px;
    width: auto;
  }
  .text {
    font-size: 12px;
    font-weight: 650;
    margin-left: 7px;
  }
  .top {
    padding: 15px 10px 15px 10px;
    border-bottom: 1px solid #dcdfe6;

    .divide {
      width: 3px;
      height: 16px;
    }
  }
  .content {
    padding: 10px 10px 20px 10px;
    .item {
      padding: 10px 0;
    }
    .tree {
      padding-left: 10px;
      // 每行样式
      :deep(.el-tree-node__content) {
        height: 36px;
        font-size: 12px;
      }
      :deep(.el-tree-node__content:hover) {
        color: var(--el-color-primary);
      }
    }
  }
  .bottom {
    height: 45px;
    line-height: 45px;
    padding-left: 10px;
    .divide {
      width: 3px;
      height: 16px;
    }
  }
  .dialog-tree-content {
    padding: 10px 10px 20px 10px;
    height: 54vh;
  }
}
.right {
  padding: 20px 0 0 20px;
  border-left: 1px solid #dcdfe6;
  background-color: #fff;
}
.menu{
  border-bottom: none;
}
</style>
