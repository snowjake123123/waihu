
<template>
  <div class="mt10">
    <!-- 操作按钮 -->
    <ActionMenu :data="actionMenu" @action-click="menuClick" />
    <div class="table">
      <div class="query">
        <el-input v-model.trim="params.keyword" placeholder="租户编号、租户简称、租户账号、默认租户" input-style="width: 500px">
          <template #append>
            <el-button :icon="Search" class="search-btn" @click="handleQuery" />
          </template>
        </el-input>
        <el-checkbox v-model="params.onlyOpened" label="只看已开通的租户" @change="handleChange"></el-checkbox>
      </div>
      <el-table ref="tableRef" v-loading="loading" :data="list" :height="height - 325" @row-click="rowClick" @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="38" align="center" />
        <el-table-column type="index" label="行号" width="55" fixed>
          <template #default="scope">
            <span>{{ (params.pageNum - 1) * params.pageSize + scope.$index + 1 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="租户编号" width="100">
          <template #default="scope">
            <el-link :underline="false" type="primary" @click="lookDetail(scope.row.tenantId)">{{ scope.row.tenantCode }}</el-link>
          </template>
        </el-table-column>
        <el-table-column label="租户简称" prop="tenantName" :min-width="150" show-overflow-tooltip />
        <el-table-column label="租户账号" prop="tenantAccount" :min-width="150" show-overflow-tooltip />
        <el-table-column label="租户状态" width="100" prop="tenantStatus">
          <template #header>
            租户状态
            <ColumnFilter
                v-model:selectValue="params. isEnabledList"
                is-checkbox
                :select-list="[
                { name:'全部', value: 'all' },
                { name:'启用', value: 0 },
                { name:'禁用', value: 1 },
              ]"
              @on-change="filterChange"
            />
          </template>
          <template #default="scope">
            <common-tag
              :data="[
                { name: '启用', value: 0, type: 'success' },
                { name: '禁用', value: 1, type: 'danger' }
              ]"
              :value="scope.row.isEnabled"
            />
          </template>
        </el-table-column>
        <el-table-column label="默认组织" prop="orgNameDefault" :min-width="150" show-overflow-tooltip />
        <el-table-column label="产品类型" prop="pvName" :min-width="150" show-overflow-tooltip>
          <template #header>
            产品类型
            <ColumnFilter
                v-model:selectValue="params.pvIdList"
                is-checkbox
                :select-list="[
                { name:'全部', value: 'all' },
                ...pvList,
              ]"
                @on-change="filterChange"
                @on-click="getPvList"
            />
          </template>
        </el-table-column>
        <el-table-column label="WhatsApp" prop="whatsappMaxCount" width="120" show-overflow-tooltip >
          <template #default="scope">
            {{scope.row.whatsappMaxCount === null ? 0 : scope.row.whatsappMaxCount === -1 ? '-' : scope.row.whatsappMaxCount }}
          </template>
        </el-table-column>
        <el-table-column label="更新人" prop="updateByName" width="100" />
        <el-table-column label="更新时间" prop="updateTime" width="180" /></el-table>
      <pagination
          v-show="total > 0"
          v-model:page="params.pageNum"
          v-model:limit="params.pageSize"
          :total="total"
          @pagination="getList" />
    </div>
    <!-- 租户配置 -->
    <el-dialog v-model="settingShow" width="584px" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelSetting">
      <template #header>
        <div class="title"><span />租户配置</div>
      </template>
      <el-form ref="settingFormRef" class="form" :model="settingForm" label-width="100px" label-suffix="：">
        <el-form-item label="租户简称" prop="tenantName">
          <span style="display: block;line-height: 28px">{{ settingForm.tenantName }}</span>
        </el-form-item>
        <span class="group-title">最大账号数</span>
        <div class="chat-group">
          <el-form-item v-for="item in settingForm.quotaItems"  :label="item.accountType" :prop="item.accountType" style="width: 90%; margin-left: 5%">
            <el-input v-model="item.maxAccountCount" placeholder="" />
          </el-form-item>
        </div>

      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSetting">取消</el-button>
          <el-button :loading="settingLoading" type="primary" style="margin-left: 30px;" @click="saveSetting">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { Search } from '@element-plus/icons-vue'
import CommonTag from '@/components/CommonTag'
import { useRouter } from 'vue-router'
import { useWindowSize } from '@vueuse/core'
import { getVersionNumberListApi } from '@/api/tenant/versionNumberManage'
import {  getVersionList } from '@/api/tenant/version'
import ColumnFilter from '@/components/ColumnFilter'
import {getCurrentInstance, onMounted, reactive, ref} from "vue";
import {chatPageApi, getQuotaListByTenantApi, saveTenantMaxCountApi} from "@/api/resource/chat";

const { proxy } = getCurrentInstance()
const { height } = useWindowSize() // 窗口高度
const router = useRouter()

const params = reactive({
  keyword: '',
  pageNum: 1,
  pageSize: 10,
  isEnabledList: [0],
  pvIdList: [],
  isPay: null,
  onlyOpened: true
})
const ids = ref([])
const list = ref([])
const loading = ref(false)
const total = ref(0)
const tableRef = ref()
const softwareVersionList = ref([])
const actionMenu = ref([
  {
    id: 1,
    name: '账号管理',
    permission: ['resource:chat:account'], //
  },
])
const pvList = ref([])
const settingShow = ref(false)
const settingForm = ref({
  quotaItems:[
    { accountType: 'WHATSAPP', maxAccountCount: 5 },
  ]
})
const settingFormRef = ref()
const settingMenuList = ref([])
const settingLoading = ref(false)

onMounted(() => {
  getList()
  getVersionNumberList()
})
const rowClick = (row) => {
  tableRef.value.clearSelection()
  tableRef.value.toggleRowSelection(row)
}
const getVersionNumberList = () => {
  getVersionNumberListApi({}).then(res => {
    softwareVersionList.value = res.data
  })
}

/**
 * 查询数据
 */
const getList = () => {
  loading.value = true
  chatPageApi(params).then(res => {
    loading.value = false
    const data = res.data
    list.value = data.records
    total.value = data.total
  }).catch(() => { loading.value = false })
}

/**
 * 操作栏点击
 * @param item
 */
const menuClick = (item) => {
  const { id } = item
   if (id === 1) { // 租户配置
    if (ids.value.length === 0) {
      proxy.$modal.msgWarning('请选择租户')
      return
    }
    if (ids.value.length !== 1) {
      proxy.$modal.msgWarning('暂不支持多选数据')
      return
    }

    const obj = list.value.find(item => item.tenantId === ids.value[0])
    settingForm.value.tenantName = obj.tenantName
    settingForm.value.tenantId = ids.value[0]
    settingForm.value.pvId = obj.pvId
    settingForm.value.pvName = obj.pvName
     getQuotaListByTenantApi({tenantId: ids.value[0]}).then(res => {
       if(res.data.length > 0){
         settingShow.value = true
         settingForm.value.quotaItems = res.data
       } else {
         proxy.$modal.msgWarning('该租户未开通智能沟通服务，请先开通智能沟通服务')
         settingShow.value = false
         return false
       }

    })
  }
}

/**
 * 状态筛选
 */
const filterChange = () => {
  params.pageNum = 1
  getList()
}

/**
 *  查询版本漏斗数据
 */
const getPvList = () => {
  getVersionList().then(res => {
    const list = res.data || []
    const arr = []
    list.forEach(item => {
      arr.push({
        name: item.pvName,
        value: item.pvId,
      })
    })
    pvList.value = arr
  })
}


/** 选择条数  */
const handleSelectionChange = (selection) => {
  ids.value = selection.map(item => item.tenantId)
}

/**
 * 搜索
 */
const handleQuery = () => {
  params.pageNum = 1
  params.pvIdList = []
  getList()
}

/**
 * 查看租户
 * @param tenantId
 */
const lookDetail = (tenantId) => {
  router.push({ name: 'TenantDetail', params: { tenantId }})
}



/** ************************************* 租户配置 *********************************** */


/**
 * 关闭设置
 */
const cancelSetting = () => {
  settingShow.value = false
  settingLoading.value = false
  settingMenuList.value = []
  settingForm.value = {}
}

/**
 * 保存设置
 */
const saveSetting = () => {
  settingFormRef.value.validate(valid => {
    if (valid) {

      if (settingLoading.value) {
        return
      }
      settingLoading.value = true
      saveTenantMaxCountApi(settingForm.value).then(() => {
        settingLoading.value = false
        proxy.$modal.msgSuccess('配置成功！')
        getList()
        cancelSetting()
      }).catch(() => {
        settingLoading.value = false
      })
    }
  })
}

/**
 *  只看已开通的租户
 */
const handleChange = (val) => {
  console.log(val)
  params.pageNum = 1
  params.onlyOpened = val
  getList(params)
}


</script>
<style lang="scss" scoped>
.group-title{
  color: #333;
  font-weight: 600;
  display: block;
  padding: 0 25px 20px;
}
.chat-group{
  padding-left: 20px;
  :deep(.el-form-item){
    margin-bottom: 16px;
  }
}
.table {
  padding: 20px 0 20px 20px;
  background-color: #fff;
  .query {
    display: flex;
    justify-content: space-between;
    padding: 0 20px 15px 0;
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
.operate {
  padding-bottom: 15px;
  .btn {
    height: 26px;
    padding: 0 0;
    margin: 0 0;
    display: block;
  }
}
.danger-color {
  color: var(--el-color-danger);
}
.form{
  :deep(.el-form-item){
    .el-form-item__label{
      height: 28px;
    }
  }
}
</style>
