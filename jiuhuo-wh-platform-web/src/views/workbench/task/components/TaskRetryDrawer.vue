<template>
  <el-drawer :model-value="modelValue" title="重试设置" size="520px" @update:model-value="v => $emit('update:modelValue', v)" @open="load">
    <div class="retry-drawer">
      <div class="task-tip">
        <b>{{ task && task.taskName }}</b>
        <span>未接通名单按「间隔」到点后自动回到待拨；也可在此立即手动重试</span>
      </div>

      <div class="section-title">重试策略</div>
      <el-form label-width="110px" size="default">
        <el-form-item label="最大重试次数">
          <el-input-number v-model="policy.retryMax" :min="0" :max="10" controls-position="right" style="width: 160px" />
          <span class="field-tip inline">0 = 不自动重试</span>
        </el-form-item>
        <el-form-item label="重试间隔">
          <el-input-number v-model="policy.intervalMinutes" :min="0" :max="1440" controls-position="right" style="width: 160px" />
          <span class="field-tip inline">分钟</span>
        </el-form-item>
        <el-form-item label="失败范围">
          <el-checkbox v-model="policy.onlyUnreached">仅对「未接通」重试</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="savingPolicy" @click="savePolicy">保存策略</el-button>
        </el-form-item>
      </el-form>

      <div class="section-title">立即手动重试</div>
      <el-form label-width="110px" size="default">
        <el-form-item label="重试范围">
          <el-radio-group v-model="manual.scope">
            <el-radio label="FILTER">按失败码筛选</el-radio>
            <el-radio label="ALL">全部未接通</el-radio>
            <el-radio label="IDS">指定名单 ID</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="manual.scope === 'FILTER'" label="失败码">
          <el-checkbox-group v-model="manual.failCodes">
            <el-checkbox label="NO_ANSWER">无应答</el-checkbox>
            <el-checkbox label="BUSY">占线</el-checkbox>
            <el-checkbox label="INVALID">空号</el-checkbox>
            <el-checkbox label="REJECT">拒接</el-checkbox>
            <el-checkbox label="LINE_ERROR">线路异常</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        <el-form-item v-if="manual.scope === 'IDS'" label="名单 ID">
          <el-input v-model="manual.customerIds" type="textarea" :rows="2" placeholder="多个 ID 用逗号分隔" />
        </el-form-item>
        <el-form-item label="覆盖次数">
          <el-checkbox v-model="manual.resetAttempt">重置已尝试次数（生成新的重试轮次）</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button type="warning" :loading="retrying" @click="doRetry">立即重试</el-button>
          <span v-if="unreached !== null" class="field-tip inline">当前未接通 {{ unreached }} 条</span>
        </el-form-item>
      </el-form>
    </div>
  </el-drawer>
</template>

<script>
import { getWhTaskProgressAPI, retryWhTaskAPI, updateWhTaskRetryPolicyAPI } from '@/api/wh/task'

export default {
  name: 'TaskRetryDrawer',
  props: {
    modelValue: { type: Boolean, default: false },
    task: { type: Object, default: null }
  },
  data() {
    return {
      policy: { retryMax: 0, intervalMinutes: 30, onlyUnreached: true },
      manual: { scope: 'FILTER', failCodes: ['NO_ANSWER', 'BUSY'], customerIds: '', resetAttempt: false },
      savingPolicy: false,
      retrying: false,
      unreached: null
    }
  },
  watch: {
    modelValue(v) { if (v) this.load() }
  },
  methods: {
    async load() {
      const t = this.task || {}
      this.policy = {
        retryMax: t.retryMax || 0,
        intervalMinutes: Math.round((t.retryIntervalSec || 1800) / 60),
        onlyUnreached: t.retryOnlyUnreached !== 0
      }
      this.unreached = null
      try {
        const r = await getWhTaskProgressAPI(t.id)
        if (r.code === 200) this.unreached = (r.data || {}).unreached || 0
      } catch (e) {
        this.unreached = null
      }
    },
    async savePolicy() {
      this.savingPolicy = true
      try {
        const r = await updateWhTaskRetryPolicyAPI(this.task.id, {
          retryMax: this.policy.retryMax,
          retryIntervalSec: this.policy.intervalMinutes * 60,
          retryOnlyUnreached: this.policy.onlyUnreached ? 1 : 0
        })
        if (r.code === 200) {
          this.$message.success('重试策略已保存')
          this.$emit('success')
        }
      } finally {
        this.savingPolicy = false
      }
    },
    async doRetry() {
      const body = {
        scope: this.manual.scope,
        failCodes: this.manual.scope === 'FILTER' ? this.manual.failCodes : [],
        customerIds: this.manual.scope === 'IDS'
          ? this.manual.customerIds.split(',').map(s => s.trim()).filter(Boolean)
          : [],
        maxRetry: this.policy.retryMax || undefined,
        resetAttempt: this.manual.resetAttempt
      }
      if (body.scope === 'IDS' && !body.customerIds.length) {
        this.$message.warning('请填写名单 ID')
        return
      }
      this.retrying = true
      try {
        const r = await retryWhTaskAPI(this.task.id, body)
        if (r.code === 200) {
          const d = r.data || {}
          this.$message.success(`已重新入队 ${d.requeued || 0} 条，跳过 ${d.skipped || 0} 条`)
          this.$emit('success')
        }
      } finally {
        this.retrying = false
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.retry-drawer { display: flex; flex-direction: column; gap: 12px; }
.task-tip { display: flex; flex-direction: column; gap: 4px; padding: 10px 12px; background: #f8fafc; border-radius: 8px; color: #667085; font-size: 12px; b { color: #1f2937; font-size: 14px; } }
.section-title { font-size: 13px; font-weight: 600; color: #344054; margin-top: 4px; }
.field-tip { color: #98a2b3; font-size: 12px; }
.field-tip.inline { margin-left: 10px; }
</style>
