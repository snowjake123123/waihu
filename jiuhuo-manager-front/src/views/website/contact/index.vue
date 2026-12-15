<template>
  <div class="app-container">
    <div class="mt10 search">
      <el-table
        v-loading="isLoading"
        :data="pageList"
        :height="height - 205"
      >
        <el-table-column type="index" width="55" label="行号" fixed>
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="enterpriseName" label="企业名称" show-overflow-tooltip></el-table-column>
        <el-table-column prop="contactName" label="姓名" show-overflow-tooltip></el-table-column>
        <el-table-column prop="phone" label="电话" show-overflow-tooltip></el-table-column>
        <el-table-column prop="message" label="留言" show-overflow-tooltip></el-table-column>
        <el-table-column prop="createTime" label="提交时间" show-overflow-tooltip></el-table-column>
        <el-table-column prop="" label="分配状态">
          <template #default="scope">
            <CommonTag
              :data="[
                { name: '未分配', value: false, type: '' },
                { name: '已分配', value: true, type: 'success' }
              ]"
              :value="scope.row.isHandle"
            />
          </template>
        </el-table-column>
        <el-table-column prop="result" label="分配人" show-overflow-tooltip></el-table-column>
        <el-table-column prop="handleTime" label="分配时间" show-overflow-tooltip></el-table-column>
        <el-table-column prop="" label="操作" fixed="right" width="100">
          <template #default="scope">
            <el-link type="primary" :underline="false" @click="changeRowStatus(scope.row)">分配</el-link>
          </template>
        </el-table-column>
      </el-table>
      <pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getPageList" />
    </div>
    <!-- 修改状态 -->
    <el-dialog v-model="editRoleShow" class="jh-dialog" :width="'600px'" :close-on-click-modal="false" @close="cancelChange">
      <template #header>
        <div class="title"><span></span>分配</div>
      </template>
      <el-form ref="editFormRef" :model="editForm" label-width="100px">
        <el-row>
          <!-- <el-col :span="24">
            <el-form-item label="分配状态：" prop="isHandle" :rules="[{required: true, trigger: 'blur', message: '请选择分配状态'}]">
              <el-radio-group v-model="editForm.isHandle">
                <el-radio :label="false">未分配</el-radio>
                <el-radio :label="true">已分配</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col> -->
          <el-col :span="24">
            <el-form-item label="分配人：" prop="result">
              <el-input v-model.trim="editForm.result" placeholder="请输入"></el-input>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelChange">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="saveChange">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { queryContactPageApi, handleContactApi } from '@/api/website/contact'
import { useWindowSize } from '@vueuse/core'
import CommonTag from '@/components/CommonTag'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const isLoading = ref(false)
const total = ref(0)
const pageList = ref([])
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
})
// 修改状态
const editRoleShow = ref(false)
const editForm = ref({})
const editFormRef = ref()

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

// 查询列表数据
const getPageList = () => {
  isLoading.value = true
  queryContactPageApi(queryParams).then(res => {
    isLoading.value = false
    const { data } = res
    total.value = data.total
    pageList.value = data.records || []
  }).catch(() => {
    isLoading.value = false
  })
}

// 修改状态
const changeRowStatus = (row) => {
  editRoleShow.value = true
  editForm.value.isHandle = row.isHandle
  editForm.value.result = row.result || undefined
  editForm.value.id = row.id
}

/** **************************修改状态********************** */

// 取消保存修改状态
const cancelChange = () => {
  editRoleShow.value = false
  editFormRef.value.resetFields()
  editForm.value.id = ''
}

// 保存修改状态
const saveChange = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      handleContactApi(editForm.value).then(() => {
        proxy.$modal.msgSuccess('分配成功')
        cancelChange()
        getPageList()
      })
    }
  })
}
</script>
<style lang="scss" scoped>
.app-container {
  .search {
    background-color: #fff;
    padding: 15px 0 0 15px;
  }
}
</style>
