<template>
  <div class="wrap">
    <el-form
      ref="infoFormRef"
      v-loading="isLoading"
      :model="infoForm"
      :rules="rules"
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
                    <el-input v-model.trim="infoForm.userNo" placeholder="请输入" maxlength="20" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="中文姓名：" prop="nameCn">
                    <el-input v-model.trim="infoForm.nameCn" placeholder="请输入" maxlength="20" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="英文名：" prop="nameEn">
                    <el-input v-model="infoForm.nameEn" placeholder="请输入" maxlength="30" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="性别：" prop="sex">
                    <el-select v-model="infoForm.sex" clearable>
                      <el-option label="男" :value="0"></el-option>
                      <el-option label="女" :value="1"></el-option>
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="工作电话：" prop="phone">
                    <el-input v-model.trim="infoForm.phone" placeholder="请输入" maxlength="11" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="身份证号：" prop="idNumber">
                    <el-input v-model.trim="infoForm.idNumber" placeholder="请输入" maxlength="18" onkeyup="this.value=this.value.replace(/[^a-zA-Z0-9]/g,'')" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="联系邮箱：" prop="email">
                    <el-input v-model.trim="infoForm.email" placeholder="请输入" maxlength="50" />
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="出生日期：" prop="birthday">
                    <el-date-picker
                      v-model="infoForm.birthday"
                      type="date"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                      placeholder="选择日期"
                      :disabled-date="disabledDateFun"
                    >
                    </el-date-picker>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="入职时间：" prop="onBoardDate">
                    <el-date-picker
                      v-model="infoForm.onBoardDate"
                      type="date"
                      format="YYYY-MM-DD"
                      value-format="YYYY-MM-DD"
                      placeholder="选择日期"
                      :disabled-date="disabledDateFun"
                    >
                    </el-date-picker>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="用户角色：" prop="roleIds">
                    <el-select
                      v-model="infoForm.roleIds"
                      filterable
                      multiple
                      clearable
                      remote-show-suffix
                      placeholder="请选择"
                      suffix-icon="Search"
                      class="role-select"
                    >
                      <el-option
                        v-for="item in roleList"
                        :key="item.roleId"
                        :label="item.roleName"
                        :value="item.roleId"
                      >
                      </el-option>
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="启用状态：" prop="isEnabled">
                    <el-radio-group v-model="infoForm.isEnabled">
                      <el-radio :label="true">启用</el-radio>
                      <el-radio :label="false">禁用</el-radio>
                    </el-radio-group>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="创建人：" prop="createName">
                    <el-input v-model="infoForm.createName" disabled></el-input>
                  </el-form-item>
                </el-col>
                <el-col :lg="8" :md="12" :sm="24">
                  <el-form-item label="创建时间：" prop="createTime">
                    <el-input v-model="infoForm.createTime" disabled></el-input>
                  </el-form-item>
                </el-col>
              </el-row>
            </el-col>
            <el-col :lg="6" :sm="24">
              <el-form-item label="用户头像：" prop="userAvatarList">
                <ImageUpload
                  v-model="infoForm.userAvatarList"
                  :limit="1"
                  :is-show-tip="true"
                  :data="{
                    'objType': fileObjTypeEnum.USER_AVATAR.value,
                    'isRelated': false
                  }"
                  @set-file-id="setFileId"
                  @get-del-filed-id="getDelFiledId"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </div>
      </div>
    </el-form>
  </div>
</template>
<script setup name="SystemUserEdit">
import { useRoute } from 'vue-router'
import ImageUpload from '@/components/ImageUpload'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import { getCreateUserAndTime, handleMenuDisable } from '@/utils/util'
import { validEmail } from '@/utils/validate'
import { insertUserApi, updateUserApi, queryUserDetailApi } from '@/api/system/user'
import { queryAllRoleListApi } from '@/api/system/role'
import useUserStore from '@/store/modules/user'

const handleFile = new FileHandle()
const { proxy } = getCurrentInstance()
const route = useRoute()
const userId = route.params.userId || '0'
const userStore = useUserStore()
const isLoading = ref(false)
const infoForm = ref({
  roleIds: [],
  userAvatarList: [],
})
const infoFormRef = ref()
const rules = {
  userNo: [{ required: true, trigger: 'blur', message: '请输入工号' }],
  nameCn: [{ required: true, trigger: 'blur', message: '请输入姓名' }],
  phone: [{
    required: true,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      const reg = /^1[3-9]\d{9}$/
      if (!value) {
        callback(new Error('请输入工作电话'))
      } else if (!reg.test(value)) {
        callback(new Error('请输入正确的工作电话'))
      } else {
        callback()
      }
    }
  }],
  email: [{
    required: true,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      if (!value) {
        callback(new Error('请输入邮箱'))
      } else if (!validEmail(value)) {
        callback(new Error('请输入正确的邮箱'))
      } else {
        callback()
      }
    }
  }],
  roleIds: [{ required: true, trigger: 'change', message: '请选择角色' }],
  // sex: [{ required: true, trigger: 'change', message: '请选择性别' }],
  idNumber: [{
    required: false,
    trigger: 'blur',
    validator: (rule, value, callback) => {
      const reg = /(^\d{15}$)|(^\d{18}$)|(^\d{17}(\d|X|x)$)/
      if (value && !reg.test(value)) {
        callback(new Error('身份证输入不合法'))
      } else {
        callback()
      }
    }
  }],
  isEnabled: [{ required: true, message: '请选择启用状态', trigger: 'change' }],
}
const actionMenu = ref([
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
const roleList = ref([])

onMounted(() => {
  handleMenuDisable(actionMenu.value, [1], true)
  if (userId !== '0') {
    // 查询详情
    getUserDetail()
  } else {
    infoForm.value.isEnabled = true
    infoForm.value.createName = getCreateUserAndTime().createName
    infoForm.value.createTime = getCreateUserAndTime().createTime
  }
  getAllRoles()
})
// 操作栏事件
const menuClick = (item) => {
  const { id } = item
  if (id === 1) { // 保存
    if (userId !== '0') {
      updateUser()
    } else {
      addUser()
    }
  } else if (id === 2) { // 修改
    if (userId !== '0') {
      updateUser()
    } else {
      addUser()
    }
  }
}

// 查询全部角色
const getAllRoles = () => {
  queryAllRoleListApi({}).then((res) => {
    roleList.value = res.data
  })
}

// 查询用户详情
const getUserDetail = () => {
  queryUserDetailApi(userId).then((res) => {
    const { data } = res
    infoForm.value = data
    const roleList = data.roleList || []
    infoForm.value.roleIds = roleList.map(i => i.roleId)
    const list = data.fileResp ? [data.fileResp] : []
    infoForm.value.userAvatarList = handleFile.setFileData(list, fileObjTypeEnum.USER_AVATAR.value, 'objType', 1)
  })
}

// 获取新增的id
function setFileId(id, path, file) {
  handleFile.setAddFile([file])
}
// 获取删除的id
function getDelFiledId(id, file) {
  handleFile.delFile([file])
}

// 限制为今天之前的日期
function disabledDateFun(time) {
  return time.getTime() > Date.now() - 8.64e6
}

// 新增用户
const addUser = () => {
  infoFormRef.value.validate((valid) => {
    if (valid) {
      infoForm.value.fileReq = [
        handleFile.getFileData({ isRelated: true, objId: userId, objType: fileObjTypeEnum.USER_AVATAR.value }),
      ]
      isLoading.value = true
      insertUserApi(infoForm.value).then(() => {
        isLoading.value = false
        proxy.$message.success('新增成功')
        proxy.$tab.closeCurrentPage(route)
      }).catch(() => {
        isLoading.value = false
      })
    }
  })
}

// 修改用户
const updateUser = () => {
  infoFormRef.value.validate((valid) => {
    if (valid) {
      const d = {
        userNo: infoForm.value.userNo,
        sex: infoForm.value.sex,
        nameCn: infoForm.value.nameCn,
        nameEn: infoForm.value.nameEn,
        phone: infoForm.value.phone,
        email: infoForm.value.email,
        idNumber: infoForm.value.idNumber,
        isEnabled: infoForm.value.isEnabled,
        roleIds: infoForm.value.roleIds,
        onBoardDate: infoForm.value.onBoardDate,
        birthday: infoForm.value.birthday,
        fileReq: [
          handleFile.getFileData({ isRelated: true, objId: userId, objType: fileObjTypeEnum.USER_AVATAR.value }),
        ]
      }
      isLoading.value = true
      updateUserApi(d, userId).then(() => {
        isLoading.value = false
        proxy.$message.success('修改成功')
        proxy.$tab.closeCurrentPage(route)
        if (userStore.userId === userId) {
          userStore.getInfo()
        }
      }).catch(() => {
        isLoading.value = false
      })
    }
  })
}

</script>
<style lang="scss" scoped>
.wrap {
  background-color: #fff;
  flex: 1;
  .role-select {
    :deep(.el-input) {
      .el-select__caret.is-reverse {
        transform: none;
      }
    }
  }
}
</style>
