<template>
  <div class="wh-page">
    <!-- 页面标题 -->
    <div class="wh-page-header">
      <div class="wh-page-title">企微回复</div>
    </div>

    <div class="search-bar">
      <el-select v-model="queryParams.status" placeholder="状态" clearable style="width:130px">
        <el-option label="待发送" value="PENDING" /><el-option label="已发送" value="SENT" />
        <el-option label="已降级" value="DEGRADED" /><el-option label="已复制" value="COPIED" />
      </el-select>
      <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
    </div>
    <div class="card-wrap">
      <el-table v-loading="loading" :data="tableData" border stripe>
      <el-table-column prop="customerId" label="客户" width="120" />
      <el-table-column prop="answerText" label="回复内容" min-width="260" />
      <el-table-column prop="channel" label="通道" width="100">
        <template #default="s">{{ s.row.channel==='SEAT_CONFIRM'?'坐席确认':'机器人' }}</template>
      </el-table-column>
      <el-table-column prop="status" label="状态" width="100">
        <template #default="s"><el-tag :type="statusTag(s.row.status)" size="small">{{ statusText(s.row.status) }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="160">
        <template #default="s">{{ formatDate(s.row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="90" fixed="right" align="center">
        <template #default="s">
          <el-button type="text" size="small" v-if="s.row.status==='PENDING'" @click="handleSend(s.row)">发送</el-button>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无回复记录</div></template>
    </el-table>
      <div class="pager">
        <el-pagination
          v-if="Number(total) > 0"
          background
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleSizeChange"
          @current-change="handlePage"
        />
      </div>
    </div>
  </div>
</template>
<script>
import { getWhReplyPageAPI, sendWhReplyAPI } from '@/api/wh'
export default {
  data() {
    return {
      loading: false, tableData: [], total: 0,
      queryParams: { status: '', pageNum: 1, pageSize: 10 }
    }
  },
  created() { this.getList() },
  methods: {
    formatDate(t) { if(!t) return '-'; const d=new Date(t); const p=n=>String(n).padStart(2,'0'); return `${d.getFullYear()}-${p(d.getMonth()+1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}` },
    statusText(s) { return {PENDING:'待发送',SENT:'已发送',FAILED:'失败',DEGRADED:'已降级',COPIED:'已复制'}[s]||s },
    statusTag(s) { return {PENDING:'warning',SENT:'success',FAILED:'danger',DEGRADED:'info',COPIED:''}[s]||'' },
    async getList() { this.loading=true; try { const r=await getWhReplyPageAPI(this.queryParams); if(r.code===200){ this.tableData=r.data.records||[]; this.total=r.data.total||0 } } finally { this.loading=false } },
    handleSearch() { this.queryParams.pageNum=1; this.getList() },
    handleSizeChange(size) { this.queryParams.pageSize=size; this.queryParams.pageNum=1; this.getList() },
    handlePage(p) { this.queryParams.pageNum=p; this.getList() },
    handleSend(row) { sendWhReplyAPI(row.id).then(r=>{ if(r.code===200){ this.$message.success('发送成功'); this.getList() } }) }
  }
}
</script>
<style lang="scss" scoped>
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
@import "../wh-ui.scss";
</style>
