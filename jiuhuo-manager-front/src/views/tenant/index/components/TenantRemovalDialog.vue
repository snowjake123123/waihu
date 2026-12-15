<template>
  <el-dialog v-model="visible" title="删除租户进度" width="620px"
    :close-on-click-modal="false" :close-on-press-escape="false" @closed="stopPolling">
    <p class="removal-detail">当前租户：{{ tenantName }}</p>
    <p>租户主记录标记为已删除。清理前撤销该租户全部登录会话，清理及资源回收期间禁止登录。</p>
    <el-progress :percentage="progress.percentage" :status="progressStatus" />
    <p>{{ stageText }}</p>
    <el-alert v-if="progress.status === 'WAITING_LOGIN'" type="info" :closable="false"
      title="租户登录已禁用，正在撤销 PC、App 及切换身份的登录会话，完成后自动继续清理。" />
    <el-alert v-if="progress.status === 'WAITING_RESOURCES'" type="info" :closable="false"
      title="数据库记录已清理，正在等待文件、缓存和消息等资源实际回收。全部校验完成后进度才会到 100%。" />
    <el-alert v-if="progress.status === 'WAITING_STORAGE'" type="info" :closable="false"
      title="业务清理已完成，正在等待数据库存储、副本及历史备份实际回收，完成后进度才会到 100%。" />
    <p v-if="pendingText">尚未完成：{{ pendingText }}</p>
    <el-alert v-if="error" :title="error" type="warning" :closable="false" />
    <el-alert v-if="progress.status === 'FAILED'" type="error" :closable="false"
      title="任务失败，租户仍保持禁用。排除原因后可继续原任务。" />
    <p v-if="progress.message" class="removal-detail">{{ progress.message }}</p>
    <template #footer>
      <span class="removal-note">关闭窗口不会取消后台任务</span>
      <el-button @click="visible = false">关闭</el-button>
      <el-button v-if="error" :disabled="submitting" @click="resumePolling">重新查询</el-button>
      <el-button v-if="progress.status === 'FAILED'" type="primary" :loading="submitting" @click="retry">继续清理</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, onMounted, onBeforeUnmount, onActivated, onDeactivated } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { startTenantRemoval, getTenantRemovalStatus, retryTenantRemoval } from '@/api/tenant/tenant'

const emit = defineEmits(['changed'])
const visible = ref(false)
const submitting = ref(false)
const error = ref('')
const tenantName = ref('')
const progress = ref({ taskId: null, tenantId: null, status: '', stage: '', percentage: 0, message: '' })
const storageKey = 'tenant-removal-task'
let timer
let generation = 0

const progressStatus = computed(() => progress.value.status === 'SUCCEEDED' ? 'success'
  : progress.value.status === 'FAILED' ? 'exception' : undefined)
const stageText = computed(() => ({
  SUBMITTING: '正在提交清理任务', PREPARING: '正在检查各服务清理规则', LOGIN_REVOKING: '正在撤销租户登录会话',
  SNAPSHOTTING: '正在记录待清理数据范围', NOT_FOUND: '当前租户没有清理任务',
  DELETING: '正在删除业务数据', VERIFYING: '正在校验残留数据', RESOURCES: '外部资源回收中',
  FINALIZING: '正在复核并销毁临时清单', STORAGE: '等待数据库及备份最终回收',
  DONE: '全部数据及外部资源已清理完成'
}[progress.value.stage] || '正在查询清理进度'))
const pendingText = computed(() => (progress.value.pendingResources || []).map(type => ({
  LOGIN_SESSIONS: '撤销租户登录会话', DATABASE: '数据库存储及副本', FILES: '文件', CACHE: '缓存', INDEX: '搜索索引',
  SESSIONS: '会话', MQ: '消息', BACKUP: '备份', MANAGER: '管理平台副本'
}[type] || type)).join('、'))

const stopPolling = () => {
  generation++
  clearTimeout(timer)
}

const remember = () => sessionStorage.setItem(storageKey,
  JSON.stringify({ tenantId: progress.value.tenantId, taskId: progress.value.taskId, tenantName: tenantName.value }))

// 上次请求完成后才轮询下一次；关闭、切页及任务切换后忽略迟到响应。
// https://vuejs.org/api/composition-api-lifecycle.html#onunmounted
const poll = async (run) => {
  if (run !== generation || !visible.value) return
  try {
    const response = await getTenantRemovalStatus({ tenantId: progress.value.tenantId, taskId: progress.value.taskId })
    if (run !== generation || !visible.value) return
    progress.value = response.data
    tenantName.value = response.data.tenantName
    error.value = ''
    if (progress.value.status === 'NOT_FOUND') {
      sessionStorage.removeItem(storageKey)
      return
    }
    remember()
    if (progress.value.status === 'SUCCEEDED') {
      sessionStorage.removeItem(storageKey)
      emit('changed')
      return
    }
    if (progress.value.status === 'FAILED') return
    timer = setTimeout(() => poll(run),
      ['WAITING_LOGIN', 'WAITING_RESOURCES', 'WAITING_STORAGE'].includes(progress.value.status) ? 10000 : 2000)
  } catch (exception) {
    if (run === generation && visible.value) {
      error.value = '暂时无法获取进度，后台任务会继续执行，请重新查询。'
    }
  }
}

const resumePolling = () => {
  stopPolling()
  visible.value = true
  error.value = ''
  poll(generation)
}

const retry = async () => {
  submitting.value = true
  stopPolling()
  const run = generation
  try {
    const response = await retryTenantRemoval({ taskId: progress.value.taskId, tenantId: progress.value.tenantId })
    if (run !== generation || !visible.value) return
    progress.value = response.data
    resumePolling()
  } catch (exception) {
    if (run === generation && visible.value) error.value = '继续清理请求尚未确认，请重新查询任务状态。'
  } finally {
    submitting.value = false
  }
}

const open = async (row, submit = false) => {
  if (submitting.value) return
  if (!submit && row.deleteFlag != null && Number(row.deleteFlag) !== 1) {
    ElMessage.warning('该租户尚未删除，无法查看删除进度')
    return
  }
  if (submit) {
    try {
      await ElMessageBox.prompt(
        `租户主记录将标记为已删除，按规则物理清理租户专属业务数据，白名单表保留，共享附件只删除关联。该租户的在线会话会失效并禁止登录，此操作不可恢复。请输入租户简称「${row.tenantName}」确认：`,
        '删除租户确认',
        { type: 'error', confirmButtonText: '确认删除', cancelButtonText: '取消', closeOnClickModal: false,
          inputValidator: value => value === row.tenantName || '租户简称不一致' })
    } catch (exception) {
      return
    }
  }
  stopPolling()
  error.value = ''
  progress.value = { taskId: null, tenantId: row.tenantId, status: '', stage: '', percentage: 0, message: '' }
  tenantName.value = row.tenantName || ''
  if (!submit) {
    // 刷新恢复和旧缓存也必须先由后端确认租户已删除，再打开弹窗。
    submitting.value = true
    const run = generation
    try {
      const response = await getTenantRemovalStatus({ tenantId: row.tenantId, taskId: row.taskId })
      if (run !== generation) return
      progress.value = response.data
      tenantName.value = response.data.tenantName
      resumePolling()
    } catch (exception) {
      if (run === generation) sessionStorage.removeItem(storageKey)
    } finally {
      submitting.value = false
    }
    return
  }
  visible.value = true
  progress.value.stage = 'SUBMITTING'
  remember()
  submitting.value = true
  const run = generation
  try {
    const response = await startTenantRemoval({ tenantId: row.tenantId })
    emit('changed')
    if (run !== generation) return
    progress.value = response.data
    tenantName.value = response.data.tenantName
    remember()
    if (visible.value) resumePolling()
  } catch (exception) {
    if (run === generation) error.value = '提交结果尚未确认，请查询任务状态，避免重复操作。'
  } finally {
    submitting.value = false
  }
}

// keep-alive 初次挂载也触发 activated，仅从 mounted 恢复一次保存的任务。
let suspended = false
onMounted(() => {
  try {
    const saved = JSON.parse(sessionStorage.getItem(storageKey) || 'null')
    if (saved?.tenantId) open(saved)
  } catch (exception) {
    sessionStorage.removeItem(storageKey)
  }
})
onBeforeUnmount(stopPolling)
onDeactivated(() => { suspended = true; stopPolling() })
onActivated(() => {
  if (!suspended) return
  suspended = false
  if (visible.value && progress.value.tenantId && !submitting.value) resumePolling()
})
defineExpose({ open })
</script>

<style scoped>
.removal-detail { white-space: pre-wrap; overflow-wrap: anywhere; }
.removal-note { margin-right: 16px; color: var(--el-text-color-secondary); }
</style>
