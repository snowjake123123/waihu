<template>
  <div v-loading="loading">
    <el-form ref="InfoFormRef" :model="infoForm" label-width="110px" label-suffix="：" class="gw-form C404041">
      <div class="head">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionData" class="action" @actionClick="menuClick"  />
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col :span="6">
              <el-form-item label="消息模板类型" prop="messageType">
                <span class="detail_text" v-if="infoForm.messageType === 3">业务消息</span>
                <span class="detail_text" v-else-if="infoForm.messageType === 1">系统通知</span>
                <span class="detail_text" v-else-if="infoForm.messageType === 2">任务消息</span>
                <span class="detail_text" v-else-if="infoForm.messageType === 4">预警消息</span>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="模板消息key" prop="messageKey">
                <span class="detail_text">{{ keyArr?.find(i => i.msgKey == infoForm.messageKey)?.msgTitle }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="业务类型" prop="billTypeDesc">
                <span class="detail_text">{{ infoForm.billTypeDesc }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="是否跳转" prop="isJump">
                <span class="detail_text">{{ infoForm.isJump ? '是' : '否' }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="消息模板标题" prop="messageTitle">
                <span class="detail_text">{{ infoForm.messageTitle }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="消息模板内容" prop="messageContent">
                <span class="detail_text">{{ infoForm.messageContent }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="创建人">
                <span class="detail_text">{{ infoForm.createName }}</span>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="创建时间">
                <span class="detail_text">{{ infoForm.createTime }}</span>
              </el-form-item>
            </el-col>
          </el-row>
      </div>
      </div>
    </el-form>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import ActionMenu from '@/components/ActionMenu' // 按钮组
import { tempDetail, tempEdit, tempDel, keyList } from '@/api/base/message'
const { proxy } = getCurrentInstance() // 全局调用
const route = useRoute()
const router = useRouter() // 路由
const loading = ref(false)
const infoForm = ref({}) // 表单
const keyArr = ref([]) // 消息key数据
const messageId = ref(route.params.messageId || '') // id
const actionData = ref([
  {
    id: 1,
    name: '保存',
    disabled: true,
  },
  {
    id: 2,
    name: '修改',
  },
  {
    id: 3,
    name: '删除',
  },
])
onMounted(async() => {
  await getDetail()
})
// 点击操作栏
function menuClick(item) {
  const { id } = item
  if (id === 2) {
    router.push({ path: `/base/message/data/${messageId.value}` })
  } else if (id === 3) {
    delButton()
  } else if (id === 4) {
    submitButton()
  }
}
// 提交
async function submitButton() {
  const param = infoForm.value
  await tempEdit(param)
  proxy.$modal.msgSuccess(`提交成功！`)
  proxy.$tab.closeCurrentPage(route)
}

// 删除
async function delButton() {
  await tempDel([messageId.value])
  proxy.$modal.msgSuccess(`删除成功！`)
  proxy.$tab.closeOpenPage({ name: 'BaseMessage' })
}


// 获取详情
async function getDetail() {
  loading.value = true
  const keyRes = await keyList()
  keyArr.value = keyRes.data
  const res = await tempDetail(messageId.value)
  infoForm.value = res.data
  loading.value = false
}

</script>

<style lang="scss" scoped>
// @import "@/assets/styles/business.scss";

</style>
