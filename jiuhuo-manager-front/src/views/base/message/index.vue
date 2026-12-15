<!-- (new Error()).stack.split('\n')[2].trim().split(' ')[1]真好用啊。反查哪个函数调用的当前函数 -->
<template>
  <div class="app-container">
    <div class="container">
      <div class="basic-head">
        <el-tabs v-model="activeName">
          <el-tab-pane label="业务消息模板" :name="3"></el-tab-pane>
          <el-tab-pane label="任务消息模板" :name="2"></el-tab-pane>
          <el-tab-pane label="预警消息模板" :name="4"></el-tab-pane>
          <el-tab-pane label="系统通知模板" :name="1"></el-tab-pane>
        </el-tabs>
      </div>
      <div class="divider"></div>
      <ActionMenu :data="actionData" class="action" @action-click="menuClick" />
      <div class="search">
        <el-input v-model.trim="queryParams.keyword" placeholder="消息模板标题" style="width: 600px;">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="onSearchList"></el-button>
          </template>
        </el-input>
        <el-button class="reset-search-btn" @click="isReset()">重置</el-button>
      </div>
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="pageList"
        :height="height - 345"
        class="gw-table-sort"
        @row-click="rowClick"
        @row-dblclick="rowDblclick"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="50" align="left" fixed />
        <el-table-column type="index" label="行号" width="80" fixed>
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="消息模板标题" show-overflow-tooltip width="220">
          <template #default="scope">
            <span
              class="C3481E3 pointer"
              @click="columnDetail(scope.row)"
            >{{ scope.row.messageTitle }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="120" />
        <el-table-column prop="createName" label="创建人" width="120" />
        <el-table-column label="消息模板类型" width="120">
          <template #default="scope">
            <el-tag v-if="scope.row.messageType === 3" round>业务消息</el-tag>
            <el-tag v-else-if="scope.row.messageType === 1" type="success" round>系统通知</el-tag>
            <el-tag v-else-if="scope.row.messageType === 2" type="warning" round>任务消息</el-tag>
            <el-tag v-else-if="scope.row.messageType === 4" type="danger" round>预警消息</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="模板消息key" show-overflow-tooltip min-width="150">
          <template #default="scope">
            <span>{{ keyArr?.find(i => i.msgKey == scope.row.messageKey)?.msgTitle }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="messageContent" label="消息模板内容" show-overflow-tooltip min-width="200">
        </el-table-column>
      </el-table>
      <pagination
        v-show="total > 0"
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getPageList"
      />
    </div>
  </div>
</template>
<script setup>
import ActionMenu from '@/components/ActionMenu' // 按钮组
import { Search } from '@element-plus/icons-vue'
import { onMounted, reactive, ref, toRefs, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useWindowSize } from '@vueuse/core'
import { tempList, tempDel, keyList } from '@/api/base/message'
import { checkPermi } from '@/utils/permission'

const router = useRouter() // 路由
const { height } = useWindowSize()
const activeName = ref(3) // 消息类型
const { proxy } = getCurrentInstance() // 全局调用
const loading = ref(false) // 加载中显示
const pageList = ref([]) // 列表数据
const keyArr = ref([]) // 消息key数据
const selectVals = ref([]) // 选中IDs
const total = ref(1) // 列表总数
const tableRef = ref()
const actionData = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:msg:template:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:msg:template:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:msg:template:delete'],
  },
]) // 工具栏操作
const data = reactive({
  queryParams: {
    keyword: '', // 关键字
    messageType: 3,
    pageNum: 1,
    pageSize: 20
  }
})
const { queryParams } = toRefs(data) // 初始查询数据
watch(() => activeName.value, (newVal) => {
  queryParams.value.pageNum = 1
  getPageList()
}, { deep: true })
onMounted(() => {
  getKeyList()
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
// 获取key
function getKeyList() {
  keyList().then(res => {
    keyArr.value = res.data
  }).catch(() => {})
}
async function delButton() {
  if (selectVals.value.length === 0) {
    proxy.$modal.msgWarning(`请选择要删除的消息模板！`)
    return
  }
  try { await proxy.$modal.confirm(`确认删除已选择的消息模板？`) } catch (e) { return false }
  await tempDel(selectVals.value.map(i => i.templateId))
  proxy.$modal.msgSuccess(`删除成功！`)
  await getPageList()
}

// 高级搜索------------------------------------------------------------------
// 高级搜索点击搜索
const onSearchList = () => {
  queryParams.value.pageNum = 1
  getPageList()
}
// 切换tab
function isReset() {
  queryParams.value.keyword = ''
  queryParams.value.pageNum = 1
  getPageList()
}
// 切换tab
function handleTabChange(val) {
  console.log(val)
  getPageList()
}
// 获取列表
async function getPageList() {
  loading.value = true
  queryParams.value.messageType = activeName.value
  const res = await tempList(queryParams.value)
  pageList.value = res.data.records
  total.value = res.data.total
  loading.value = false
}
// 点击操作栏
function menuClick(item) {
  const { id } = item
  if (id === 1) {
    router.push({ path: `/base/message/data/0`, query: { type: activeName.value }})
  } else if (id === 2) {
    if (selectVals.value.length === 0) {
      proxy.$modal.msgWarning(`请选择要修改的消息模板！`)
      return
    }
    if (selectVals.value.length > 1) {
      proxy.$modal.msgWarning(`只能选择一个消息模板！`)
      return
    }
    router.push({ path: `/base/message/data/${selectVals.value[0].templateId}` })
  } else if (id === 3) {
    delButton()
  }
}
// 列表--------------------------------------------------------------------------
// 多选
function handleSelectionChange(val) {
  selectVals.value = val
}
// 查看详情页
function columnDetail(row) {
  if (!checkPermi(['sys:msg:template:edit'])) {
    return
  }
  router.push({ path: `/base/message/detail/${row.templateId}` })
}
// 行双击事件
const rowDblclick = (row) => {
  if (!checkPermi(['sys:msg:template:edit'])) {
    return
  }
  router.push({ path: `/base/message/detail/${row.templateId}` })
}
</script>
<style lang="scss" scoped>
@import "@/assets/styles/dept.scss";
// @import "@/assets/styles/business.scss";
.input-with-search {
  width: 540px !important;
}
.search {
  margin-top: 15px;
  padding: 0 15px 10px;
}
.container{
  background: #fff;
}
:deep(.el-tabs__header){
  margin-bottom: 0;
}
.basic-head{
  padding: 0 20px;
    border-top-left-radius: 8px;
    border-top-right-radius: 8px;
    background-color: #fff;
}
.reset-search-btn {
    height: 32px;
    line-height: 32px;
    padding: 0 10px;
    margin-left: 15px;
    font-size: 14px;
}
</style>

