<template>
  <div>
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <el-row class="search">
        <el-col :span="8">
          <el-input v-model="queryParams.keyword" placeholder="品牌名称" @keyup.enter="handleSearch">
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
        <el-table-column label="品牌名称" prop="brandName" />
        <el-table-column label="接收邮件服务器POP3" prop="popHost" />
        <el-table-column label="接收邮件服务器IMAP" prop="imapHost" />
        <el-table-column label="发送邮件服务器SMTP" prop="smtpHost" />
        <el-table-column label="创建人" prop="createName" />
        <el-table-column label="创建时间" prop="createTime" />
      </el-table>
			<pagination
        v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize"
        :total="total"
        @pagination="getList"
      />
    </div>
    <!-- 品牌邮箱新增/修改 -->
    <el-dialog v-model="brandShow" width="800px" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelBrand">
      <template #header>
        <div class="title"><span></span>{{ brandForm.id ? '修改' : '新增' }}品牌邮箱</div>
      </template>
      <el-form ref="brandFormRef" :model="brandForm" label-suffix="：" :rules="brandRules">
        <el-row>
          <el-col :span="24">
            <el-form-item label="品牌邮箱名称" prop="brandName" label-width="170px">
              <el-input v-model="brandForm.brandName" placeholder="" maxlength="30" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="接收邮件服务器POP3" prop="popHost" label-width="170px">
              <el-input v-model="brandForm.popHost" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="端口号" prop="popPort" label-width="100px">
              <el-row :gutter="20">
                <el-col :span="8">
                  <el-input v-model="brandForm.popPort" onkeyup="value=value.replace(/[^0-9]/g,'')" maxlength="5" />
                </el-col>
                <el-col :span="16">
                  <el-checkbox v-model="brandForm.popEnableSsl" @change="popCheckboxChange">SSL加密</el-checkbox>
                </el-col>
              </el-row>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="接收邮件服务器IMAP" prop="imapHost" label-width="170px">
              <el-input v-model="brandForm.imapHost" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="端口号" prop="imapPort" label-width="100px">
              <el-row :gutter="20">
                <el-col :span="8">
                  <el-input v-model="brandForm.imapPort" onkeyup="value=value.replace(/[^0-9]/g,'')" maxlength="5" />
                </el-col>
                <el-col :span="16">
                  <el-checkbox v-model="brandForm.imapEnableSsl"  @change="imapCheckboxChange">SSL加密</el-checkbox>
                </el-col>
              </el-row>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="发送邮件服务器SMTP" prop="smtpHost" label-width="170px">
              <el-input v-model="brandForm.smtpHost" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="端口号" prop="smtpPort" label-width="100px">
              <el-row :gutter="20">
                <el-col :span="8">
                  <el-input v-model="brandForm.smtpPort" onkeyup="value=value.replace(/[^0-9]/g,'')" maxlength="5" />
                </el-col>
                <el-col :span="16">
                  <el-row>
                    <el-col :span="12">
                      <el-checkbox v-model="brandForm.smtpEnableSsl" @change="smtpCheckboxChange">开启SSL</el-checkbox>
                    </el-col>
                    <el-col :span="12">
                      <el-select v-if="brandForm.smtpEnableSsl" v-model="brandForm.smtpSslType" placeholder="请选择" @change="smtpSslTypeChange">
                        <el-option label="SSL/TLS" value="SSL/TLS"></el-option>
                        <el-option label="STARTTLS" value="STARTTLS"></el-option>
                      </el-select>
                    </el-col>
                  </el-row>
                </el-col>
              </el-row>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人" prop="createName" label-width="170px">
              <el-input v-model.trim="brandForm.createName" placeholder="请输入" disabled></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建日期" prop="createTime" label-width="100px">
              <el-input v-model.trim="brandForm.createTime" placeholder="请输入" disabled></el-input>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelBrand">取消</el-button>
          <el-button type="primary" @click="saveBrand">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { Search } from '@element-plus/icons-vue'
import {
	queryBrandList,
  addBrandApi,
  updateBrandApi,
	deleteBrandApi,
  queryBrandDetail,
} from '@/api/base/email'
import { useWindowSize } from '@vueuse/core'
import { getCreateUserAndTime } from '@/utils/util'

const { proxy } = getCurrentInstance()
const actionMenu = ref([
  {
    id: 1,
    name: '新增',
    permission: ['sys:mail:setting:brand:add'],
  },
  {
    id: 2,
    name: '修改',
    permission: ['sys:mail:setting:brand:edit'],
  },
  {
    id: 3,
    name: '删除',
    permission: ['sys:mail:setting:brand:delete'],
  },
])
const list = ref([])
const total = ref(0)
const loading = ref(false)
const brandIds = ref([])
const tableRef = ref()
const queryParams = reactive({
	keyword: '',
  pageNum: 1,
  pageSize: 20
})
const { height } = useWindowSize()
// 品牌邮箱新增/修改
const brandShow = ref(false)
const brandForm = ref({})
const brandFormRef = ref()
const brandRules = {
  brandName: [{ required: true, trigger: 'blur', message: '请选择品牌名称' }],
  popHost: [{ required: true, trigger: 'blur', message: '请输入接收邮件服务器POP3' }],
  popPort: [{ required: true, trigger: 'blur', message: '请输入端口号' }],
  imapHost: [{ required: true, trigger: 'blur', message: '请输入接收邮件服务器IMAP' }],
  imapPort: [{ required: true, trigger: 'blur', message: '请输入端口号' }],
  smtpHost: [{ required: true, trigger: 'blur', message: '请输入接收邮件服务器' }],
  smtpPort: [{ required: true, trigger: 'blur', message: '请输入端口号' }],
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
	queryBrandList(queryParams).then(res => {
		loading.value = false
    const { data } = res
    list.value = data.list || []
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
  brandIds.value = val.map(i => i.id)
}

// 操作栏点击
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 新增
    brandShow.value = true
    brandForm.value.isDefault = 1
    brandForm.value.createName = getCreateUserAndTime().createName
    brandForm.value.createTime = getCreateUserAndTime().createTime
    brandForm.value.popPort = 110
    brandForm.value.imapPort = 143
    brandForm.value.smtpEnableSsl = true
    brandForm.value.smtpPort = 465
    brandForm.value.smtpSslType = 'SSL/TLS'
  } else if (id === 2) { // 修改
    if (brandIds.value.length === 0) {
        proxy.$modal.msgWarning('请选择要修改的品牌邮箱！')
        return
      }
      if (brandIds.value.length !== 1) {
        proxy.$modal.msgWarning('只能选择一个品牌邮箱！')
        return
      }
      getBrandDetail(brandIds.value[0])
  } else if (id === 3) { // 删除
    if (brandIds.value.length === 0) {
        proxy.$modal.msgWarning('请选择要删除的品牌邮箱！')
        return
      }
      proxy.$modal.confirm('确定删除已选择的品牌邮箱？').then(() => {
        deleteBrandApi(brandIds.value).then(res => {
          proxy.$modal.msgSuccess('删除成功')
          getList()
        })
      }).catch(() => { })
  }
}

// 品牌邮箱查询详情
const getBrandDetail = (id) => {
  queryBrandDetail(id).then(res => {
    if (res.data) {
      brandShow.value = true
      nextTick(() => {
        brandForm.value = res.data
      })
    }
  })
}

// pop3 ssl加密checkbox变更
const popCheckboxChange = (val) => {
  if (val) {
    brandForm.value.popPort = 995
  } else {
    brandForm.value.popPort = 110
  }
}

// imap ssl加密checkbox变更
const imapCheckboxChange = (val) => {
  if (val) {
    brandForm.value.imapPort = 993
  } else {
    brandForm.value.imapPort = 143
  }
}

// smtp ssl加密checkbox变更
const smtpCheckboxChange = (val) => {
  if (val) {
    brandForm.value.smtpPort = 465
    brandForm.value.smtpSslType = 'SSL/TLS'
  } else {
    brandForm.value.smtpPort = 25
    brandForm.value.smtpSslType = ''
  }
}

// smtp ssl类型变更
const smtpSslTypeChange = (val) => {
  if (val === 'SSL/TLS') {
    brandForm.value.smtpPort = 465
  } else if (val === 'STARTTLS') {
    brandForm.value.smtpPort = 587
  }
}

// 品牌邮箱取消
const cancelBrand = () => {
  brandShow.value = false
  brandFormRef.value.resetFields()
  brandForm.value = {}
}

// 品牌邮箱保存
const saveBrand = () => {
  brandFormRef.value.validate(valid => {
    if (valid) {
      if (brandForm.value.smtpPort === 25) {
        proxy.$modal.msgWarning('发送邮件服务器SMTP暂不支持25端口号', 4000)
        return
      }
      brandForm.value.smtpEnableSsl = brandForm.value.smtpEnableSsl || false
      brandForm.value.popEnableSsl = brandForm.value.popEnableSsl || false
      brandForm.value.imapEnableSsl = brandForm.value.imapEnableSsl || false
      if (brandForm.value.id) { // 修改
        updateBrandApi(brandForm.value).then(() => {
          proxy.$modal.msgSuccess('修改成功')
          cancelBrand()
          getList()
        })
      } else { // 新增
        addBrandApi(brandForm.value).then(() => {
          proxy.$modal.msgSuccess('新增成功')
          cancelBrand()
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
