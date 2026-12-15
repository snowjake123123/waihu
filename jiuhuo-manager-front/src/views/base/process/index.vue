<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <el-row class="min_height">
      <el-col :span="3" class="left_max_w">
        <div class="more-wrap">
          <span></span>单据
        </div>
        <div class="content">
          <el-scrollbar :height="height - 220">
            <el-tree
              ref="billTreeRef"
              :data="classifyList"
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
            <el-input v-model="queryParams.keyword" placeholder="流程名称" class="input-with-search" style="width:560px" @input="onSearchFilter()">
              <template #append>
                <el-button :icon="Search" class="search-btn" @click="getPageList"></el-button>
              </template>
            </el-input>
          </div>
        </el-row>
        <el-table
          v-loading="tableLoading"
          :data="pageList"
          :height="height - 310"
          @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="38" align="center" />
          <el-table-column type="index" label="行号" width="55">
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <template v-for="(item, index) in getColunmn" :key="'columns' + index">
            <el-table-column
              v-if="item.show"
              :prop="item.prop"
              :label="item.label"
              :align="item.align"
              :show-overflow-tooltip="item.toolTip"
              :fixed="item.fixed">
              <template #default="scope">
                <span v-if="item.isLink" class="C3481E3 pointer" @click="rowDetail(scope.row.id)">{{ scope.row[item.prop] }}</span>
                <!-- <span v-else-if="item.isLinkText" class="C3481E3">{{ scope.row[item.prop] }}</span> -->
                <!-- <LinkJump v-if="item.isLink" permission="workflow:model:details" :text="scope.row[item.prop]" @LinkClick="rowDetail(scope.row.id)" /> -->
                <span v-else-if="item.isLinkText">{{ scope.row[item.prop] }}</span>
                <!-- <template v-else-if="item.status">
                  <el-tag v-if="scope.row[item.prop]" type="success">已部署</el-tag>
                  <el-tag v-else type="danger">未部署</el-tag>
                </template> -->
                <!-- <template v-else-if="item.prop === 'operate'">

                </template> -->
                <span v-else-if="item.prop === 'billOperationScenario'">{{ getProcessOperationLabel(scope.row.billOperationScenario) || '—' }}</span>
                <span v-else-if="item.isText">{{ item.prop }}</span>
                <span v-else>{{ scope.row[item.prop] }}</span>
              </template>
            </el-table-column>
          </template>
          <!-- <el-table-column label="操作" align="center">
            <template #default="scope">
              <el-button :disabled="scope.row.isEnabled" size="small" round type="primary" @click="onDeploy(scope.row)">部署</el-button>
              <el-button :disabled="!scope.row.isEnabled" size="small" round @click="onCancelDeploy(scope.row)">取消部署</el-button>
            </template>
          </el-table-column> -->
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
  </div>
</template>
<script setup name="BaseProcess">
import {
  Search,
} from '@element-plus/icons-vue'
import ActionMenu from '@/components/ActionMenu'
import { onMounted, ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useWindowSize } from '@vueuse/core'
// 流程模型api
import { getPageFlowAPI, deleteFlowAPI, queryBillTreeToFlow } from '@/api/base/process.js'
import cache from '@/plugins/cache'
import { checkPermi } from '@/utils/permission'
import { getProcessOperationLabel } from '@/utils/enum'

const { proxy } = getCurrentInstance()
const router = useRouter()
const route = useRoute()
const { height } = useWindowSize()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['workflow:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['workflow:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['workflow:delete'],
  },
])
const pageList = ref([])
const total = ref(0)
const ids = ref([])
const activeIndex = ref(route.query && route.query.activeIndex || 0)
const colunmnData = ref([])
const classifyList = ref([])// 分类list
const tableLoading = ref(false)
const localName = ref('flowListTable')
const billTreeRef = ref()
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  billId: null,
  keyword: '',
  name: ''
  // startTime: '',
  // endTime: '',
})
// 表格数据
const columns = [
  {
    label: '流程名称',
    prop: 'name',
    show: true,
    fixed: false,
    align: 'left',
    width: 120,
    isLink: true,
    toolTip: true,
    id: 1,
  },
  {
    label: '操作场景',
    prop: 'billOperationScenario',
    show: true,
    fixed: false,
    align: 'left',
    width: 120,
  },
  {
    label: '流程描述',
    prop: 'description',
    show: true,
    fixed: false,
    align: 'left',
    toolTip: true,
    width: 120,
  },
  // {
  //   label: '部署状态',
  //   prop: 'isEnabled',
  //   status: true,
  //   show: true,
  //   fixed: false,
  //   align: 'left',
  //   width: 120,
  // },
  {
    label: '创建人',
    prop: 'createName',
    show: true,
    fixed: false,
    align: 'left',
    width: 120,
  },
  {
    label: '创建时间',
    prop: 'createTime',
    toolTip: true,
    show: true,
    fixed: false,
    align: 'left',
  },
  {
    label: '修改人',
    prop: 'updateName',
    show: true,
    fixed: false,
    align: 'left',
  },
  {
    label: '修改时间',
    prop: 'updateTime',
    toolTip: true,
    show: true,
    fixed: false,
    align: 'left',
  }
]
// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    if (!queryParams.billId) {
      proxy.$modal.msgWarning(`请选择要新增流程的单据！`)
      return
    }
    router.push({ path: '/process/flow/data/0',
      query: {
        billId: queryParams.billId,
        activeIndex: activeIndex.value
      }
    })
  } else if (id === 2) { // 修改
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的流程！`)
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning(`只能选择一个流程！`)
      return
    }
    const id = ids.value[0]
    router.push({ path: '/process/flow/data/' + id, query: {
      billId: queryParams.billId,
      activeIndex: activeIndex.value
    }})
  } else if (id === 3) { // 删除
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要删除的流程！`)
      return
    }
    onDeleteFlow()
  } else if (id === 11) {
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要启用的流程！`)
      return
    }
    onEnableFlow()
  } else if (id === 12) {
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要禁用的流程！`)
      return
    }
    onDisableFlow()
  }
}
// 获取分类单据数据
function getCategoryList() {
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
    classifyList.value = data
  })
}

// 节点单击
const handleNodeClick = (data, node) => {
  if (node.isLeaf && node.level !== 1) {
    queryParams.billId = data.tid
    queryParams.pageNum = 1
    getPageList()
  }
}

// 获取table list
function getPageList() {
  getPageFlowAPI(queryParams).then(res => {
    if (res.code === 200) {
      pageList.value = res.data.records
      total.value = res.data.total
    }
  })
}
// 详情页
function rowDetail(id) {
  if (!checkPermi(['workflow:edit'])) {
    return
  }
  router.push({ path: '/process/flow/data/' + id })
}
//
function onSearchFilter() {
  if (!queryParams.keyword) {
    getPageList()
  }
}
const getColunmn = ref([])
// 初始化table
function initTableData() {
  colunmnData.value = columns
  const localData = cache.local.getJSON(localName.value)
  getColunmn.value = typeof localData === 'undefined' ? colunmnData.value : localData
}

// 多选
function handleSelectionChange(val) {
  ids.value = val.map(item => item.id)
}
// 流程列表禁用  启用
// 删除
function onDeleteFlow() {
  proxy.$modal.confirm('您确定要删除选中的流程吗？', '删除提示').then(() => {
    deleteFlowAPI(ids.value).then(res => {
      if (res.code === 200) {
        proxy.$modal.msgSuccess(
          '删除成功!'
        )
        getPageList()
      }
    }).catch(err => {
      console.log(err)
    })
  }).catch(() => { })
}

// 启用
function onEnableFlow() {
  const params = {
    status: true
  }
  setEnableOrDisableFlow(params)
}
// 禁用
function onDisableFlow() {
  const params = {
    status: false
  }
  setEnableOrDisableFlow(params)
}
// 列表禁用 启用api
function setEnableOrDisableFlow(params) {
  const obj = {
    idList: ids.value
  }
  enableOrDisableFlowAPI({ ...params, ...obj }).then(res => {
    if (res.code === 200) {
      const text = params.status ? '启用' : '禁用'
      proxy.$modal.msgSuccess(
        `${text}成功!`
      )
      getPageList()
    }
  })
}

onMounted(() => {
  initTableData()
  const billId = route.query && route.query.billId
  if (billId) {
    queryParams.billId = billId
    getPageList()
  }
  getCategoryList()
})
const isLoaded = ref(true)
onActivated(() => {
  if (isLoaded.value) {
    isLoaded.value = false
    return
  }
  getPageList()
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
.w300{
  width: 300px;
}
  .more-wrap{
    padding-top: 15px;
    border-bottom: 1px solid #dcdfe6;
    margin-bottom: 10px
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

</style>
