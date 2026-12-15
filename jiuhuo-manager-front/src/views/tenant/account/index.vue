<template>
  <div class="wrap mt10">
    <div>
      <ActionMenu :data="actionMenu" @action-click="menuClick" />
      <div class="table">
        <div class="search">
          <CommonSearch ref="commonSearchRef" placeholder="企业名称、手机号、邮箱" style="padding: 0;" @search="onSearch" @input-search="onSearchFilter" />
          <el-date-picker
            v-model="searchTimes"
            type="daterange"
            range-separator="-"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            unlink-panels
            style="width: 400px;flex-grow: 0;margin: 0 20px;"
            @change="datePickerChange"
          />
          <el-button class="reset" @click="resetSearchClick">重置</el-button>
        </div>
        <el-table
          ref="tableRef"
          v-loading="isLoading"
          row-key="applyId"
          :data="pageList"
          :height="height - 290"
          @row-click="rowClick"
          @selection-change="onSelectionChange"
        >
          <el-table-column type="selection" width="55" />
          <el-table-column type="index" width="55" label="行号" fixed :resizable="false">
            <template #default="scope">
              <span>{{ (queryParams.pageNum - 1) * queryParams.pageSize + scope.$index + 1 }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="companyName" label="企业名称" show-overflow-tooltip></el-table-column>
          <el-table-column prop="employeesNum" label="员工数量" show-overflow-tooltip>
            <template #default="scope">
              <span>{{ trialUserList.find(i => i.value === scope.row.employeesNum)?.label }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="姓名" show-overflow-tooltip></el-table-column>
          <el-table-column prop="sex" label="性别" show-overflow-tooltip>
            <template #default="scope">
              <span v-if="scope.row.sex === 0">男</span>
              <span v-else-if="scope.row.sex === 1">女</span>
              <span v-else>未知</span>
            </template>
          </el-table-column>
          <el-table-column prop="post" label="职位" show-overflow-tooltip></el-table-column>
          <el-table-column prop="phone" label="手机号" show-overflow-tooltip></el-table-column>
          <el-table-column prop="email" label="邮箱" show-overflow-tooltip></el-table-column>
          <el-table-column prop="duration" label="总试用时长(天)" show-overflow-tooltip></el-table-column>
          <el-table-column prop="pvId" label="申请版本" show-overflow-tooltip>
            <template #header>
              申请版本
              <ColumnFilter
                v-model:selectValue="queryParams.pvIds"
                is-checkbox
                :select-list="[
                  { name:'全部', value: 'all' },
                  ...pvList,
                ]"
                @on-change="filterChange"
              />
            </template>
            <template #default="scope">
              <span>{{ pvList.find(i => `${i.value}` === scope.row.pvId)?.name || '' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="创建时间" show-overflow-tooltip></el-table-column>
          <el-table-column prop="expirationTime" label="到期时间" show-overflow-tooltip></el-table-column>
          <el-table-column prop="expirationStatus" label="账号状态" show-overflow-tooltip>
            <template #header>
              账号状态
              <ColumnFilter
                v-model:selectValue="queryParams.expirationStatusList"
                is-checkbox
                :select-list="[
                  { name:'全部', value: 'all' },
                  { name:'未过期', value: 0 },
                  { name:'已过期', value: 1 },
                ]"
                @on-change="filterChange"
              />
            </template>
            <template #default="scope">
              <CommonTag
                :data="[
                  { name: '已过期', value: true, type: 'danger' },
                  { name: '未过期', value: false, type: '' },
                ]"
                :value="scope.row.expirationStatus"
              />
            </template>
          </el-table-column>
          <el-table-column prop="" label="操作" width="110">
            <template #default="scope">
              <el-space :size="20">
                <el-link v-hasPermi="['sys:tenant:trialAccount:queryPw']" type="primary" :underline="false" @click.stop="handleView(scope.row)">查看密码</el-link>
              </el-space>
            </template>
          </el-table-column>
        </el-table>
        <pagination
          v-model:page="queryParams.pageNum"
          v-model:limit="queryParams.pageSize"
          :total="pageTotal"
          @pagination="getPageList"
        />
      </div>
    </div>
    <!-- 账号续期 -->
    <el-dialog v-model="renewalShow" class="jh-dialog" width="500px" :close-on-click-modal="false" @close="cancelRenewal">
      <template #header>
        <div class="title"><span></span>试用续期</div>
      </template>
      <el-form ref="renewalFormRef" :model="renewalForm" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="客户名称：" prop="">
              <div>{{ renewalForm.companyName || '' }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="已试用时长：" prop="duration">
              <div>{{ renewalForm.duration }}天</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="续期时长：" prop="renewalDuration" :rules="[{required: true, trigger: 'blur', message: '请输入续期天数'}]">
              <el-input v-model.trim="renewalForm.renewalDuration" maxlength="2" placeholder="请输入续期天数" oninput="value=value.replace(/^0|[^0-9]/g,'')" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelRenewal">取消</el-button>
          <el-button :loading="renewalLoading" type="primary" style="margin-left: 30px;" @click="renewalSubmit">保存</el-button>
        </span>
      </template>
    </el-dialog>
    <!-- 查看密码 -->
    <el-dialog v-model="viewPwdShow" class="jh-dialog" width="500px" :close-on-click-modal="false" @close="viewPwdShow = false">
      <template #header>
        <div class="title"><span></span>查看密码</div>
      </template>
      <el-form :model="viewPwdForm" label-width="100px">
        <el-row>
          <el-col :span="24">
            <el-form-item label="手机号：" prop="phone" style="margin-bottom: 10px;">
              <div>{{ viewPwdForm.phone || '' }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="邮箱：" prop="email" style="margin-bottom: 10px;">
              <div>{{ viewPwdForm.email || '' }}</div>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="密码：" prop="password" style="margin-bottom: 10px;">
              <div>{{ viewPwdForm.password || '' }}</div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div style="text-align: center;">
        <el-button type="primary" @click="copyPwd">复制全部</el-button>
      </div>
    </el-dialog>
  </div>
</template>
<script setup name="TenantApply">
import { useWindowSize } from '@vueuse/core'
import {
  queryAccountPageApi,
  accountRenewalApi,
  accountViewPwdApi,
} from '@/api/tenant/account'
import ColumnFilter from '@/components/ColumnFilter'
import CommonSearch from '@/components/CommonSearch'
import { useDebounceFn } from '@vueuse/core'
import CommonTag from '@/components/CommonTag'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const queryParams = reactive({
  pageNum: 1,
  pageSize: 20,
  keyword: '',
  startTime: '',
  endTime: '',
  pvIds: [],
  expirationStatusList: [],
})
const searchTimes = ref([])
const isLoading = ref(false)
const pageList = ref([])
const pageTotal = ref(0)
const selectIds = ref([])
const commonSearchRef = ref()
const tableRef = ref()
const pvList = ref([
  {
    name: '基础版',
    value: 1,
  },
  {
    name: '专业版',
    value: 8,
  },
  {
    name: '企业版',
    value: 2,
  },
  {
    name: '旗舰版',
    value: 3,
  },
])
const trialUserList = ref([
  {
    label: '1~10人',
    value: 1,
  },
  {
    label: '10~30人',
    value: 2,
  },
  {
    label: '30~50人',
    value: 3,
  },
  {
    label: '50人以上',
    value: 4,
  }
])
const actionMenu = ref([
  {
    id: 1,
    name: '续期',
    permission: ['sys:tenant:trialAccount:renewal'],
  },
])
// 续期
const renewalShow = ref(false)
const renewalForm = ref({})
const renewalFormRef = ref()
const renewalLoading = ref(false)
// 查看密码
const viewPwdShow = ref(false)
const viewPwdForm = ref({})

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

const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
// 分页查询数据
const getPageList = () => {
  isLoading.value = true
  queryAccountPageApi(queryParams).then(res => {
    isLoading.value = false
    const { data } = res
    pageTotal.value = data.total
    pageList.value = data.records || []
  }).catch(() => {
    isLoading.value = false
  })
}

// 操作栏
const menuClick = (data) => {
  const { id } = data
  if (id === 1) { // 新增
    if (selectIds.value.length === 0) {
      proxy.$modal.msgWarning('请选择要续期的账号！')
      return
    }
    if (selectIds.value.length !== 1) {
      proxy.$modal.msgWarning('只能选择一个账号！')
      return
    }
    const item = selectIds.value[0]
    renewalShow.value = true
    renewalForm.value.applyId = item.applyId
    renewalForm.value.companyName = item.companyName || ''
    renewalForm.value.duration = item.duration || ''
  }
}

// 日期筛选变更
const datePickerChange = (val) => {
  if (val) {
    queryParams.startTime = val[0]
    queryParams.endTime = val[1]
  } else {
    queryParams.startTime = ''
    queryParams.endTime = ''
  }
  queryParams.pageNum = 1
  getPageList()
}

// 输入框筛选
function onSearch(value) {
  queryParams.pageNum = 1
  queryParams.keyword = value ? value.trim() : ''
  getPageList()
}

// 重置搜索
const resetSearchClick = () => {
  queryParams.pageNum = 1
  commonSearchRef.value.searchValue = ''
  queryParams.keyword = ''
  queryParams.keyword = ''
  queryParams.startTime = ''
  queryParams.endTime = ''
  queryParams.pvIds = []
  queryParams.expirationStatusList = []
  searchTimes.value = []
  getPageList()
}

// 输入框输入
function onSearchFilter(value) {
  if (!value) {
    queryParams.keyword = ''
    onSearch()
  }
}

// 表格多选
const onSelectionChange = (val) => {
  selectIds.value = val
}

// 状态筛选
const filterChange = () => {
  queryParams.pageNum = 1
  getPageList()
}

// 查看密码
const handleView = (row) => {
  viewPwdShow.value = true
  accountViewPwdApi(row.applyId).then(res => {
    viewPwdForm.value.phone = row.phone || ''
    viewPwdForm.value.email = row.email || ''
    viewPwdForm.value.password = res.data || ''
  })
}

// 取消续期
const cancelRenewal = () => {
  renewalShow.value = false
  renewalFormRef.value.resetFields()
}

// 保存续期
const renewalSubmit = () => {
  renewalFormRef.value.validate((valid) => {
    if (valid) {
      accountRenewalApi(renewalForm.value).then(() => {
        proxy.$modal.msgSuccess('续期成功！')
        cancelRenewal()
        getPageList()
      })
    }
  })
}

// 查看密码-复制全部
const copyPwd = () => {
  const text = `手机号：${viewPwdForm.value.phone}\n邮箱：${viewPwdForm.value.email}\n密码：${viewPwdForm.value.password}`
  debouncedFn(text)
  // viewPwdForm.value = {}
  viewPwdShow.value = false
}

// 防抖函数
const debouncedFn = useDebounceFn((text) => {
  try {
    navigator.clipboard.writeText(text)
    proxy.$modal.msgSuccess('已添加到剪贴板！')
  } catch (error) {
    const textarea = document.createElement('textarea')
    textarea.value = text
    textarea.style.position = 'fixed'
    document.body.appendChild(textarea)
    textarea.select()
    document.execCommand('copy')
    document.body.removeChild(textarea)
    proxy.$modal.msgSuccess('已添加到剪贴板！')
  }
}, 500)

</script>

<style lang="scss" scoped>
@import '@/assets/styles/variables.module.scss';

.wrap {
  background-color: #fff;
  .table {
    padding: 10px 0 0 20px;
    .search {
      display: flex;
      padding-bottom: 10px;
    }
  }
}
</style>
