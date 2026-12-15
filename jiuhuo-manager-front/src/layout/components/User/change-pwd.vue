<template>
  <div>
    <!-- 修改密码 -->
    <el-dialog
      v-model="isPasswordShow"
      class="jh-dialog"
      :width="'560px'"
      append-to-body
      :close-on-click-modal="false"
    >
      <template #header>
        <div class="title"><span></span>修改密码</div>
      </template>
      <el-form
        ref="passwordFormRef"
        :model="passwordForm"
        :rules="passwordRules"
        label-width="100px"
      >
        <el-form-item label="原密码：" prop="oldPassword">
          <el-input v-model.trim="passwordForm.oldPassword" type="password" show-password auto-complete="new-password" :readonly="isReadonly" :minlength="6" maxlength="20" placeholder="请输入" @focus="(isReadonly = false)"></el-input>
        </el-form-item>
        <el-form-item label="新密码：" prop="newPassword">
          <el-input v-model.trim="passwordForm.newPassword" type="password" show-password auto-complete="new-password" :readonly="isReadonly" :minlength="6" maxlength="20" placeholder="请输入" @focus="(isReadonly = false)"></el-input>
        </el-form-item>
        <el-form-item label="确认新密码：" prop="confirmPassword">
          <el-input v-model.trim="passwordForm.confirmPassword" type="password" show-password auto-complete="new-password" :readonly="isReadonly" :minlength="6" maxlength="20" placeholder="请输入" @focus="(isReadonly = false)"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="onClosePassword">取消</el-button>
          <el-button :loading="isSubmit" type="primary" style="margin-left: 30px;" @click="onSubmitPassword">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup name="">
import { editUserPwd } from '@/api/system/user'

const emits = defineEmits(['refresh'])
const { proxy } = getCurrentInstance()
const isSubmit = ref(false)
const isReadonly = ref(true)
const isPasswordShow = ref(false)
const passwordForm = reactive({
  confirmPassword: '',
  newPassword: '',
  oldPassword: '',
  id: '',
})
const validatePassword = (rule, value, callback) => {
  if (!value || value.trim().length === 0) {
    callback(new Error('请输入'))
  } else if (value.length < 8) {
    callback(new Error('密码长度不能小于8位'))
  } else {
    const regex = /^[a-zA-Z0-9!@#$%&*,._]+$/
    if (!regex.test(value)) {
      callback(new Error('请输入数字、字母或!@#$%&*,._'))
    }
    callback()
  }
}
const validateConfigPassword = (rule, value, callback) => {
  if (value === '') {
    callback(new Error('请输入'))
  } else {
    if (value !== passwordForm.newPassword) {
      callback(new Error('两次密码不一致，请重新输入'))
    } else {
      callback()
    }
  }
}
const passwordRules = {
  oldPassword: [{ required: true, trigger: 'blur', message: '请输入旧密码' }],
  newPassword: [{ required: true, trigger: 'blur', validator: validatePassword }],
  confirmPassword: [{ required: true, trigger: 'blur', validator: validateConfigPassword }],
}
function open(userId) {
  resetPasswordForm()
  passwordForm.id = userId
  isPasswordShow.value = true
}
// 修改密码
function onSubmitPassword() {
  proxy.$refs['passwordFormRef'].validate(valid => {
    if (valid) {
      updatePasswordAPI(passwordForm)
    }
  })
}
function updatePasswordAPI(params) {
  if (isSubmit.value) return
  isSubmit.value = true
  editUserPwd(params).then(() => {
    isSubmit.value = false
    proxy.$modal.msgSuccess('密码修改成功')
    onClosePassword()
    emits('refresh')
  }).catch(() => {
    isSubmit.value = false
  })
}
function onClosePassword() {
  isPasswordShow.value = false
  resetPasswordForm()
}
// 重置密码表单
function resetPasswordForm() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  passwordForm.id = null
  isReadonly.value = true
  proxy.resetForm('passwordFormRef')
}
defineExpose({ open })
</script>
