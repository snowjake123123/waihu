<template>
  <div class="login">
    <el-form ref="loginRef" :model="loginForm" :rules="loginRules" class="login-form">
      <h3 class="title">久火运营后台管理系统</h3>
      <el-form-item prop="username">
        <el-input
          v-model="loginForm.username"
          type="text"
          auto-complete="off"
          placeholder="账号"
        >
          <template #prefix><svg-icon icon-class="user" class="el-input__icon input-icon" /></template>
        </el-input>
      </el-form-item>
      <el-form-item prop="password">
        <el-input
          v-model="loginForm.password"
          type="password"
          auto-complete="off"
          placeholder="密码"
          show-password
          @keyup.enter="handleLogin"
        >
          <template #prefix><svg-icon icon-class="password" class="el-input__icon input-icon" /></template>
        </el-input>
      </el-form-item>
      <el-form-item style="width:100%;">
        <el-button
          :loading="loading"
          size="large"
          type="primary"
          style="width:100%;margin-top: 20px;"
          @click.prevent="handleLogin"
        >
          <span v-if="!loading">登 录</span>
          <span v-else>登 录 中...</span>
        </el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import useUserStore from '@/store/modules/user'
import { useRouter } from 'vue-router'
import { encrypt } from '@/utils/util'

const userStore = useUserStore()
const router = useRouter()
// const { proxy } = getCurrentInstance()

const loginForm = ref({
  username: '',
  password: '',
})

const loginRules = {
  username: [{ required: true, trigger: 'blur', message: '请输入您的账号' }],
  password: [{ required: true, trigger: 'blur', message: '请输入您的密码' }],
}
const loading = ref(false)
const redirect = ref(undefined)
const loginRef = ref()

function handleLogin() {
  loginRef.value.validate(valid => {
    if (valid) {
      loading.value = true
      const formData = new FormData()
      formData.append('username', loginForm.value.username)
      formData.append('password', encrypt(loginForm.value.password))
      userStore.login(formData).then(() => {
        router.push({ path: redirect.value || '/' })
      }).catch(() => { loading.value = false })
    }
  })
}
</script>

<style lang="scss" scoped>
.login {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100%;
  background-image: url("../assets/images/login-background.jpeg");
  background-size: cover;
}
.title {
  margin: 0px auto 30px auto;
  text-align: center;
  color: #707070;
}

.login-form {
  border-radius: 6px;
  background: #ffffff;
  width: 400px;
  padding: 25px 25px 5px 25px;
  .el-input {
    height: 32px;
    input {
      height: 32px;
    }
  }
  .input-icon {
    height: 31px;
    width: 14px;
    margin-left: 0px;
  }
}
</style>
