<template>
  <div class="wrap">
    <!-- 修改密码 -->
    <el-dialog
      v-model="changeShow"
      class="jh-dialog"
      width="40%"
      append-to-body
      destroy-on-close
      :close-on-click-modal="false"
    >
      <template #header>
        <div class="title"><span></span>用户信息</div>
      </template>
      <el-form
        ref="infoFormRef"
        v-loading="isSubmit"
        :model="infoForm"
        :rules="rules"
        label-width="100px"
        class="gw-form C404041"
      >
        <el-row :gutter="30">
          <el-col :span="12">
            <el-form-item label="员工工号：" prop="userNo">
              <el-input v-model="infoForm.userNo" placeholder="请输入" maxlength="20" onkeyup="this.value=this.value.replace(/[^a-zA-Z0-9]/g,'')" />
            </el-form-item>
            <el-form-item label="中文姓名：" prop="nameCn">
              <el-input v-model="infoForm.nameCn" placeholder="请输入" maxlength="20" />
            </el-form-item>
            <el-form-item label="英文名：" prop="nameEn">
              <el-input v-model="infoForm.nameEn" placeholder="请输入" maxlength="30" onkeyup="value=value.replace(/[\u4e00-\u9fa5]/g,'')" />
            </el-form-item>
            <el-form-item label="性别：" prop="sex">
              <el-select v-model="infoForm.sex" clearable>
                <el-option label="男" :value="0"></el-option>
                <el-option label="女" :value="1"></el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="用户头像：" prop="userAvatarList">
              <ImageUpload
                v-model="infoForm.userAvatarList"
                :limit="1"
                :is-show-tip="true"
                :data="{
                  'objType': fileObjTypeEnum.USER_AVATAR.value,
                  'isRelated': false
                }"
                @setFileId="setFileId"
                @getDelFiledId="getDelFiledId"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="30">
          <el-col :span="12">
            <el-form-item label="工作电话：" prop="phone">
              <el-input v-model="infoForm.phone" placeholder="请输入" onkeyup="value=value.replace(/[^0-9]/g,'')" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="身份证号：" prop="idNumber">
              <el-input v-model="infoForm.idNumber" placeholder="请输入" maxlength="18" onkeyup="this.value=this.value.replace(/[^a-zA-Z0-9]/g,'')" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系邮箱：" prop="email">
              <el-input v-model="infoForm.email" placeholder="请输入" maxlength="50" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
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
          <el-col :span="12">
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
          <el-col :span="12">
            <el-form-item label="用户角色：" prop="roleIds">
              <el-select
                v-model="infoForm.roleIds"
                filterable
                multiple
                clearable
                disabled
                remote-show-suffix
                placeholder="请选择"
                suffix-icon="Search"
                style="transform: none;"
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
          <el-col :span="12">
            <el-form-item label="启用状态：" prop="isEnabled">
              <el-radio-group v-model="infoForm.isEnabled" disabled>
                <el-radio :label="true">启用</el-radio>
                <el-radio :label="false">禁用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建人：" prop="createName">
              <el-input v-model="infoForm.createName" disabled></el-input>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="创建时间：" prop="createTime">
              <el-input v-model="infoForm.createTime" disabled></el-input>
            </el-form-item>
          </el-col>
        </el-row>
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
import ImageUpload from '@/components/ImageUpload'
import { FileHandle } from '@/utils/fileHandle'
import { fileObjTypeEnum } from '@/utils/fileObjTypeEnum'
import { validEmail } from '@/utils/validate'
import { updateUserApi, queryUserDetailApi } from '@/api/system/user'
import { queryAllRoleListApi } from '@/api/system/role'

const emits = defineEmits(['refresh'])
let handleFile = null
const { proxy } = getCurrentInstance()
const changeShow = ref(false)
const userId = ref('')
const isSubmit = ref(false)
const infoForm = ref({
  roleIds: [],
  userAvatarList: [],
})
const infoFormRef = ref()
const rules = {
  userNo: [{ required: true, trigger: 'blur', message: '请输入工号' }],
  nameCn: [{ required: true, trigger: 'blur', message: '请输入姓名' }],
  phone: [{ required: true, message: '请输入工作电话', trigger: 'blur' }],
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
  // roleIds: [{ required: true, trigger: 'change', message: '请选择角色' }],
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
const roleList = ref([])

onMounted(() => {})

// 打开弹窗
const open = (id = '') => {
  if (!id) {
    return
  }
  handleFile = new FileHandle()
  changeShow.value = true
  userId.value = id
  getUserDetail()
  getAllRoles()
}

// 查询全部角色
const getAllRoles = () => {
  queryAllRoleListApi({}).then((res) => {
    roleList.value = res.data
  })
}

// 查询用户详情
const getUserDetail = () => {
  queryUserDetailApi(userId.value).then((res) => {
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

// 取消
const onClosePassword = () => {
  infoFormRef.value.resetFields()
  changeShow.value = false
  infoForm.value.userAvatarList = []
  handleFile = null
}

// 提交信息
const onSubmitPassword = () => {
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
          handleFile.getFileData({ isRelated: true, objId: userId.value, objType: fileObjTypeEnum.USER_AVATAR.value }),
        ]
      }
      isSubmit.value = true
      updateUserApi(d, userId.value).then(() => {
        isSubmit.value = false
        proxy.$message.success('修改成功')
        onClosePassword()
        emits('refresh')
      }).catch(() => {
        isSubmit.value = false
      })
    }
  })
}

defineExpose({ open })
</script>
<style lang="scss" scoped>
.wrap {
  background-color: #fff;
  flex: 1;
}
</style>
