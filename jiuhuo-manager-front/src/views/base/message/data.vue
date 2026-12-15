<template>
  <div>
    <el-form
      ref="basicFormRef"
      :model="infoForm"
      :rules="infoFormRules"
      label-width="120px"
      class="gw-form C404041"
      label-suffix="："
    >
      <div class="head">
        <!-- 操作按钮 -->
        <ActionMenu :data="actionData" @action-click="menuClick" />
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col :span="6">
              <el-form-item label="消息模板类型" prop="messageType">
                <el-select v-model="infoForm.messageType" placeholder="请选择"  disabled >
                  <el-option
                      v-for="item in [{ name: '系统通知', value: 1, },
                            { name: '任务消息', value: 2, },
                            { name: '业务消息', value: 3, },
                            { name: '预警消息', value: 4, },]"
                      :key="item.value"
                      :value="item.value"
                      :label="item.name"
                  ></el-option>
                </el-select>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="模板消息key" prop="messageKey" class="gw-select-wrap">
                <CommonSelect
                    v-model="infoForm.messageKey"
                    :data="keyArr"
                    :columns="[
                      { label: '标题', value: 'msgTitle' },
                      { label: 'key', value: 'msgKey' },
                      ]"
                    table-title="接收人"
                    value="msgKey"
                    label="msgTitle"
                    @onChange="changeInfo"
                />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="业务类型" prop="billTypeDesc">
                <el-input
                  v-model.trim="infoForm.billTypeDesc"
                  disabled
                ></el-input>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="是否跳转" prop="isJump">
                <el-radio-group v-model="infoForm.isJump" disabled>
                  <el-radio :label="true">是</el-radio>
                  <el-radio :label="false">否</el-radio>
                </el-radio-group>
              </el-form-item>
            </el-col>
            <el-col>
              <el-form-item label="消息模板标题" prop="messageTitle">
                <el-input v-model.trim="infoForm.messageTitle"  placeholder="请输入"></el-input>
              </el-form-item>
            </el-col>
            <el-col>
              <el-form-item label="消息模板内容" prop="messageContent">
                <el-input v-model.trim="infoForm.messageContent" type="textarea"  maxlength="100" show-word-limit resize="none" :autosize="{ minRows: 2 }" placeholder="请输入"></el-input>
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="创建人" prop="createName">
                <el-input v-model="infoForm.createName" placeholder="请输入" disabled />
              </el-form-item>
            </el-col>
            <el-col :span="6">
              <el-form-item label="创建时间" prop="createTime">
                <el-input v-model.trim="infoForm.createTime" placeholder="请输入" disabled />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup name="BaseMessageData">
import { ref, onMounted } from 'vue'
import ActionMenu from '@/components/ActionMenu' // 按钮组
// 下拉选择框组件
import CommonSelect from '@/components/CommonSelect'
import { getCreateUserAndTime } from '@/utils/util'
import { tempDetail, tempEdit, tempAdd, keyList } from '@/api/base/message'
const { proxy } = getCurrentInstance() // 全局调用
const route = useRoute()
const loading = ref(false)
const infoForm = ref({
  deleteFlag: 0,
  createName: getCreateUserAndTime().createName,
  createTime: getCreateUserAndTime().createTime
}) // 基本信息
const basicFormRef = ref() // 表单效验
const keyArr = ref([]) // 消息key数据
const messageId = ref(route.params.messageId || '')
const infoFormRules = {
  messageKey: [{
    required: true,
    message: '请选择消息',
    trigger: 'change'
  }],
  messageTitle: [{
    required: true,
    message: '请输入标题',
    trigger: ['blur', 'change']
  }],
  messageContent: [{
    required: true,
    message: '请输入内容',
    trigger: 'blur'
  }],
}
const actionData = ref([
  {
    id: 1,
    name: '保存',
  },
  {
    id: 2,
    name: '修改',
    disabled: true,
  },
  {
    id: 3,
    name: '删除',
    disabled: true,
  },
])

// 提交
async function submitButton() {
  // try { await infoFormRef.value.validate() } catch (e) { return false }
  basicFormRef.value.validate((valid) => {
    if (valid) {
      const param = infoForm.value
      if (messageId.value !== '0') {
        tempEdit(param).then(res => {
          if (res.code === 200) {
            proxy.$modal.msgSuccess(`修改成功！`)
            proxy.$tab.closeOpenPage({ name: 'BaseMessage' })
          }
        })
      } else {
        tempAdd(param).then(res => {
          if (res.code === 200)  {
            proxy.$modal.msgSuccess(`新增成功！`)
            proxy.$tab.closeOpenPage({ name: 'BaseMessage' })
          }
        })
      }
    } else {
      return false
    }
  })

  
}
// 点击操作栏
function menuClick(item) {
  const { id } = item
  if (id === 1) {
    submitButton()
  }
}

onMounted(async() => {
  const keyRes = await keyList()
  keyArr.value = keyRes.data
  if (messageId.value !== '0') {
    await getDetail()
  } else {
    infoForm.value.messageType = Number(route.query?.type)
  }
})
// key下拉事件
function changeInfo() {
  const item = keyArr.value?.find(i => i.msgKey === infoForm.value.messageKey)
  infoForm.value.isJump = item.isJump
  infoForm.value.billType = item.billType
  infoForm.value.billTypeDesc = item.billTypeDesc
  infoForm.value.messageTitle = item.msgTitle
}
// 获取详情
async function getDetail() {
  loading.value = true
  const res = await tempDetail(messageId.value)
  infoForm.value = res.data
  loading.value = false
}

</script>

<style lang="scss" scoped>
// @import "@/assets/styles/business.scss";

</style>