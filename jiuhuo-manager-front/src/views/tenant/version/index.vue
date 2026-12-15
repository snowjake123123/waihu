<template>
  <div class="mt10">
    <div class="table">
      <el-table v-loading="loading" :data="list" :height="height - 155">
        <el-table-column label="行号" type="index" width="80"></el-table-column>
        <!-- <el-table-column label="版本ID" align="center" prop="pvId"></el-table-column> -->
        <el-table-column label="版本名称" prop="pvName" />
        <el-table-column label="操作">
          <template #default="scope">
            <el-link :underline="false" :disabled="!checkPermi(['sys:tenant:pvmenu:edit'])" type="primary" @click="editVersion(scope.row.pvId)">编辑</el-link>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <!-- 修改版本 -->
    <el-dialog v-model="editShow" width="40%" class="jh-dialog" append-to-body :close-on-click-modal="false" @close="cancelSubmit">
      <template #header>
        <div class="title"><span />版本配置</div>
      </template>
      <el-form ref="editFormRef" :model="form" label-width="100px" label-suffix="：">
        <el-form-item label="版本ID" prop="pvId">
          <el-input v-model="form.pvId" placeholder="" disabled />
        </el-form-item>
        <el-form-item label="版本名称" prop="pvName" :rules="[{ required: true, trigger: 'blur', message: '' }]">
          <el-input v-model="form.pvName" placeholder="请输入版本名称" />
        </el-form-item>
        <el-form-item label="菜单配置">
          <el-scrollbar :height="400" style="width: 100%;">
            <el-tree
              v-if="form.pvId !== 0"
              ref="editTreeRef"
              class="tree-border"
              :data="menuList"
              show-checkbox
              :check-on-click-node="true"
              node-key="menuId"
              :props="{ label: 'menuName', children: 'children' }"
            ></el-tree>
          </el-scrollbar>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="cancelSubmit">取消</el-button>
          <el-button type="primary" style="margin-left: 30px;" @click="submitForm">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { getVersionList, getVersionDetail, versionConfig } from '@/api/tenant/version'
import { listMenu } from '@/api/meta/menu'
import { handleTree } from '@/utils/util'
import { useWindowSize } from '@vueuse/core'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()
const { height } = useWindowSize()
const editShow = ref(false)
const params = reactive({
  pageNum: 1,
  pageSize: 10
})
const list = ref([])
const loading = ref(false)
const form = reactive({
  pvId: 0,
  pvName: ''
})
const menuList = ref([])
const editFormRef = ref()
const editTreeRef = ref()

onMounted(() => {
  getList()
  getAllMenu()
})

// 查询数据
const getList = () => {
  loading.value = true
  getVersionList(params).then(res => {
    loading.value = false
    list.value = res.data
  }).catch(() => (loading.value = false))
}

// 查询全部菜单
const getAllMenu = () => {
  listMenu().then(res => {
    if (res.code === 200) {
      const { data } = res
      if (data && data.length > 0) {
        menuList.value = handleTree(data, 'menuId', 'parentId', 'children')
      }
    }
  })
}

// 编辑版本
const editVersion = (pvId) => {
  getVersionDetail(pvId).then(res => {
    const data = res.data
    editShow.value = true
    form.pvName = data.pvName
    form.pvId = data.pvId
    form.menuIds = data.menuIds
    data.menuIds.forEach((v) => {
      nextTick(() => {
        editTreeRef.value.setChecked(v, true, false)
      })
    })
  })
}

/** 新增/修改保存 */
const submitForm = () => {
  editFormRef.value.validate(valid => {
    if (valid) {
      // 被选中的菜单节点
      const checkedKeys = editTreeRef.value.getCheckedKeys()
      // 半选中的菜单节点
      const halfCheckedKeys = editTreeRef.value.getHalfCheckedKeys()
      const menuIds = checkedKeys.concat(halfCheckedKeys)
      if (menuIds.length === 0) {
        proxy.$modal.msgSuccess('请选择菜单！')
        return
      }
      form.menuIds = menuIds
      versionConfig(form).then(res => {
        if (res.code === 200) {
          proxy.$modal.msgSuccess('配置成功！')
          editShow.value = false
          getList()
          cancelSubmit()
        }
      })
    }
  })
}

/** 取消保存 */
const cancelSubmit = () => {
  editShow.value = false
  editFormRef.value.resetFields()
  form.pvId = 0
  form.pvName = ''
  form.menuIds = []
}

</script>
<style lang="scss" scoped>
  .table {
    padding: 20px;
    background-color: #fff;
  }
</style>
