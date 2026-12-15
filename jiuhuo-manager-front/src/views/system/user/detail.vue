<template>
  <div class="wrap">
    <el-form
      ref="infoFormRef"
      v-loading="isLoading"
      :model="infoForm"
      label-width="100px"
      class="gw-form C404041"
    >
      <div>
        <!-- 操作按钮 -->
        <ActionMenu :data="actionMenu" class="action_menu_sticky" @action-click="menuClick" />
        <!-- 基本信息 -->
        <div class="basic-info">
          <div class="gw-form-title-info C404041">
            <span class="B3481E3"></span>
            基本信息
          </div>
          <el-row :gutter="70">
            <el-col :lg="18" :sm="24">
              <el-row :gutter="50">
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="员工工号：" prop="userNo">
                    <span class="detail_text">{{ infoForm.userNo }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="中文姓名：" prop="nameCn">
                    <span class="detail_text">{{ infoForm.nameCn }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="英文名：" prop="nameEn">
                    <span class="detail_text">{{ infoForm.nameEn }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="性别：" prop="sex">
                    <span class="detail_text">{{ ['男', '女'][infoForm.sex] }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="工作电话：" prop="phone">
                    <span class="detail_text">{{ infoForm.phone }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="身份证号：" prop="idDesensitization">
                    <span class="detail_text">{{ infoForm.idDesensitization }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="联系邮箱：" prop="email">
                    <span class="detail_text">{{ infoForm.email }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="出生日期：" prop="birthday">
                    <span class="detail_text">{{ infoForm.birthday }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="入职时间：" prop="onBoardDate">
                    <span class="detail_text">{{ infoForm.onBoardDate }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="用户角色：" prop="roleNames">
                    <span class="detail_text">{{ infoForm.roleNames }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="启用状态：" prop="isEnabled">
                    <span class="detail_text">{{ infoForm.isEnabled ? '启用' : '禁用' }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="创建人：" prop="createName">
                    <span class="detail_text">{{ infoForm.createName }}</span>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="创建时间：" prop="createTime">
                    <span class="detail_text">{{ infoForm.createTime }}</span>
                  </el-form-item>
                </el-col>
              </el-row>
            </el-col>
            <el-col :lg="6" :sm="24">
              <el-form-item label="用户头像：" prop="userAvatar">
                <ImageUpload
                  v-if="infoForm.userAvatarList.length > 0"
                  v-model="infoForm.userAvatarList"
                  :limit="1"
                  :is-show-tip="true"
                  :disabled-upload="true"
                  :data="{
                    'objType': fileObjTypeEnum.USER_AVATAR.value,
                    'isRelated': false
                  }"
                />
                <DefaultGraph v-else style="width: 148px;height: 148px" />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </div>
    </el-form>
    <!-- 重置密码 -->
    <ResetPwd ref="resetPwdRef" @refresh="resetSuccess" />
  </div>
</template>
<script setup name="SystemUserDetail">
import { useRoute, useRouter } from 'vue-router'
import ImageUpload from '@/components/ImageUpload'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import {
  deleteUserApi,
  batchEnableDisableApi,
  queryUserDetailApi,
} from '@/api/system/user'
import DefaultGraph from '@/components/DefaultGraph'
import { handleMenuDisable } from '@/utils/util'
import ResetPwd from './components/reset-pwd'

const handleFile = new FileHandle()
const { proxy } = getCurrentInstance()
const route = useRoute()
const router = useRouter()
const userId = route.params.userId || '0'
const isLoading = ref(false)
const infoForm = ref({
  userAvatarList: [],
})
const infoFormRef = ref()
const actionMenu = ref([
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
  {
    id: 4,
    name: '操作',
    children: [
      {
        id: 40,
        name: '启用',
      },
      {
        id: 41,
        name: '禁用',
      },
      {
        id: 42,
        name: '重置密码',
      },
    ]
  }
])
const resetPwdRef = ref()

onMounted(() => {
  if (userId !== '0') {
    handleMenuDisable(actionMenu.value, [1])
    // 查询详情
    getUserDetail()
  }
})
// 操作栏事件
const menuClick = (item) => {
  const { id } = item
  if (id === 2) { // 修改
    proxy.$tab.closePage(route)
    router.replace({ name: 'SystemUserEdit', params: { userId }})
  } else if (id === 3) { // 删除
    proxy.$modal.confirm('确定要删除这个用户？').then(() => {
      deleteUserApi([userId]).then(() => {
        proxy.$modal.msgSuccess('删除成功！')
        proxy.$tab.closeCurrentPage(route)
      }).catch(() => { })
    }).catch(() => { })
  } else if (id === 40) {
    batchEnableOrDisable(true)
  } else if (id === 41) {
    batchEnableOrDisable(false)
  } else if (id === 42) { // 重置密码
    resetPwdRef.value.open({ ids: [userId] })
  }
}

// 启用禁用用户
const batchEnableOrDisable = (isEnabled = false) => {
  const msg = isEnabled ? '启用' : '禁用'
  proxy.$modal.confirm(`确定${msg}这个用户？`).then(() => {
    const d = {
      idList: [userId],
      isEnabled,
    }
    batchEnableDisableApi(d).then(() => {
      proxy.$modal.msgSuccess(`${msg}成功!`)
      proxy.$tab.closeCurrentPage(route)
    })
  }).catch(() => { })
}

// 查询用户详情
const getUserDetail = () => {
  queryUserDetailApi(userId).then((res) => {
    const { data } = res
    infoForm.value = data
    const roleList = data.roleList || []
    infoForm.value.roleNames = roleList.map(i => i.roleName).join(',')
    const list = data.fileResp ? [data.fileResp] : []
    infoForm.value.userAvatarList = handleFile.setFileData(list, fileObjTypeEnum.USER_AVATAR.value, 'objType', 1)
  })
}

// 重置密码
const resetSuccess = () => {
  proxy.$tab.closeCurrentPage(route)
}
</script>
<style lang="scss" scoped>
.wrap {
  background-color: #fff;
  flex: 1;
}
</style>
