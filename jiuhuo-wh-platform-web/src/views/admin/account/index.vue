<template>
  <div v-loading="loading" class="acc-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">云账号</h2>
      <el-button type="primary" v-perm="'btn.platform.account.create'" @click="openCreate"><el-icon><Plus /></el-icon><span>新增云账号</span></el-button>
    </div>

    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="账号名称" clearable style="width: 200px" @keyup.enter="search" />
      <el-select v-model="query.provider" placeholder="线路商" clearable style="width: 170px">
        <el-option v-for="p in providers" :key="p.value" :label="p.label" :value="p.value" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>

    <el-table :data="list" border stripe style="width: 100%">
      <el-table-column prop="accountName" label="账号名称" min-width="140" />
      <el-table-column label="线路商" width="128">
        <template #default="{ row }">
          <el-tag effect="light" :type="row.provider === 'TENCENT_TCCC' ? 'success' : (row.provider === 'ALI_CCC' ? 'primary' : 'info')">
            {{ providerLabel(row.provider) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="accessKey" label="AccessKey / SecretId" min-width="160" />
      <el-table-column prop="region" label="地域" width="96" />
      <el-table-column label="总坐席上限" width="96" align="center">
        <template #default="{ row }">{{ row.seatLimit > 0 ? row.seatLimit : '不限' }}</template>
      </el-table-column>
      <el-table-column label="状态" width="80" align="center">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="plain" size="small">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="remark" label="备注" min-width="130" />
      <el-table-column label="操作" width="120" align="center">
        <template #default="{ row }">
          <el-button link type="primary" v-perm="'btn.platform.account.edit'" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" v-perm="'btn.platform.account.delete'" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无云账号</div></template>
    </el-table>

    <div class="pager">
      <el-pagination background
        v-if="Number(total) > 0"
        :current-page="query.pageNum"
        :page-size="query.pageSize"
        :page-sizes="[10, 20, 50, 100]"
        :total="Number(total) || 0"
        layout="total, sizes, prev, pager, next, jumper"
        @size-change="handleSizeChange"
        @current-change="handlePageChange"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑云账号' : '新增云账号'" width="620px" :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="150px">
        <el-form-item label="线路商" prop="provider">
          <el-select v-model="form.provider" style="width: 100%" :disabled="!!form.id">
            <el-option v-for="p in providers" :key="p.value" :label="p.label" :value="p.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号名称" prop="accountName">
          <el-input v-model="form.accountName" placeholder="如：腾讯云 TCCC 主账号 / 阿里云呼叫中心账号" />
        </el-form-item>
        <el-form-item :label="form.provider === 'TENCENT_TCCC' ? 'SecretId' : 'AccessKeyId'">
          <el-input v-model="form.accessKey" :placeholder="form.id ? '已配置，留空则不修改' : '访问密钥 ID'" />
        </el-form-item>
        <el-form-item :label="form.provider === 'TENCENT_TCCC' ? 'SecretKey' : 'AccessKeySecret'">
          <el-input v-model="form.accessSecret" show-password :placeholder="form.id ? '已配置，留空则不修改' : '访问密钥 Secret'" />
        </el-form-item>
        <el-form-item label="地域">
          <el-input v-model="form.region" :placeholder="form.provider === 'ALI_CCC' ? 'cn-shanghai' : 'ap-guangzhou'" style="width: 220px" />
        </el-form-item>
        <el-form-item v-if="form.provider === 'TENCENT_TCCC'" label="接口域名">
          <el-input v-model="form.endpoint" placeholder="ccc.tencentcloudapi.com" />
        </el-form-item>
        <el-form-item label="总坐席上限">
          <el-input-number v-model="form.seatLimit" :min="0" :step="10" />
          <span class="inline-hint">0 = 不限</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { getPlatformAccountPageAPI, savePlatformAccountAPI, deletePlatformAccountAPI, getPlatformOptionsAPI } from '@/api/wh/platform'

export default {
  name: 'PlatformAccountPanel',
  data() {
    return {
      loading: false,
      saving: false,
      list: [],
      total: 0,
      providers: [],
      query: { keyword: '', provider: '', pageNum: 1, pageSize: 10 },
      dialogVisible: false,
      form: {},
      rules: {
        provider: [{ required: true, message: '请选择线路商', trigger: 'change' }],
        accountName: [{ required: true, message: '请输入账号名称', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.loadOptions()
    this.loadData()
  },
  methods: {
    providerLabel(v) {
      const map = { TENCENT_TCCC: '腾讯云 TCCC', ALI_CCC: '阿里云 CCC', GENERIC_HTTP: '通用 HTTP', MOCK: 'MOCK' }
      return map[v] || v
    },
    async loadOptions() {
      const res = await getPlatformOptionsAPI()
      if (res.code === 200) {
        this.providers = (res.data.providers || []).filter(p => p.value !== 'MOCK')
      }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getPlatformAccountPageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.records) || []
          this.total = (res.data && res.data.total) || 0
        } else {
          this.$message.error(res.message || '查询失败')
        }
      } finally {
        this.loading = false
      }
    },
    search() {
      this.query.pageNum = 1
      this.loadData()
    },
    handleSizeChange(size) {
      this.query.pageSize = size
      this.query.pageNum = 1
      this.loadData()
    },
    handlePageChange(page) {
      this.query.pageNum = page
      this.loadData()
    },
    openCreate() {
      this.form = { provider: 'TENCENT_TCCC', accountName: '', accessKey: '', accessSecret: '', region: 'ap-guangzhou', endpoint: 'ccc.tencentcloudapi.com', seatLimit: 0, status: 1, remark: '' }
      this.dialogVisible = true
    },
    openEdit(row) {
      this.form = {
        id: row.id,
        provider: row.provider,
        accountName: row.accountName,
        accessKey: '',
        accessSecret: '',
        region: row.region,
        endpoint: row.endpoint,
        seatLimit: row.seatLimit || 0,
        status: row.status,
        remark: row.remark
      }
      this.dialogVisible = true
    },
    submit() {
      this.$refs.formRef.validate(async valid => {
        if (!valid) return
        this.saving = true
        try {
          const res = await savePlatformAccountAPI(this.form)
          if (res.code === 200) {
            this.$message.success('保存成功')
            this.dialogVisible = false
            this.loadData()
          } else {
            this.$message.error(res.message || '保存失败')
          }
        } finally {
          this.saving = false
        }
      })
    },
    async remove(row) {
      try {
        await this.$confirm('删除云账号「' + row.accountName + '」？其下应用需先删除。', '提示', { type: 'warning' })
      } catch (e) {
        return
      }
      const res = await deletePlatformAccountAPI(row.id)
      if (res.code === 200) {
        this.$message.success('已删除')
        this.loadData()
      } else {
        this.$message.error(res.message || '删除失败')
      }
    }
  }
}
</script>

<style scoped>
.acc-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.toolbar-gap { flex: 1; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.inline-hint { margin-left: 8px; color: #667085; font-size: 12px; }
</style>
