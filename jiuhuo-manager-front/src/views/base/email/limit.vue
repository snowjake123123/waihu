<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <el-row class="search">
        <el-col :span="8">
          <el-input v-model="queryParams.keyword" placeholder="例外邮箱" @keyup.enter="handleSearch">
            <template #append>
              <el-button :icon="Search" class="search-btn" @click="handleSearch"></el-button>
            </template>
          </el-input>
        </el-col>
      </el-row>
      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 365" @row-click="rowClick" @selection-change="onSelectionChange">
        <el-table-column type="selection" width="40" fixed />
        <el-table-column type="index" label="行号" width="60" fixed>
          <template #default="scope">
            <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="邮箱账号" prop="mailAccount" />
        <el-table-column label="创建人" prop="createName" />
        <el-table-column label="邮箱类型" prop="restrictArchiveType">
          <template #default="scope">
            <span v-if="scope.row.restrictArchiveType === 0">系统预置</span>
            <span v-else-if="scope.row.restrictArchiveType === 1">内部邮箱</span>
            <span v-else-if="scope.row.restrictArchiveType === 2">用户录入</span>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" prop="createTime" />
        <el-table-column label="备注" prop="remarks" :min-width="100" show-overflow-tooltip />
      </el-table>
			<pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getList"
      />
    </div>
    <!-- 新增/修改限制建档 -->
    <el-dialog v-model="usualShow" width="40%" class="gw-dialog" append-to-body @close="cancelUsual">
      <template #header>
        <div class="title"><span></span>{{ usualForm.id ? '修改限制建档' : '新增限制建档' }}</div>
      </template>
      <el-form ref="usualFormRef" :model="usualForm" label-width="90px" label-suffix="：" :rules="usualRules">
        <el-row>
          <el-col :span="24">
            <el-form-item label="邮箱账号" prop="mailAccount">
              <el-input v-model="usualForm.mailAccount" placeholder="请输入" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人" prop="createName">
              <el-input v-model.trim="usualForm.createName" placeholder="请输入" disabled></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建日期" prop="createTime">
              <el-input v-model.trim="usualForm.createTime" placeholder="请输入" disabled></el-input>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注" prop="remarks">
          <el-input v-model="usualForm.remarks" type="textarea" placeholder="请输入" maxlength="100" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelUsual">取消</el-button>
          <el-button type="primary" @click="saveUsual">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search } from '@element-plus/icons-vue'
import {
	queryExpectionList,
  addExpectionApi,
  updateExpectionApi,
	deleteExpectionApi,
  queryExpectionDetail,
} from '@/api/base/email'
import { useWindowSize } from '@vueuse/core'
import { getCreateUserAndTime } from '@/utils/util'
import { validEmail } from '@/utils/validate'

const { proxy } = getCurrentInstance()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:mail:setting:limit:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:mail:setting:limit:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:mail:setting:limit:delete'],
  },
])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const usualIds = ref([])
const tableRef = ref()
const queryParams = reactive({
	keyword: '',
  pageNum: 1,
  pageSize: 20
})
const { height } = useWindowSize()
// 新增/修改限制建档
const usualShow = ref(false)
const usualForm = ref({})
const usualFormRef = ref()
const usualRules = {
  mailAccount: [
    {
      required: true,
      trigger: 'blur',
      validator: (rule, value, callback) => {
        if (!value) {
          callback(new Error('请输入邮箱账号'))
        } else if (!validEmail(value)) {
          callback('请输入正确的邮箱账号')
        } else {
          callback()
        }
      }
    }
  ]
}

onMounted(() => {
  getList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 查询数据
const getList = () => {
	loading.value = true
	queryExpectionList(0, queryParams).then(res => {
		loading.value = false
    const { data } = res
    list.value = data.records || []
    total.value = data.total
  }).catch(() => { loading.value = false })
}

// 搜索
const handleSearch = () => {
  queryParams.pageNum = 1
  getList()
}

// 多选
const onSelectionChange = (val) => {
  usualIds.value = val.map(item => item.id)
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    usualShow.value = true
    usualForm.value.createName = getCreateUserAndTime().createName
    usualForm.value.createTime = getCreateUserAndTime().createTime
  } else if (id === 2) { // 修改
    if (usualIds.value.length === 0) {
        proxy.$modal.msgWarning('请选择要修改的例外邮箱！')
        return
      }
      if (usualIds.value.length !== 1) {
        proxy.$modal.msgWarning('只能选择一个例外邮箱！')
        return
      }
      getUsualDetail(usualIds.value[0])
  } else if (id === 3) { // 删除
    if (usualIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要删除的例外邮箱！')
      return
    }
    proxy.$modal.confirm('确定删除已选择的例外邮箱？').then(() => {
      deleteExpectionApi(usualIds.value).then(res => {
        proxy.$modal.msgSuccess('删除成功')
          getList()
      })
    }).catch(() => { })
  }
}

// 常规设置查询详情
const getUsualDetail = (id) => {
  queryExpectionDetail(id).then(res => {
    if (res.data) {
      usualShow.value = true
      nextTick(() => {
        usualForm.value = res.data
      })
    }
  })
}

// 常规设置取消
const cancelUsual = () => {
  usualShow.value = false
  usualFormRef.value.resetFields()
  usualForm.value = {}
}

// 常规设置保存
const saveUsual = () => {
  usualFormRef.value.validate(valid => {
    if (valid) {
      usualForm.value.type = 0
      if (usualForm.value.id) { // 修改
        updateExpectionApi(usualForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          cancelUsual()
          getList()
        })
      } else { // 新增
        addExpectionApi(usualForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          cancelUsual()
          getList()
        })
      }
    }
  })
}

</script>
<style lang="scss" scoped>
.table {
	padding: 0 0 20px 15px;
	background-color: #fff;
	.search {
		padding: 15px 0;
	}
}
</style>
