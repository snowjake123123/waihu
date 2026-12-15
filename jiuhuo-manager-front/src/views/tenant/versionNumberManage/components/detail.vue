<!--
 * @Author: wenlong.ma
 * @Date: 2024-09-25 10:26:36
 * @LastEditors: wenlong.ma
 * @LastEditTime: 2024-10-11 09:34:49
 * @Description: If you have any questions or need further information, please contact our official representative Zhang Gai.
 * @FilePath: \jiuhuo-manager-front\src\views\tenant\versionNumberManage\components\detail.vue
-->
<template>
  <div>
    <el-dialog v-model="versionShow" class="jh-dialog" :close-on-click-modal="false" :before-close="onClosePopup" width="30%">
      <template #header>
        <div v-if="versionState === 1" class="version-title"><span></span>ERP更新内容</div>
        <div v-if="versionState === 2" class="version-title"><span></span>APP更新内容</div>
      </template>
      <el-form ref="versionFormRef" class="version-form" :model="versionForm" label-width="60px" label-suffix="：" disabled>
        <template v-if="versionState === 1">
          <el-row>
            <el-col :span="24">
              <el-form-item label="新增">
                <el-input
                  v-model="versionForm.erpContentAdd"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="优化">
                <el-input
                  v-model="versionForm.erpContentUpdate"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="修复">
                <el-input
                  v-model="versionForm.erpContentFix"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </template>
        <template v-if="versionState === 2">
          <el-row>
            <el-col :span="24">
              <el-form-item label="新增">
                <el-input
                  v-model="versionForm.appContentAdd"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="优化">
                <el-input
                  v-model="versionForm.appContentUpdate"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
            <el-col :span="24">
              <el-form-item label="修复">
                <el-input
                  v-model="versionForm.appContentFix"
                  :autosize="{ minRows: minRowsNum, maxRows: maxRowsNum }"
                  show-word-limit
                  type="textarea"
                  resize="none"
                />
              </el-form-item>
            </el-col>
          </el-row>
        </template>
      </el-form>
    </el-dialog>
  </div>
</template>

<script setup>
import { getVersionNumberDetailApi } from '@/api/tenant/versionNumberManage'

const versionShow = ref(false)
const versionForm = ref({})
const versionState = ref(null)
const minRowsNum = 2
const maxRowsNum = 10
const isShow = (id, state) => {
  versionState.value = state
  getVersionNumberDetailApi(id).then(res => {
    versionForm.value = res.data
    versionShow.value = true
  })
}
const onClosePopup = () => {
  versionShow.value = false
  versionForm.value = {}
  versionState.value = null
}

defineExpose({ isShow })
</script>

<style lang="scss" scoped>
.version-title {
  font-size: 14px;
  color: #333;
  font-weight: 600;
  display: flex;
  align-items: center;
  span {
    display: block;
    width: 3px;
    height: 16px;
    float: left;
    background: #3481E3;
    margin-right: 10px
  }
}
.version-form {
  padding: 0 15px;
}
</style>
