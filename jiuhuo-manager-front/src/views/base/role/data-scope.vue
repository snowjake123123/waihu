<template>
  <div>
    <!-- 数据权限 -->
    <el-dialog
      v-model="dataShow"
      :append-to-body="true"
      class="jh-dialog"
      width="850px"
      :close-on-click-modal="false"
      @close="cancelData"
    >
      <template #header>
        <div class="title"><span></span>
          {{ type === 1 ? '自定义数据范围' : '例外权限' }}
          <el-tooltip placement="bottom-start">
            <el-icon class="question">
              <QuestionFilled />
            </el-icon>
            <template #content>
              <div class="tooltip">
                <span class="name">仅自己：</span>能查看自己的数据<br />
                <span class="name">全部：</span>能查看全公司所有用户的数据<br />
                <span class="name">分管员工及下属：</span>能查看自己分管的所有下级用户数据<br />
                <span class="name">直属员工及下属：</span>能查看自己直属的所有下级用户数据<br />
                <span class="name">直属及分管下属：</span>能查看自己所有下级用户数据<br />
                <span class="name">所在部门：</span>能查看所在部门的所有用户数据<br />
                <span class="name">所在部门及子部门：</span>能查看所在部门及其下级部门的所有用户数据<br />
                <span class="name">主管部门：</span>能查看自己作为部门负责人所在部门的所有用户数据<br />
                <span class="name">主管部门及子部门：</span>能查看自己作为部门负责人所在部门及其下级部门的所有用户数据<br />
                <span class="name">全部下属员工：</span>能查看自己分管的所有下级用户数据和自己直属的所有下级用户数据<br />和
                自己作为部门负责人所在部门及其下级部门的所有用户数据总和
              </div>
            </template>
          </el-tooltip>
        </div>
      </template>
      <div class="data">
        <div v-if="type === 2" class="except">
          <el-tag
            v-for="item in dataSelectList"
            :key="item.value"
            class="except-tag pointer"
            :type="dataScopeType === item.value ? '' : 'info'"
            @click="dataScopeTypeClick(item)"
          >{{ item.label }}</el-tag>
        </div>
      </div>
      <template v-if="!disabled" #footer>
        <span class="dialog-footer">
          <el-button @click="cancelData">取消</el-button>
          <el-button type="primary" @click="saveData">保存</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>
<script setup>
import { QuestionFilled } from '@element-plus/icons-vue'

const emits = defineEmits(['complete'])
const props = defineProps({
  disabled: {
    type: Boolean,
    default: false
  }
})
const { proxy } = getCurrentInstance()
const type = ref(-1) // 类型：1-全局数据权限 2-例外数据权限
// 数据权限
const dataShow = ref(false)
const dataScopeType = ref(-1)
const menuId = ref('')
const dataSelectList = [
  {
    label: '仅自己',
    value: 1,
  },
  {
    label: '全部',
    value: 0,
  },
  {
    label: '分管员工及下属',
    value: 2,
  },
  {
    label: '直属员工及下属',
    value: 3,
  },
  {
    label: '直属及分管下属',
    value: 8,
  },
  {
    label: '所在部门',
    value: 4,
  },
  {
    label: '所在部门及子部门',
    value: 5,
  },
  {
    label: '主管部门',
    value: 6,
  },
  {
    label: '主管部门及子部门',
    value: 7,
  },
  {
    label: '全部下属员工',
    value: 9,
  },
]

// 显示数据权限弹框
const showDataScope = (data) => {
  type.value = data.type
  if (data.scopeType !== undefined) {
    dataScopeType.value = data.scopeType
  }
  menuId.value = data.menuId || ''
  dataShow.value = true
}


// 隐藏数据权限弹框
const hideDataScope = () => {
  cancelData()
  dataScopeType.value = -1
}

// 例外数据权限切换
const dataScopeTypeClick = (item) => {
  if (props.disabled) {
    return
  }
  const { value } = item
  dataScopeType.value = value
}

// 取消数据授权
const cancelData = () => {
  dataShow.value = false
}

// 保存数据授权
const saveData = () => {
  if (type === 2 && dataScopeType.value === -1) {
    proxy.$modal.msgWarning('请选择例外权限！')
    return
  }
  emits('complete', {
    type: type.value,
    menuId: menuId.value,
    scopeType: dataScopeType.value,
  })
}

defineExpose({
  showDataScope,
  hideDataScope,
})
</script>
<style lang="scss" scoped>
.data {
  .btn-group {
    padding: 15px 0;
  }
  .text {
    padding: 15px 0;
    font-size: 14px;
  }
  .group {
    padding: 5px 0 20px 0;
    border-bottom: 1px solid var(--el-border-color-dark);
    .tag {
      margin: 0 10px 10px 0;
    }
  }
  .except {
    padding-bottom: 15px;
    .except-tag {
      min-width: 120px;
      margin: 0 15px 15px 0;
    }
  }
}
.question {
  margin-left: 6px;
  font-size: 12px;
  outline: none;
  line-height: 24px;
  height: 24px;
  margin-right: 8px;
  color: #666;
}
.search {
  padding: 0 0 10px 0;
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
</style>
