<template>
  <div class="wh-page">
    <div class="wh-page-header">
      <div>
        <div class="wh-page-title">话术文档</div>
        <div class="wh-page-desc">电销团队话术沉淀，按场景分类；通话过程中可快捷查看，避免临场卡壳</div>
      </div>
      <el-button type="primary" class="page-action" @click="openEditor()">
        <el-icon><Plus /></el-icon><span>新增话术</span>
      </el-button>
    </div>

    <div class="search-bar">
      <el-input v-model="queryParams.keyword" placeholder="搜索文档名称 / 摘要 / 场景" clearable style="width: 260px" @keyup.enter="handleSearch" />
      <el-select v-model="queryParams.scene" placeholder="适用场景" clearable filterable style="width: 150px" @change="handleSearch">
        <el-option v-for="s in scenes" :key="s" :label="s" :value="s" />
      </el-select>
      <el-select v-model="queryParams.status" placeholder="状态" clearable style="width: 110px" @change="handleSearch">
        <el-option label="启用" value="ENABLED" />
        <el-option label="草稿" value="DRAFT" />
      </el-select>
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="handleReset"><el-icon><Refresh /></el-icon><span>重置</span></el-button>
      <span class="search-spacer"></span>
      <span class="list-summary">共 <b>{{ total }}</b> 篇</span>
    </div>

    <div class="card-wrap">
      <el-table v-loading="loading" :data="tableData" border stripe style="width: 100%">
        <el-table-column label="文档名称" min-width="200">
          <template #default="s">
            <div class="doc-cell">
              <div class="doc-name">{{ s.row.docName }}</div>
              <div v-if="s.row.summary" class="doc-summary" :title="s.row.summary">{{ s.row.summary }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="scene" label="适用场景" width="110">
          <template #default="s"><el-tag size="small" type="info">{{ s.row.scene || '通用' }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="version" label="版本" width="68" align="center">
          <template #default="s"><span class="version-text">{{ s.row.version || 'v1.0' }}</span></template>
        </el-table-column>
        <el-table-column prop="updateByName" label="更新人" width="84">
          <template #default="s">{{ s.row.updateByName || '—' }}</template>
        </el-table-column>
        <el-table-column prop="updateTime" label="更新时间" width="124">
          <template #default="s">{{ formatDate(s.row.updateTime || s.row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="78" align="center">
          <template #default="s">
            <el-tag :type="s.row.status === 'ENABLED' ? 'success' : 'info'" size="small">
              {{ s.row.status === 'ENABLED' ? '启用' : '草稿' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="176" fixed="right" align="center">
          <template #default="s">
            <div class="op-cell">
              <el-button type="text" size="small" @click="handleView(s.row)">查看</el-button>
              <el-button type="text" size="small" @click="openEditor(s.row)">编辑</el-button>
              <el-dropdown
                size="small"
                trigger="click"
                placement="bottom-end"
                popper-class="script-more-popper"
                class="more-drop"
                @command="cmd => handleMore(cmd, s.row)"
              >
                <el-button type="text" size="small">更多</el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="copy">复制为草稿</el-dropdown-item>
                    <el-dropdown-item command="delete">删除话术</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
            </div>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <el-pagination
          background
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePage"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <div class="script-notice">
      <el-icon class="notice-icon"><InfoFilled /></el-icon>
      <div class="notice-text">
        话术按场景分类，通话中可从坐席工作台侧边快捷查看；编辑正文会自动升次版本（v3.2 → v3.3），复制出来的是草稿，确认后再启用。
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog :title="form.id ? '编辑话术' : '新增话术'" v-model="dialogVisible" width="720px" destroy-on-close @closed="clearStuckOverlay">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
        <el-form-item label="文档名称" prop="docName">
          <el-input v-model="form.docName" placeholder="如：新客首呼 - 物流报价开场白" maxlength="60" show-word-limit />
        </el-form-item>
        <div class="form-row">
          <el-form-item label="适用场景" prop="scene">
            <el-select v-model="form.scene" filterable allow-create default-first-option placeholder="选择或输入场景" style="width: 100%">
              <el-option v-for="s in scenes" :key="s" :label="s" :value="s" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-radio-group v-model="form.status">
              <el-radio label="ENABLED">启用</el-radio>
              <el-radio label="DRAFT">草稿</el-radio>
            </el-radio-group>
          </el-form-item>
        </div>
        <el-form-item label="内容摘要">
          <el-input v-model="form.summary" type="textarea" :rows="2" placeholder="开场白或一句话摘要，列表里会显示在名称下方" maxlength="200" show-word-limit />
        </el-form-item>
        <el-form-item label="话术正文">
          <el-input v-model="form.content" type="textarea" :rows="10" placeholder="按「开场白 — 需求确认 — 异议处理 — 收口」分段写，坐席通话中可直接照读" />
        </el-form-item>
        <div v-if="form.id" class="version-tip">当前版本 {{ form.version }}，正文或摘要变更后自动升为下一版本</div>
      </el-form>
      <template #footer>
        <div>
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitLoading" @click="handleSubmit">保存</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 查看 -->
    <el-drawer v-model="drawerVisible" title="话术详情" size="560px" destroy-on-close>
      <div v-if="detail.id" class="detail-wrap">
        <div class="detail-title">{{ detail.docName }}</div>
        <div class="detail-meta">
          <el-tag size="small" type="info">{{ detail.scene || '通用' }}</el-tag>
          <span class="meta-item">{{ detail.version }}</span>
          <span class="meta-item">更新人 {{ detail.updateByName || '—' }}</span>
          <span class="meta-item">{{ formatDate(detail.updateTime || detail.createTime) }}</span>
          <el-tag size="small" :type="detail.status === 'ENABLED' ? 'success' : 'info'">
            {{ detail.status === 'ENABLED' ? '启用' : '草稿' }}
          </el-tag>
        </div>
        <div v-if="detail.summary" class="detail-summary">{{ detail.summary }}</div>
        <div class="detail-content">{{ detail.content || '（暂无正文）' }}</div>
      </div>
    </el-drawer>
  </div>
</template>

<script>
import {
  getWhScriptPageAPI, saveWhScriptAPI, getWhScriptDetailAPI,
  copyWhScriptAPI, deleteWhScriptAPI, getWhScriptScenesAPI
} from '@/api/wh'

export default {
  data() {
    return {
      loading: false,
      submitLoading: false,
      tableData: [],
      total: 0,
      scenes: [],
      queryParams: { keyword: '', scene: '', status: '', pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      drawerVisible: false,
      detail: {},
      form: this.emptyForm(),
      rules: {
        docName: [{ required: true, message: '请输入文档名称', trigger: 'blur' }],
        scene: [{ required: true, message: '请选择适用场景', trigger: 'change' }]
      }
    }
  },
  created() {
    this.getList()
    this.loadScenes()
  },
  methods: {
    emptyForm() {
      return { id: null, docName: '', scene: '', summary: '', content: '', status: 'DRAFT', version: '' }
    },
    formatDate(t) {
      if (!t) return '—'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
    },
    async getList() {
      this.loading = true
      try {
        const r = await getWhScriptPageAPI(this.queryParams)
        if (r.code === 200) {
          this.tableData = r.data.records || []
          this.total = Number(r.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    loadScenes() {
      getWhScriptScenesAPI()
        .then(r => { if (r.code === 200) this.scenes = r.data || [] })
        .catch(() => {})
    },
    handleSearch() { this.queryParams.pageNum = 1; this.getList() },
    handleReset() {
      this.queryParams = { keyword: '', scene: '', status: '', pageNum: 1, pageSize: this.queryParams.pageSize }
      this.getList()
    },
    handlePage(p) { this.queryParams.pageNum = p; this.getList() },
    handleSizeChange(size) { this.queryParams.pageSize = size; this.queryParams.pageNum = 1; this.getList() },
    openEditor(row) {
      if (!row) {
        this.form = this.emptyForm()
      } else {
        this.form = {
          id: row.id,
          docName: row.docName || '',
          scene: row.scene || '',
          summary: row.summary || '',
          content: '',
          status: row.status || 'DRAFT',
          version: row.version || ''
        }
        // 列表不返回正文，编辑时按需拉详情
        getWhScriptDetailAPI(row.id)
          .then(r => { if (r.code === 200 && r.data) this.form.content = r.data.content || '' })
          .catch(() => {})
      }
      this.dialogVisible = true
    },
    handleSubmit() {
      this.$refs.formRef.validate(valid => {
        if (!valid) return
        this.submitLoading = true
        saveWhScriptAPI({ ...this.form })
          .then(r => {
            if (r.code === 200) {
              this.$message.success(this.form.id ? '已保存，版本已更新' : '已新增话术')
              this.dialogVisible = false
              this.getList()
              this.loadScenes()
            }
          })
          .finally(() => { this.submitLoading = false })
      })
    },
    handleView(row) {
      getWhScriptDetailAPI(row.id).then(r => {
        if (r.code === 200) {
          this.detail = r.data || {}
          this.drawerVisible = true
        }
      })
    },
    handleCopy(row) {
      copyWhScriptAPI(row.id).then(r => {
        if (r.code === 200) {
          this.$message.success('已复制为草稿，可继续编辑')
          this.getList()
        }
      })
    },
    handleMore(cmd, row) {
      if (cmd === 'copy') this.handleCopy(row)
      if (cmd === 'delete') this.handleDelete(row)
    },
    handleDelete(row) {
      this.$confirm(`确认删除话术「${row.docName}」？删除后不再出现在通话侧边栏。`, '删除话术', {
        type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消'
      })
        .then(() => deleteWhScriptAPI(row.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已删除')
            this.getList()
          }
        })
        .catch(() => {})
    },
    clearStuckOverlay() {
      setTimeout(() => {
        document.querySelectorAll('.el-overlay.dialog-fade-leave-from, .el-overlay.dialog-fade-enter-from').forEach(el => {
          if (el.style.display !== 'none') el.style.display = 'none'
        })
      }, 120)
    }
  }
}
</script>

<style lang="scss" scoped>
.search-spacer { flex: 1; }
.list-summary { color: var(--wh-text-secondary); font-size: 12px; b { color: var(--wh-text); font-weight: 600; } }
.card-wrap { overflow: hidden !important; }
.table-footer { display: flex; justify-content: flex-end; padding-top: 12px; }
.doc-cell { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.doc-name { color: var(--wh-text); font-size: 13px; font-weight: 600; }
.doc-summary { color: var(--wh-text-tertiary); font-size: 12px; line-height: 18px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.version-text { color: var(--wh-text-regular); font-size: 12px; font-variant-numeric: tabular-nums; }
.op-cell { display: flex; align-items: center; justify-content: center; gap: 6px; flex-wrap: nowrap; }
.op-cell :deep(.el-button + .el-button) { margin-left: 0; }
.op-cell :deep(.el-dropdown) { line-height: 1; }
.more-drop { display: inline-block; }
.form-row { display: flex; gap: 12px; :deep(.el-form-item) { flex: 1; min-width: 0; } }
.version-tip { padding-left: 88px; color: var(--wh-text-tertiary); font-size: 12px; }

.script-notice {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin-top: 14px;
  padding: 12px 16px;
  border: 1px solid rgba(var(--wh-brand-rgb), 0.12);
  border-radius: var(--wh-radius);
  background: var(--wh-surface-subtle);
  color: var(--wh-text-secondary);
  font-size: 12px;
  line-height: 20px;
  .notice-icon { margin-top: 2px; flex: 0 0 auto; font-size: 15px; color: var(--wh-brand); }
}

.detail-wrap { display: flex; flex-direction: column; gap: 12px; }
.detail-title { color: var(--wh-text); font-size: 18px; font-weight: 650; line-height: 26px; }
.detail-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 8px 12px; color: var(--wh-text-secondary); font-size: 12px; }
.detail-summary { padding: 10px 12px; border-radius: var(--wh-radius-sm); background: var(--wh-surface-subtle); color: var(--wh-text-regular); font-size: 13px; line-height: 21px; }
.detail-content { padding: 14px 16px; border: 1px solid var(--wh-border-light); border-radius: var(--wh-radius-sm); background: #ffffff; color: var(--wh-text-regular); font-size: 13px; line-height: 23px; white-space: pre-wrap; word-break: break-word; }

@media (max-width: 768px) {
  .search-spacer { display: none; }
  .table-footer { justify-content: flex-start; }
  .form-row { flex-direction: column; gap: 0; }
}
@import "../wh-ui.scss";
</style>

<style lang="scss">
/* 更多操作下拉：避免窄屏被裁切，字号与表格按钮保持一致 */
.script-more-popper .el-dropdown-menu__item {
  padding: 0 14px;
  font-size: 12px;
  line-height: 32px;
  white-space: nowrap;
}
</style>
