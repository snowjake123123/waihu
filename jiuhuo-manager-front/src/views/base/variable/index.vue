<!-- eslint-disable vue/v-on-event-hyphenation -->
<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @actionClick="menuClick" />
    <el-row class="min_height">
      <el-col :span="3" class="left_max_w">
        <div class="more-wrap">
          <span></span>单据
        </div>
        <div class="content">
          <el-scrollbar :height="height - 220">
            <el-tree
              ref="templateRef"
              :data="billList"
              :props="{ label: 'tname', children: 'billList' }"
              node-key="tid"
              :expand-on-click-node="true"
              default-expand-all
              highlight-current
              @node-click="handleNodeClick">
              <template #default="{ node, data }">
                <span class="custom-tree-node" :class="{ active: data.tid === queryParams.billId }">
                  <span :class="node.level === 1 ? 'tree-label' : ''" :style="node.level === 1 ? 'font-weight: 600;' : ''">{{ node.label }}</span>
                </span>
              </template>
            </el-tree>
          </el-scrollbar>
        </div>
      </el-col>
      <el-col :span="21" class="right right_max_w">
        <el-row class="search">
          <div>
            <el-input v-model.trim="queryParams.keyword" placeholder="变量名称" class="input-with-search" style="width:560px" @input="onSearchFilter()">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="getPageList"></el-button>
              </template>
            </el-input>
          </div>
        </el-row>
        <el-table
          ref="tableRef"
          v-loading="isLoading"
          :data="pageList"
          style="width: 100%"
          :height="height - 320"
          @row-click="rowClick"
          @selection-change="onSelectionEventChange">
          <el-table-column type="selection" width="38" />
          <el-table-column prop="name" label="变量名称"></el-table-column>
          <el-table-column prop="fcolumn" label="字段名称"></el-table-column>
          <el-table-column prop="description" label="变量描述"></el-table-column>
        </el-table>
        <pagination
          v-show="total > 0"
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="total"
          @pagination="getPageList"
        />
      </el-col>
    </el-row>

    <!-- 设置变量 -->
    <el-dialog
      v-model="isSetShow"
      width="760px"
      class="gw-dialog"
      append-to-body
      :close-on-click-modal="false"
      :close-on-press-escape="false"
      @close="onCloseSet"
    >
      <template #header>
        <div class="title"><span></span>{{ isAddVal ? '设置' : '修改' }}变量</div>
      </template>
      <el-form ref="valFormRef" :model="valForm" :rules="valFormRules" label-width="90px" label-suffix="：">
        <el-row :gutter="10">
          <el-col :span="12">
            <el-form-item label="变量名" prop="name">
              <el-input v-model.trim="valForm.name" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="字段名" prop="fcolumn">
              <el-input v-model.trim="valForm.fcolumn" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="变量描述" prop="description">
          <el-input v-model.trim="valForm.description" maxlength="50"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="onCloseSet">取消</el-button>
          <el-button type="primary" :loading="isSubmit" @click="onSubmitSetData">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import {
  Search,
} from '@element-plus/icons-vue'
import ActionMenu from '@/components/ActionMenu'
import { onMounted, ref, reactive } from 'vue'
import { useWindowSize } from '@vueuse/core'
// 分类变量api
import { addValAPI, updateValAPI, deleteValAPI, detailValAPI, getValListAPI, queryBillTreeToFlow } from '@/api/base/process.js'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const total = ref(0)
const isLoading = ref(false)
const isSetShow = ref(false)
const isSubmit = ref(false)
const isAddVal = ref(true)
const tableRef = ref()
const pageList = ref([])
const billList = ref([])// 单据list
const billId = ref('') // 单据id
const ids = ref([])//
const activeIndex = ref(0)
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
})
const valForm = reactive({
  'billId': '',
  'billName': '',
  'categoryId': '',
  'description': '',
  'fcolumn': '',
  'name': ''
})
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['workflow:variable:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['workflow:variable:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['workflow:variable:delete'],
  },
])
const valFormRules = {
  fcolumn: [{ required: true, trigger: 'blur', message: '请输入' }],
  name: [{ required: true, trigger: 'blur', message: '请输入' }],
}
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    isAddVal.value = true
    isSetShow.value = true
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的变量！`)
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning(`只能选择一个变量！`)
      return
    }
    isAddVal.value = false
    isSetShow.value = true
    getDetail()
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的变量！`)
      return
    }
    proxy.$modal.confirm('您确定要删除选中的变量吗？', '删除提示').then(() => {
      deleteValAPI(ids.value).then(res => {
        if (res.code === 200) {
          proxy.$modal.msgSuccess(
            '删除成功！'
          )
          getPageList()
        }
      }).catch(() => {

      })
    }).catch(() => { })
  }
}
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 获取单据list
function getBillList() {
  // getAllBillList().then(res => {
  //   if (res.code === 200) {
  //     billList.value = res.data
  //     if (billList.value && billList.value.length > 0) {
  //       billId.value = billList.value[0].id
  //       getPageList()
  //     }
  //   }
  // })
  queryBillTreeToFlow().then(res => {
    const data = res.data || []
    data.forEach(item => {
      item.tid = item.moduleId
      item.tname = item.moduleName
      item?.billList.forEach(itm => {
        itm.tid = itm.id
        itm.tname = itm.billName
      })
    })
    billList.value = data
  })
}
// 获取变量list
function getPageList() {
  getValListAPI(billId.value, queryParams).then(res => {
    if (res.code === 200) {
      pageList.value = res.data.records
      total.value = res.data.total
    }
  })
}
// 获取详情
function getDetail() {
  detailValAPI(ids.value[0]).then(res => {
    if (res.code === 200) {
      valForm.billId = res.data.billId
      valForm.billName = res.data.billName
      valForm.description = res.data.description
      valForm.categoryId = res.data.categoryId
      valForm.name = res.data.name
      valForm.fcolumn = res.data.fcolumn
    }
  })
}

// 节点单击
const handleNodeClick = (data, node) => {
  if (node.isLeaf && node.level !== 1) {
    billId.value = data.tid
    queryParams.pageNum = 1
    getPageList()
  }
}

// 多选
function onSelectionEventChange(val) {
  ids.value = val.map(item => item.id)
}
// 提交数据
function onSubmitSetData() {
  proxy.$refs['valFormRef'].validate((valid, err) => {
    if (valid) {
      const params = {
        'billId': billId.value,
        'billName': billList.value[activeIndex.value].billName,
        'categoryId': '',
        'description': valForm.description,
        'fcolumn': valForm.fcolumn,
        'name': valForm.name
      }
      if (isAddVal.value) {
        if (isSubmit.value) return
        isSubmit.value = true
        addValAPI(params).then(res => {
          isSubmit.value = false
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '添加成功!'
            )
            onCloseSet()
            getPageList()
          }
        }).catch(() => {
          isSubmit.value = false
        })
      } else {
        params.id = ids.value[0]
        if (isSubmit.value) return
        isSubmit.value = true
        updateValAPI(params).then(res => {
          isSubmit.value = false
          if (res.code === 200) {
            proxy.$modal.msgSuccess(
              '修改成功!'
            )
            onCloseSet()
            getPageList()
          }
        }).catch(() => {
          isSubmit.value = false
        })
      }
    } else {
      console.log('err!', err)
    }
  })
}
// 关闭变量popup
function onCloseSet() {
  isAddVal.value = true
  isSetShow.value = false
  valForm.billId = ''
  valForm.billName = ''
  valForm.categoryId = ''
  valForm.description = ''
  valForm.fcolumn = ''
  valForm.name = ''
  proxy.resetForm('valFormRef')
}
onMounted(() => {
  getBillList()
})

</script>
<style lang="scss" scoped>
	@import '@/assets/styles/dept.scss';
	.right {
		padding-left: 20px;
		border-left: 1px solid #dcdfe6;
		background-color: #fff;
	}
	.search {
		padding: 15px 0 20px 0;
	}
	.name {
    margin-top: 20px;
    font-size: 14px;
    font-weight: 700;
    margin-bottom: 12px;
  }
	:deep(.el-alert) {
    color: rgb(159, 159, 160);
    font-size: 12px;
    padding-left: 0;
    padding-right: 0;
    background-color: #fff;
    i {
      color: var(--el-color-warning);
    }
  }
  :deep(.el-upload) {
    width: 100%;
  }
  :deep(.el-upload-dragger) {
    width: 100%;
  }
  .el-col-3{
    background: #fff;
  }
  .more-wrap{
  display: flex;
  font-weight: 600;
  font-size: 14px;
  align-items: center;
  margin: 0 0;
  padding: 0 0 10px 15px;
  position: relative;
  span{
    width: 3px;
    height: 16px;
    margin-right: 10px;
    background: #3481E3;
  }
  .el-icon{
    transform: rotate(90deg);
    cursor: pointer;
    position: absolute;
    right: 10px;
  }
  .el-dropdown{
    cursor: pointer;
    position: absolute;
    right: 10px;
  }
}
.more-wrap{
    padding-top: 15px;
    border-bottom: 1px solid #dcdfe6;
    margin-bottom: 10px
  }
  .bill_item{
    height: 40px;
    line-height: 40px;
    padding-left: 10px;
    font-size: 14px;
    cursor: pointer;
  }
  .B3481E3{
    color: #fff;
  }

  .content {
    .custom-tree-node {
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .active {
      color: var(--el-color-primary);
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

</style>
