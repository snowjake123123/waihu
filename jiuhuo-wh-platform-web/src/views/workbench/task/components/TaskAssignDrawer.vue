<template>
  <el-drawer :model-value="modelValue" title="分配名单" size="520px" @update:model-value="v => $emit('update:modelValue', v)" @open="load">
    <div class="assign-drawer">
      <div class="task-tip">
        <b>{{ task && task.taskName }}</b>
        <span>分配只影响「待拨」名单；已拨完的名单不会回退</span>
      </div>

      <el-form label-width="96px" size="default">
        <el-form-item label="分配模式">
          <el-radio-group v-model="form.mode">
            <el-radio label="AUTO">自动分配</el-radio>
            <el-radio label="MANUAL">手工指定</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="分配策略">
          <el-select v-model="form.strategy" style="width: 100%">
            <el-option label="按负载（默认，未完成名单少者优先）" value="LOAD_BALANCE" />
            <el-option label="轮询发牌" value="ROUND_ROBIN" />
            <el-option label="技能组匹配" value="SKILL" />
          </el-select>
          <div v-if="form.strategy === 'SKILL'" class="field-tip">任务未设置技能组时自动回退「按负载」</div>
        </el-form-item>
        <el-form-item label="候选坐席">
          <el-select v-model="form.userIds" multiple filterable collapse-tags placeholder="不选则使用全部启用坐席" style="width: 100%">
            <el-option v-for="u in seatOptions" :key="u.userId" :label="u.userName + (u.deptName ? '（' + u.deptName + '）' : '')" :value="u.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="分配条数">
          <el-input-number v-model="form.batchSize" :min="0" :max="20000" controls-position="right" style="width: 180px" />
          <span class="field-tip inline">0 = 按当前可分配名单全部分配</span>
        </el-form-item>
        <el-form-item label="分配范围">
          <el-checkbox v-model="form.overwriteAssigned">覆盖已分配但未拨打的名单</el-checkbox>
        </el-form-item>
      </el-form>

      <div class="drawer-actions">
        <el-button :loading="previewing" @click="handlePreview">预览分配</el-button>
        <el-button type="primary" :loading="submitting" :disabled="!preview" @click="handleAssign">确认分配</el-button>
      </div>

      <template v-if="preview">
        <div class="preview-summary">
          本次预计分配 <b>{{ preview.assigned || 0 }}</b> 条，剩余未分配 <b>{{ preview.unassignedRemain || 0 }}</b> 条
        </div>
        <el-table :data="preview.detail || []" size="small" border>
          <el-table-column prop="userName" label="坐席" min-width="120" />
          <el-table-column prop="count" label="分得条数" width="100" align="right" />
        </el-table>
      </template>

      <div class="reset-row">
        <el-button type="text" @click="handleReset">回收本任务未拨打名单</el-button>
        <span class="field-tip">回收后名单回到公共池，可重新分配</span>
      </div>
    </div>
  </el-drawer>
</template>

<script>
import { assignWhTaskAPI, previewWhTaskAssignAPI, resetWhTaskAssignAPI } from '@/api/wh/task'
import { getWhSelectorSeatsAPI } from '@/api/wh'

export default {
  name: 'TaskAssignDrawer',
  props: {
    modelValue: { type: Boolean, default: false },
    task: { type: Object, default: null }
  },
  data() {
    return {
      seatOptions: [],
      preview: null,
      previewing: false,
      submitting: false,
      form: { mode: 'AUTO', strategy: 'LOAD_BALANCE', userIds: [], batchSize: 0, overwriteAssigned: false }
    }
  },
  watch: {
    modelValue(v) { if (v) this.load() }
  },
  methods: {
    async load() {
      this.preview = null
      this.form = {
        mode: (this.task && this.task.assignMode) || 'AUTO',
        strategy: (this.task && this.task.assignStrategy) || 'LOAD_BALANCE',
        userIds: [],
        batchSize: 0,
        overwriteAssigned: false
      }
      try {
        const r = await getWhSelectorSeatsAPI()
        if (r.code === 200) this.seatOptions = r.data || []
      } catch (e) {
        this.seatOptions = []
      }
    },
    payload() {
      return {
        taskId: this.task && this.task.id,
        mode: this.form.mode,
        strategy: this.form.strategy,
        userIds: this.form.userIds,
        batchSize: this.form.batchSize,
        onlyUnassigned: !this.form.overwriteAssigned,
        overwriteAssigned: this.form.overwriteAssigned
      }
    },
    async handlePreview() {
      this.previewing = true
      try {
        const r = await previewWhTaskAssignAPI(this.payload())
        if (r.code === 200) this.preview = r.data || {}
      } finally {
        this.previewing = false
      }
    },
    async handleAssign() {
      this.submitting = true
      try {
        const r = await assignWhTaskAPI(this.payload())
        if (r.code === 200) {
          const data = r.data || {}
          this.$message.success(`已分配 ${data.assigned || 0} 条，剩余未分配 ${data.unassignedRemain || 0} 条`)
          this.$emit('success')
          this.$emit('update:modelValue', false)
        }
      } finally {
        this.submitting = false
      }
    },
    handleReset() {
      this.$confirm('回收后未拨打名单将回到公共池，确认继续？', '回收名单', { type: 'warning' })
        .then(() => resetWhTaskAssignAPI(this.task.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success(`已回收 ${r.data || 0} 条`)
            this.preview = null
            this.$emit('success')
          }
        })
        .catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.assign-drawer { display: flex; flex-direction: column; gap: 14px; }
.task-tip { display: flex; flex-direction: column; gap: 4px; padding: 10px 12px; background: #f8fafc; border-radius: 8px; color: #667085; font-size: 12px; b { color: #1f2937; font-size: 14px; } }
.field-tip { color: #98a2b3; font-size: 12px; line-height: 18px; }
.field-tip.inline { margin-left: 10px; }
.drawer-actions { display: flex; gap: 10px; }
.preview-summary { padding: 10px 12px; border: 1px solid #eaecf0; border-radius: 8px; background: #fcfdff; color: #344054; font-size: 13px; b { color: #2563eb; } }
.reset-row { display: flex; align-items: center; gap: 8px; border-top: 1px dashed #eaecf0; padding-top: 12px; }
</style>
