<template>
  <div class="wh-record-container">
    <!-- 页面标题 -->
    <div class="wh-page-header">
      <div class="wh-page-title">通话记录</div>
    </div>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <el-form :inline="true" size="small" class="search-form">
        <el-form-item label="关键字">
          <el-input
            v-model="queryParams.keyword"
            placeholder="被叫号码/联系人/公司/通话编号"
            clearable
            style="width: 230px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="坐席">
          <el-select
            v-model="queryParams.callerUserIds"
            multiple
            collapse-tags
            collapse-tags-tooltip
            filterable
            clearable
            :loading="userLoading"
            placeholder="全部坐席（可多选）"
            style="width: 200px"
            @change="handleSearch"
          >
            <el-option
              v-for="u in userOptions"
              :key="u.userId"
              :label="u.userName + (u.deptName ? '（' + u.deptName + '）' : '')"
              :value="u.userId"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="档案归属">
          <el-select v-model="queryParams.targetType" placeholder="全部" clearable style="width: 130px">
            <el-option label="客户" value="CUSTOMER" />
            <el-option label="供货商" value="SUPPLIER" />
            <el-option label="承运商" value="CARRIER" />
            <el-option label="服务商" value="DEALINGS" />
            <el-option label="单位同事" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="通话状态">
          <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 120px">
            <el-option label="通话中" value="DIALING" />
            <el-option label="已接通" value="CONNECTED" />
            <el-option label="未接通" value="NO_ANSWER" />
          </el-select>
        </el-form-item>
        <el-form-item label="通话时间">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
            @change="handleDateChange"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="handleReset"><el-icon><Refresh /></el-icon><span>重置</span></el-button>
          <el-button type="primary" plain :loading="exportLoading" @click="handleExport"><el-icon><Download /></el-icon><span>导出</span></el-button>
        </el-form-item>
      </el-form>
    </div>

    <!-- 批量操作条 -->
    <div class="record-toolbar">
      <div class="toolbar-left">
        <span class="sel-text">已选 <b>{{ selectedIds.length }}</b> 条</span>
        <el-button
          type="danger"
          plain
          size="small"
          :disabled="!selectedIds.length"
          :loading="batchDeleteLoading"
          @click="handleBatchDelete"
        ><el-icon><Delete /></el-icon><span>批量删除</span></el-button>
      </div>
      <span class="toolbar-tip">软删除：通话记录与转写一并移除，进行中的通话不支持删除</span>
    </div>

    <!-- 表格 -->
    <div class="table-wrap record-table-wrap">
      <el-table
        ref="recordTable"
        v-loading="loading"
        :data="tableData"
        border
        stripe
        table-layout="fixed"
        style="width: 100%"
        @row-click="showDetail"
        @selection-change="handleSelectionChange"
      >
        <el-table-column type="selection" width="40" />
        <el-table-column label="通话时间 / 编号" width="168">
          <template #default="scope">
            <div>{{ formatDateTime(scope.row.callTime) }}</div>
            <div class="sub-text mono">{{ scope.row.callNo || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="通话双方" min-width="260">
          <template #default="scope">
            <div class="party-line"><span class="party-label">主</span>{{ scope.row.callerUserName || '-' }}<span class="sub-text">{{ scope.row.callerPhone }}</span></div>
            <div class="party-line"><span class="party-label">被</span>{{ scope.row.calleeName || '-' }}<span class="sub-text">{{ scope.row.calleePhone }}</span></div>
          </template>
        </el-table-column>
        <el-table-column label="对方公司 / 归属" min-width="200">
          <template #default="scope">
            <div v-if="scope.row.targetCompany">{{ scope.row.targetCompany }}</div>
            <div v-else-if="scope.row.recognizedCompany" class="sub-text">识别：{{ scope.row.recognizedCompany }}</div>
            <div v-else class="sub-text">未关联公司</div>
            <span
              class="archive-tag"
              :style="{ cursor: scope.row.targetId ? 'pointer' : 'default' }"
              :title="scope.row.targetId ? '点击跳转对应档案' : '该通话未关联档案'"
              @click.stop="goArchive(scope.row)"
            >
              <el-tag :type="targetTypeTag(scope.row.targetType)" size="small" effect="plain">
                {{ targetTypeText(scope.row.targetType) }}
              </el-tag>
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="durationSec" label="时长" width="64" align="center">
          <template #default="scope">{{ formatDuration(scope.row.durationSec) }}</template>
        </el-table-column>
        <el-table-column label="录音 / 转写" width="120" align="center">
          <template #default="scope">
            <div class="media-cell">
              <el-button
                v-if="scope.row.recordingUrl"
                type="text"
                :disabled="scope.row.recordingExpired"
                @click.stop="playRecording(scope.row)"
              ><el-icon><VideoPlay /></el-icon><span>{{ scope.row.recordingExpired ? '录音过期' : '播放录音' }}</span></el-button>
              <span v-else class="sub-text">无录音</span>
              <el-tag v-if="scope.row.transcriptStatus === 'DONE'" type="success" size="small" @click.stop="showTranscript(scope.row)">查看转写</el-tag>
              <el-tag v-else-if="scope.row.transcriptStatus === 'PENDING'" type="warning" size="small">转写中</el-tag>
              <el-tag v-else-if="scope.row.transcriptStatus === 'FAILED'" type="danger" size="small">转写失败</el-tag>
              <span v-else class="sub-text">无转写</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="后处理" width="96" align="center">
          <template #default="scope">
            <el-tag :type="postcallTag(scope.row.postcallStatus)" size="small">
              {{ postcallText(scope.row.postcallStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="跟进小结" width="130">
          <template #default="scope">
            <el-link v-if="scope.row.summaryCode" type="primary" :underline="false" @click.stop="showSummary(scope.row)">
              {{ scope.row.summaryCode }}
            </el-link>
            <el-button v-else type="text" size="mini" @click.stop="createSummary(scope.row)">生成小结</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="fee" label="费用" width="72" align="right">
          <template #default="scope">¥{{ formatFee(scope.row.fee) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="104" align="center">
          <template #default="scope">
            <el-tag :type="statusTag(scope.row.status)" size="small">{{ statusText(scope.row.status) }}</el-tag>
            <div v-if="failReason(scope.row)" class="fail-reason" :title="scope.row.remark || ''">{{ failReason(scope.row) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="188" align="center">
          <template #default="scope">
            <el-button type="text" size="mini" @click.stop="showDetail(scope.row)">详情</el-button>
            <el-button type="text" size="mini" @click.stop="showAiAnalysis(scope.row)">AI 分析</el-button>
            <el-button type="text" size="mini" class="row-del-btn" @click.stop="handleDeleteRow(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div v-if="total > 0" class="table-footer">
        <el-pagination
          background
          :current-page="queryParams.pageNum"
          :page-size="queryParams.pageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="Number(total) || 0"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </div>

    <!-- 详情弹窗 -->
    <el-dialog title="通话详情" v-model="detailVisible" width="min(1000px, 92vw)" top="4vh" class="call-detail-dialog" @closed="onDetailClosed">
      <div v-if="detailData" class="detail-scroll">
        <!-- 概览条 -->
        <div class="call-summary">
          <div class="sum-item">
            <span class="sum-label">通话编号</span>
            <span class="sum-value mono">{{ detailData.callNo || '-' }}</span>
          </div>
          <div class="sum-item">
            <span class="sum-label">通话时间</span>
            <span class="sum-value">{{ formatDateTime(detailData.callTime) }}</span>
          </div>
          <div class="sum-item">
            <span class="sum-label">时长</span>
            <span class="sum-value">{{ formatDuration(detailData.durationSec) }}</span>
          </div>
          <div class="sum-item">
            <span class="sum-label">主叫</span>
            <span class="sum-value">{{ detailData.callerUserName || '-' }}<em>{{ detailData.callerPhone }}</em></span>
          </div>
          <div class="sum-item">
            <span class="sum-label">被叫</span>
            <span class="sum-value">{{ detailData.calleeName || '未知' }}<em>{{ detailData.calleePhone }}</em></span>
          </div>
          <div class="sum-item">
            <span class="sum-label">对方公司</span>
            <span class="sum-value">{{ detailData.targetCompany || detailData.recognizedCompany || '-' }}</span>
          </div>
          <div class="sum-item">
            <span class="sum-label">归属</span>
            <el-tag :type="targetTypeTag(detailData.targetType)" size="small" effect="plain">{{ targetTypeText(detailData.targetType) }}</el-tag>
          </div>
          <div class="sum-item">
            <span class="sum-label">状态</span>
            <el-tag :type="statusTag(detailData.status)" size="small">{{ statusText(detailData.status) }}</el-tag>
          </div>
          <div class="sum-tail">
            <span class="sum-fee">¥{{ formatFee(detailData.fee) }}</span>
            <el-button size="small" @click="openArchiveCalls"><el-icon><Tickets /></el-icon><span>档案回溯</span></el-button>
          </div>
        </div>

        <div class="call-cols">
          <!-- 左列：录音 + 转写 -->
          <div class="col">
            <section class="ai-card">
              <div class="card-head-line">
                <span class="card-title-text">通话录音</span>
                <div class="card-tools">
                  <el-upload
                    :show-file-list="false"
                    :http-request="handleImportRecording"
                    :before-upload="beforeImportRecording"
                    accept=".mp3,.wav,.m4a,.amr,.aac,.ogg,.flac"
                    class="recording-upload"
                  >
                    <el-button size="mini" type="primary" plain :loading="recordingUploading" class="import-btn">
                      <el-icon><UploadFilled /></el-icon><span>{{ recording.local ? '重新导入' : '导入录音' }}</span>
                    </el-button>
                  </el-upload>
                  <el-popover v-if="retention" placement="bottom-end" width="268" trigger="click">
                    <template #reference>
                      <span class="card-link">保存期</span>
                    </template>
                    <div class="retention-pop">
                      <div class="rp-row">
                        <span>录音保存期</span>
                        <el-select v-model="retentionForm.recordingMonths" size="mini" style="width: 112px">
                          <el-option v-for="m in retention.recordingOptions" :key="'r' + m" :label="m + ' 个月'" :value="m" />
                        </el-select>
                      </div>
                      <div class="rp-row">
                        <span>转写保存期</span>
                        <el-select v-model="retentionForm.transcriptMonths" size="mini" style="width: 112px">
                          <el-option v-for="m in retention.transcriptOptions" :key="'t' + m" :label="m + ' 个月'" :value="m" />
                        </el-select>
                      </div>
                      <el-button type="primary" size="mini" style="width: 100%" :loading="retentionLoading" @click="saveRetention">保存</el-button>
                    </div>
                  </el-popover>
                </div>
              </div>
              <div v-if="recording.available" class="audio-wrap">
                <audio :src="recording.local ? audioBlobUrl : recording.url" controls style="width: 100%" />
                <div class="audio-meta">
                  <span>时长 {{ formatDuration(detailData.durationSec) }}</span>
                  <span v-if="recording.local" class="local-flag">手工导入</span>
                  <span v-if="retention" class="retention-mini">录音留存 {{ retentionForm.recordingMonths }} 个月 · 剩余 {{ retention.recordingDaysLeft }} 天</span>
                </div>
              </div>
              <div v-else class="empty-line">{{ recording.message || '暂无录音，可点右上角「导入」上传本地音频' }}</div>
              <div class="audio-tip">支持 mp3/wav/m4a/amr/aac/ogg/flac，单个不超过 30MB；导入后自动识别成转写稿</div>
            </section>

            <section class="ai-card">
              <div class="card-head-line">
                <span class="card-title-text">转写稿</span>
                <span v-if="transcript.asrProvider || transcript.status === 'DONE'" class="card-badge">{{ asrProviderText }}</span>
                <div class="card-tools">
                  <el-button v-if="transcript.status === 'FAILED'" size="mini" :loading="transcriptRetrying" @click="retryTranscript">重新识别</el-button>
                  <el-tag v-if="transcript.status && transcript.status !== 'DONE'" size="mini" type="info">{{ transcriptStatusText }}</el-tag>
                </div>
              </div>
              <div v-if="transcript.status === 'FAILED'" class="transcript-error">{{ transcript.lastError || '识别失败，可点击「重新识别」再试' }}</div>
              <div v-if="transcript.speakers && transcript.speakers.length" class="transcript-list">
                <div v-for="(item, idx) in transcript.speakers" :key="idx" class="tl-row">
                  <span :class="['tl-role', roleClass(item.speaker)]">{{ item.speaker }}</span>
                  <span class="tl-text">{{ item.content }}</span>
                </div>
              </div>
              <div v-else class="empty-line">{{ transcript.fullText || transcriptEmptyHint }}</div>
            </section>

            <section class="ai-card postcall-card">
              <div class="card-head-line">
                <span class="card-title-text">后处理流水线</span>
                <el-tag size="mini" :type="postcallTag(postcall && postcall.postcallStatus)">
                  {{ postcallText(postcall && postcall.postcallStatus) }}
                </el-tag>
                <div class="card-tools">
                  <el-button size="mini" :loading="postcallLoading" @click="loadPostcall(detailData.id)">刷新</el-button>
                </div>
              </div>
              <div v-if="postcall && postcall.stages && postcall.stages.length" class="pc-list">
                <div v-for="s in postcall.stages" :key="s.taskId" class="pc-row">
                  <span class="pc-stage">{{ stageText(s.stage) }}</span>
                  <el-tag size="mini" :type="postcallTag(s.status)">{{ postcallText(s.status) }}</el-tag>
                  <span class="pc-meta">
                    {{ s.retryCount ? '重试 ' + s.retryCount + ' 次' : '首次执行' }}
                    <template v-if="s.durationMs"> · {{ s.durationMs }}ms</template>
                  </span>
                  <span class="pc-actions">
                    <el-button v-if="canRetryPostcall(s)" type="text" size="mini" @click="retryPostcall(s.stage)">重试</el-button>
                    <el-button v-if="canSkipPostcall(s)" type="text" size="mini" @click="skipPostcall(s.stage)">跳过</el-button>
                  </span>
                  <div v-if="s.errorMsg" class="pc-error">{{ s.errorCode }}：{{ s.errorMsg }}</div>
                </div>
                <div class="pc-tip">CDR → ASR 转写 → 小结 → ERP 写回；失败按 1m / 5m / 15m / 1h / 6h 退避，可手动重试或跳过。</div>
              </div>
              <div v-else class="empty-line">
                {{ postcallLoading ? '正在读取后处理状态…' : '本次通话未进入后处理流水线（未接通 / 时长过短 / 开关关闭）' }}
              </div>
            </section>
          </div>

          <!-- AI 分析（客户问题 / 五维评分 / 优化建议 / 跟进小结）已拆到独立的「AI 分析」弹窗 -->
        </div>
      </div>
    </el-dialog>

    <!-- AI 分析弹窗 -->
    <el-dialog title="AI 分析" v-model="aiVisible" width="min(900px, 92vw)" top="5vh" class="call-ai-dialog" @closed="onAiClosed">
      <div v-if="detailData" class="ai-dialog-scroll">
        <div class="ai-dialog-meta">
          <span class="meta-no mono">{{ detailData.callNo || '-' }}</span>
          <span class="meta-text">{{ detailData.calleeName || '未知' }} · {{ detailData.calleePhone }}</span>
          <span class="meta-text">{{ formatDateTime(detailData.callTime) }}</span>
          <el-tag size="small" :type="statusTag(detailData.status)">{{ statusText(detailData.status) }}</el-tag>
        </div>
        <section class="ai-card">
          <div class="card-head-line">
            <span class="card-title-text">客户问题提取</span>
            <span class="card-badge">AI</span>
            <div class="card-tools">
              <el-button size="mini" :loading="generating" @click="handleGenerateAnalysis">
                {{ analysis.exists ? '重新分析' : '生成分析' }}
              </el-button>
            </div>
          </div>
          <div v-if="analysisSummary" class="card-desc">{{ analysisSummary }}</div>
          <template v-if="analysisProblems.length">
            <div v-for="p in analysisProblems" :key="p.id" class="q-item">
              <div class="q-head">
                <span :class="['q-prio', 'q-' + prioLevel(p)]">{{ prioText(p) }}</span>
                <span class="q-text">{{ p.content }}</span>
              </div>
              <div class="q-meta">
                <span v-if="p.category">意图：{{ p.category }}</span>
                <span v-if="p.intentLevel">意向：{{ intentText(p.intentLevel) }}</span>
                <span :class="['q-status', 'qs-' + (p.confirmStatus || 'PENDING').toLowerCase()]">{{ problemStatusText(p.confirmStatus) }}</span>
                <span v-if="isProblemPending(p.confirmStatus)" class="q-ops">
                  <el-button type="text" size="mini" @click="handleIntoPool(p)">确认入池</el-button>
                  <el-button type="text" size="mini" @click="handleIgnoreProblem(p)">忽略</el-button>
                </span>
              </div>
            </div>
          </template>
          <div v-else class="empty-line">{{ analysisHint }}</div>
        </section>
        <section class="ai-card">
          <div class="card-head-line">
            <span class="card-title-text">销售回复五维评分</span>
          </div>
          <template v-if="hasScore">
            <div class="score-head">
              <span class="score-num">{{ analysis.totalScorePercent }}</span>
              <div class="score-cap">
                <div class="score-cap-main">综合评分</div>
                <div class="score-cap-sub">满分 100</div>
              </div>
            </div>
            <div class="dims">
              <div v-for="(val, key) in analysis.score" :key="key" class="dim">
                <div class="dim-top">
                  <span class="dim-name">{{ key }}</span>
                  <span class="dim-score">{{ val }}<i>/5</i></span>
                  <span class="dim-pct">{{ Math.round((Number(val) / 5) * 100) }}%</span>
                </div>
                <div class="dim-bar">
                  <span class="dim-fill" :style="{ width: Math.round((Number(val) / 5) * 100) + '%', background: scoreColor(val) }"></span>
                </div>
              </div>
            </div>
          </template>
          <div v-else class="empty-line">暂未生成评分</div>
        </section>
        <section class="ai-card">
          <div class="card-head-line">
            <span class="card-title-text">优化建议</span>
            <span class="card-badge">AI</span>
          </div>
          <ol v-if="followups.length" class="advice-list">
            <li v-for="(t, i) in followups" :key="i">{{ t }}</li>
          </ol>
          <div v-else class="empty-line">暂无优化建议</div>
        </section>
        <section class="ai-card">
          <div class="card-head-line">
            <span class="card-title-text">跟进小结</span>
            <span v-if="detailData.summaryCode" class="card-badge">{{ detailData.summaryCode }}</span>
            <div class="card-tools">
              <el-button size="mini" :loading="summaryLoading" @click="generateSummary(detailData.id)">重新生成</el-button>
              <el-button size="mini" @click="copyDraft(detailData.id)">复制草稿</el-button>
              <el-button size="mini" type="success" :loading="followLoading" @click="writeFollowUp(detailData.id)">写入跟进</el-button>
            </div>
          </div>
          <div class="summary-text">{{ detailData.summaryText || '暂无小结，点击「重新生成」自动生成' }}</div>
          <div class="followup-block">
            <div class="followup-head">
              <span class="followup-title">写入位置</span>
              <span class="followup-desc">写入的是久火云呼的跟进流水（wh_followup_log），不会写回 ERP 客户档案</span>
            </div>
            <div v-if="followupsLoading" class="followup-empty">加载中…</div>
            <div v-else-if="followupLogs.length" class="followup-list">
              <div v-for="log in followupLogs" :key="log.id" class="followup-item">
                <span class="fu-time">{{ formatDateTime(log.createTime) }}</span>
                <span class="fu-type">电话跟进</span>
                <span class="fu-status" :class="log.status === 'SUCCESS' ? 'ok' : 'fail'">
                  {{ log.status === 'SUCCESS' ? '已写入' : (log.failReason || '写入失败') }}
                </span>
                <span class="fu-operator">{{ log.operatorName || '' }}</span>
              </div>
            </div>
            <div v-else class="followup-empty">本通话还没有写入过跟进流水</div>
            <div class="followup-foot">如需写回 ERP 客户档案，请「复制草稿」后粘贴到档案的「电话」跟进记录中提交。</div>
          </div>
        </section>
      </div>
    </el-dialog>

    <!-- 档案全部通话弹窗 -->
    <el-dialog title="该档案全部通话" v-model="archiveVisible" width="960px" top="8vh">
      <div v-if="archiveData" class="archive-stat">
        <span>通话总数 <b>{{ archiveData.total }}</b></span>
        <span>接通 <b>{{ archiveData.connectedCount }}</b></span>
        <span>总时长 <b>{{ formatDuration(archiveData.durationTotal) }}</b></span>
        <span>话费合计 <b>¥{{ formatFee(archiveData.feeTotal) }}</b></span>
        <span class="archive-jump-tip">点击任意一行可直接查看该通话详情</span>
      </div>
      <el-table
        v-loading="archiveLoading"
        :data="archiveData ? archiveData.records : []"
        border
        size="small"
        style="width: 100%"
        class="archive-table"
        @row-click="jumpToArchiveRecord"
      >
        <el-table-column prop="callTime" label="通话时间" width="160">
          <template #default="scope">{{ formatDateTime(scope.row.callTime) }}</template>
        </el-table-column>
        <el-table-column prop="callerUserName" label="主叫人" width="100" />
        <el-table-column prop="calleePhone" label="被叫号码" width="130" />
        <el-table-column prop="durationSec" label="时长" width="85" align="center">
          <template #default="scope">{{ formatDuration(scope.row.durationSec) }}</template>
        </el-table-column>
        <el-table-column prop="summaryCode" label="小结编码" width="150">
          <template #default="scope">{{ scope.row.summaryCode || '-' }}</template>
        </el-table-column>
        <el-table-column prop="fee" label="费用" width="90" align="right">
          <template #default="scope">¥{{ formatFee(scope.row.fee) }}</template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="90" align="center">
          <template #default="scope">
            <el-tag :type="statusTag(scope.row.status)" size="mini">{{ statusText(scope.row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" align="center">
          <template #default="scope">
            <el-button type="text" size="mini" @click.stop="jumpToArchiveRecord(scope.row)">查看通话</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script>
import {
  getWhCallRecordPageAPI,
  getWhCallRecordDetailAPI,
  batchDeleteWhCallRecordsAPI,
  getWhRecordingAPI,
  getWhTranscriptAPI,
  uploadWhRecordingAPI,
  retryWhTranscriptAPI,
  generateWhSummaryAPI,
  writeWhFollowUpAPI,
  getWhCallFollowupsAPI,
  getWhRetentionAPI,
  setWhRetentionAPI,
  getWhRecordsByArchiveAPI,
  getWhFollowupDraftAPI,
  getWhAnalysisByRecordAPI,
  generateWhAnalysisAPI,
  confirmWhProblemInPoolAPI,
  ignoreWhProblemAPI,
  exportWhCallRecordAPI,
  getWhSelectorUsersAPI
} from '@/api/wh'
import { getToken } from '@/utils/auth'
import { getWhPostcallStatusAPI, retryWhPostcallAPI, skipWhPostcallAPI } from '@/api/wh/postcall'

export default {
  name: 'WhCallRecord',
  data() {
    return {
      loading: false,
      exportLoading: false,
      batchDeleteLoading: false,
      selectedIds: [],
      tableData: [],
      total: 0,
      dateRange: [],
      queryParams: {
        keyword: '',
        callerUserIds: [],
        targetType: '',
        status: '',
        startTime: null,
        endTime: null,
        pageNum: 1,
        pageSize: 10
      },
      userOptions: [],
      userLoading: false,
      detailVisible: false,
      pendingRecordId: null,
      aiVisible: false,
      detailData: null,
      recording: {},
      transcript: {},
      recordingUploading: false,
      transcriptRetrying: false,
      audioBlobUrl: '',
      transcriptTimer: null,
      analysis: {},
      analysisLoading: false,
      generating: false,
      retention: null,
      summaryLoading: false,
      followLoading: false,
      followupLogs: [],
      followupsLoading: false,
      retentionForm: { recordingMonths: null, transcriptMonths: null },
      retentionLoading: false,
      archiveVisible: false,
      archiveLoading: false,
      archiveData: null,
      postcall: null,
      postcallLoading: false
    }
  },
  computed: {
    analysisProblems() {
      return (this.analysis && this.analysis.problems) || []
    },
    hasScore() {
      const score = this.analysis && this.analysis.score
      return !!score && Object.keys(score).length > 0
    },
    analysisSummary() {
      return (this.analysis && this.analysis.answer && this.analysis.answer.summary) || ''
    },
    followups() {
      const list = this.analysis && this.analysis.answer && this.analysis.answer.followups
      return Array.isArray(list) ? list.filter(Boolean) : []
    },
    analysisHint() {
      if (this.analysisLoading) return '正在读取 AI 分析结果…'
      if (this.analysis && this.analysis.status === 'FAILED') {
        return '分析失败：' + (this.analysis.lastError || '未知原因') + '，可点击右上角重新分析'
      }
      return '暂无 AI 分析结果，点击右上角「生成分析」自动提取客户问题与五维评分'
    },
    asrProviderText() {
      const p = (this.transcript && this.transcript.asrProvider) || ''
      if (/doubao|volc|火山/i.test(p)) return '火山豆包语音 ASR'
      return p || 'AI 转写'
    },
    transcriptStatusText() {
      const map = { PENDING: '转写中', RUNNING: '转写中', FAILED: '转写失败', NONE: '无转写' }
      return map[this.transcript && this.transcript.status] || (this.transcript && this.transcript.status) || ''
    },
    transcriptEmptyHint() {
      const status = this.transcript && this.transcript.status
      if (status === 'PENDING' || status === 'RUNNING') return '录音识别中，通常 10~60 秒完成，完成后自动刷新'
      if (this.recording && this.recording.local) return '录音已保存，等待识别'
      return '暂无转写文本，导入录音后自动生成'
    }
  },
  created() {
    this.loadUsers()
    this.fillFromQuery()
    this.getList()
  },
  beforeUnmount() {
    this.stopTranscriptPolling()
    this.releaseAudio()
  },
  methods: {
    loadUsers() {
      this.userLoading = true
      getWhSelectorUsersAPI()
        .then(res => {
          if (res.code === 200) this.userOptions = res.data || []
        })
        .finally(() => { this.userLoading = false })
    },
    // 支持从工作台统计卡/问题库带入参数：status、today、recordId
    fillFromQuery() {
      const q = this.$route.query || {}
      if (q.status) this.queryParams.status = q.status
      if (q.today === '1' || q.today === 'true') {
        const now = new Date()
        const start = new Date(now.getFullYear(), now.getMonth(), now.getDate())
        const end = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 23, 59, 59)
        this.queryParams.startTime = start
        this.queryParams.endTime = end
        this.dateRange = [start, end]
      }
      if (q.recordId) this.pendingRecordId = String(q.recordId)
    },
    formatDateTime(time) {
      if (!time) return '-'
      const d = new Date(time)
      const pad = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
    },
    formatDate(time) {
      if (!time) return '-'
      const d = new Date(time)
      const pad = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
    },
    formatDuration(sec) {
      if (!sec && sec !== 0) return '-'
      const m = Math.floor(sec / 60)
      const s = sec % 60
      return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
    },
    formatFee(fee) {
      if (fee === null || fee === undefined) return '0.00'
      return Number(fee).toFixed(2)
    },
    targetTypeText(type) {
      const map = { CUSTOMER: '客户', SUPPLIER: '供货商', CARRIER: '承运商', DEALINGS: '服务商', LOGISTICS: '承运商', OTHER: '单位同事' }
      return map[type] || '单位同事'
    },
    targetTypeTag(type) {
      const map = { CUSTOMER: '', SUPPLIER: 'success', CARRIER: 'warning', LOGISTICS: 'warning', OTHER: 'info' }
      return map[type] || 'info'
    },
    statusText(status) {
      const map = { DIALING: '通话中', CONNECTED: '已接通', NO_ANSWER: '未接通', BUSY: '占线', INVALID: '呼叫失败' }
      return map[status] || status || '-'
    },
    // 平台拒绝受理时把原因留在列表里，不再只靠 2 秒 toast
    failReason(row) {
      if (!row || row.status !== 'INVALID') return ''
      const remark = String(row.remark || '').replace(/^外呼平台呼叫失败：/, '')
      return remark || '平台未受理'
    },
    statusTag(status) {
      const map = { DIALING: 'warning', CONNECTED: 'success', NO_ANSWER: 'danger', BUSY: 'warning', INVALID: 'info' }
      return map[status] || 'info'
    },
    // 需求 4.2：档案归属标签点击跳转对应档案
    goArchive(row) {
      if (!row.targetId) {
        this.$message.info('该通话未关联档案')
        return
      }
      const routeMap = {
        CUSTOMER: { name: 'CustomerDetail', idKey: 'customerId', extra: { type: 1 } },
        SUPPLIER: { name: 'SupplierDetail', idKey: 'supplierId', extra: {} },
        LOGISTICS: { name: 'CarrierDetail', idKey: 'carrierId', extra: {} }
      }
      const cfg = routeMap[row.targetType]
      if (!cfg) {
        this.$message.info('该通话属于其他类，无对应档案')
        return
      }
      this.$confirm('将跳转到该通话关联的' + this.targetTypeText(row.targetType) + '档案详情，是否继续？', '提示', {
        type: 'info',
        confirmButtonText: '跳转'
      }).then(() => {
        const params = Object.assign({}, cfg.extra)
        params[cfg.idKey] = row.targetId
        this.$router.push({ name: cfg.name, params })
      }).catch(() => {})
    },
    async getList() {
      this.loading = true
      try {
        const res = await getWhCallRecordPageAPI(this.queryParams)
        if (res.code === 200) {
          this.tableData = res.data.records || []
          this.total = res.data.total || 0
        }
      } finally {
        this.loading = false
      }
      // 从问题库等外部入口带 recordId 时，列表加载后直接打开该通话详情
      if (this.pendingRecordId) {
        const id = this.pendingRecordId
        this.pendingRecordId = null
        this.showDetail({ id })
      }
    },
    handleSearch() {
      this.queryParams.pageNum = 1
      this.getList()
    },
    handleReset() {
      this.queryParams = {
        keyword: '', callerUserIds: [], targetType: '', status: '',
        startTime: null, endTime: null, pageNum: 1, pageSize: 10
      }
      this.dateRange = []
      this.getList()
    },
    handleDateChange(val) {
      if (val && val.length === 2) {
        this.queryParams.startTime = val[0]
        const end = new Date(val[1])
        end.setHours(23, 59, 59)
        this.queryParams.endTime = end
      } else {
        this.queryParams.startTime = null
        this.queryParams.endTime = null
      }
    },
    handlePageChange(page) {
      this.queryParams.pageNum = page
      this.getList()
    },
    handleSizeChange(size) {
      this.queryParams.pageSize = size
      this.queryParams.pageNum = 1
      this.getList()
    },
    async handleExport() {
      this.exportLoading = true
      try {
        const res = await exportWhCallRecordAPI(this.queryParams)
        // 后端异常时返回的仍是 blob，只是内容是 JSON 错误体，先识别出来给出真实原因
        if (res && res.type && res.type.indexOf('application/json') >= 0) {
          let msg = '导出失败'
          try {
            const body = JSON.parse(await res.text())
            msg = body.msg || msg
          } catch (e) {
            // 忽略解析失败，用默认提示
          }
          this.$message.error(msg)
          return
        }
        const blob = res instanceof Blob ? res : new Blob([res], { type: 'text/csv;charset=utf-8' })
        const url = window.URL.createObjectURL(blob)
        const a = document.createElement('a')
        a.href = url
        a.download = `外呼通话记录_${this.formatDate(new Date())}.csv`
        document.body.appendChild(a)
        a.click()
        document.body.removeChild(a)
        window.URL.revokeObjectURL(url)
        this.$message.success('导出成功')
      } catch (e) {
        this.$message.error('导出失败')
      } finally {
        this.exportLoading = false
      }
    },
    // 单条删除：复用批量删除接口，二次确认后软删除
    handleDeleteRow(row) {
      if (!row || !row.id) return
      if (row.status === 'DIALING') {
        this.$message.warning('通话进行中，暂不支持删除')
        return
      }
      const label = row.callNo || row.calleePhone || ''
      this.$confirm(
        `确认删除该条通话记录${label ? '（' + label + '）' : ''}？删除后记录与转写将不再展示。`,
        '删除通话记录',
        { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
      ).then(async () => {
        this.batchDeleteLoading = true
        try {
          const res = await batchDeleteWhCallRecordsAPI([row.id])
          if (res.code === 200) {
            const data = res.data || {}
            this.$message.success(data.message || '已删除 1 条通话记录')
            if (this.tableData.length === 1 && this.queryParams.pageNum > 1) {
              this.queryParams.pageNum -= 1
            }
            this.getList()
          } else {
            this.$message.error(res.msg || '删除失败')
          }
        } catch (e) {
          this.$message.error((e && (e.msg || e.message)) || '删除失败')
        } finally {
          this.batchDeleteLoading = false
        }
      }).catch(() => {})
    },
    // 勾选行变化（批量删除用）
    handleSelectionChange(rows) {
      this.selectedIds = (rows || []).map(r => r.id)
    },
    // 批量删除：二次确认后调用后端软删除
    handleBatchDelete() {
      if (!this.selectedIds.length) {
        this.$message.warning('请先勾选要删除的通话记录')
        return
      }
      this.$confirm(
        `确认删除已选中的 ${this.selectedIds.length} 条通话记录？删除后记录与转写将不再展示。`,
        '批量删除',
        { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
      ).then(async () => {
        this.batchDeleteLoading = true
        try {
          const res = await batchDeleteWhCallRecordsAPI(this.selectedIds)
          if (res.code === 200) {
            const data = res.data || {}
            this.$message.success(data.message || `已删除 ${data.deleted || 0} 条通话记录`)
            if (this.$refs.recordTable) {
              this.$refs.recordTable.clearSelection()
            }
            this.selectedIds = []
            // 删完当前页可能空了，回退一页再刷新
            if (this.tableData.length === (data.deleted || 0) && this.queryParams.pageNum > 1) {
              this.queryParams.pageNum -= 1
            }
            this.getList()
          } else {
            this.$message.error(res.msg || '删除失败')
          }
        } catch (e) {
          this.$message.error((e && (e.msg || e.message)) || '删除失败')
        } finally {
          this.batchDeleteLoading = false
        }
      }).catch(() => {})
    },
    showDetail(row, column) {
      // 勾选复选框时不打开详情
      if (column && column.type === 'selection') {
        return
      }
      getWhCallRecordDetailAPI(row.id).then(res => {
        if (res.code === 200) {
          this.detailData = res.data
          this.aiVisible = false
          this.detailVisible = true
          this.loadRecording(res.data.id)
          this.loadTranscript(res.data.id)
          this.loadRetention(res.data.id)
          this.loadPostcall(res.data.id)
        } else {
          this.$message.error(res.msg || '查询失败')
        }
      })
    },
    /**
     * AI 分析弹窗：只放客户问题提取、五维评分、优化建议、跟进小结
     */
    showAiAnalysis(row, column) {
      if (column && column.type === 'selection') {
        return
      }
      getWhCallRecordDetailAPI(row.id).then(res => {
        if (res.code === 200) {
          this.detailData = res.data
          this.detailVisible = false
          this.aiVisible = true
          this.loadAnalysis(res.data.id)
          this.loadFollowups(res.data.id)
        } else {
          this.$message.error(res.msg || '查询失败')
        }
      })
    },
    onAiClosed() {
      this.analysis = {}
      this.followupLogs = []
    },
    /**
     * 该通话已写入的跟进流水（说明「写入跟进」的实际落点）
     */
    loadFollowups(id) {
      this.followupLogs = []
      this.followupsLoading = true
      getWhCallFollowupsAPI(id)
        .then(res => {
          if (res.code === 200) this.followupLogs = res.data || []
        })
        .finally(() => { this.followupsLoading = false })
    },
    loadAnalysis(id) {
      this.analysis = {}
      this.analysisLoading = true
      getWhAnalysisByRecordAPI(id)
        .then(res => {
          if (res.code === 200) this.analysis = res.data || {}
        })
        .finally(() => { this.analysisLoading = false })
    },
    handleGenerateAnalysis() {
      if (!this.detailData) return
      this.generating = true
      generateWhAnalysisAPI(this.detailData.id)
        .then(res => {
          if (res.code === 200) {
            this.$message.success('AI 分析完成')
            this.loadAnalysis(this.detailData.id)
            this.getList()
          } else {
            this.$message.error(res.msg || 'AI 分析失败')
          }
        })
        .catch(() => { this.$message.error('AI 分析失败，请检查模型配置与网络') })
        .finally(() => { this.generating = false })
    },
    handleIntoPool(problem) {
      this.$confirm(`确认将「${problem.content}」转入研发需求池？`, '确认入池', {
        confirmButtonText: '确认入池',
        cancelButtonText: '取消',
        type: 'info'
      })
        .then(async () => {
          const res = await confirmWhProblemInPoolAPI({ id: problem.id })
          if (res.code === 200) {
            if (res.data && res.data.already) {
              this.$message.info('该问题已在需求池中')
            } else {
              this.$message.success('已入池，需求编号 ' + (res.data.reqNo || ''))
            }
            this.loadAnalysis(this.detailData.id)
          } else {
            this.$message.error(res.msg || '入池失败')
          }
        })
        .catch(() => {})
    },
    handleIgnoreProblem(problem) {
      this.$confirm('忽略后该问题不再进入需求池，确认忽略？', '忽略问题', {
        confirmButtonText: '确认忽略',
        cancelButtonText: '取消',
        type: 'warning'
      })
        .then(async () => {
          const res = await ignoreWhProblemAPI({ id: problem.id })
          if (res.code === 200) {
            this.$message.success('已忽略')
            this.loadAnalysis(this.detailData.id)
          } else {
            this.$message.error(res.msg || '操作失败')
          }
        })
        .catch(() => {})
    },
    prioText(problem) {
      const map = { HIGH: 'P0', MEDIUM: 'P1', LOW: 'P2' }
      return map[problem.priority] || problem.priority || 'P1'
    },
    prioLevel(problem) {
      return this.prioText(problem).toLowerCase()
    },
    intentText(level) {
      const map = { HIGH: '高', MEDIUM: '中', LOW: '低' }
      return map[level] || level || '-'
    },
    problemStatusText(status) {
      const map = { PENDING: '待确认入池', CONFIRMED: '已确认', IN_POOL: '已入池', IGNORED: '已忽略', REJECTED: '已拒绝' }
      return map[status] || status || '待确认入池'
    },
    isProblemPending(status) {
      return !status || status === 'PENDING' || status === 'CONFIRMED'
    },
    scoreColor(val) {
      const v = Number(val)
      if (v >= 4) return '#106b3a'
      if (v >= 3) return '#875100'
      return '#b42318'
    },
    roleClass(speaker) {
      const s = String(speaker || '')
      if (/客户|对方|顾客/.test(s)) return 'role-customer'
      return 'role-agent'
    },
    loadRecording(id) {
      this.recording = {}
      this.releaseAudio()
      getWhRecordingAPI(id).then(res => {
        if (res.code === 200) {
          this.recording = res.data || {}
          if (this.recording.local && this.recording.available) {
            this.loadLocalAudio(id)
          }
        }
      })
    },
    /**
     * 手工导入的录音需要带登录态取二进制；<audio :src> 不会自动带 Authorization
     */
    loadLocalAudio(id) {
      const token = getToken()
      fetch('/api/wh/record/' + id + '/recording/audio', {
        headers: token ? { Authorization: 'Bearer ' + token } : {}
      }).then(res => {
        if (!res.ok) throw new Error('录音读取失败')
        return res.blob()
      }).then(blob => {
        this.releaseAudio()
        this.audioBlobUrl = URL.createObjectURL(blob)
      }).catch(() => {
        this.$message.error('录音加载失败，请稍后重试')
      })
    },
    releaseAudio() {
      if (this.audioBlobUrl) {
        URL.revokeObjectURL(this.audioBlobUrl)
        this.audioBlobUrl = ''
      }
    },
    beforeImportRecording(file) {
      if (!/\.(mp3|wav|m4a|amr|aac|ogg|flac)$/i.test(file.name || '')) {
        this.$message.error('只支持 mp3/wav/m4a/amr/aac/ogg/flac 格式的录音')
        return false
      }
      if (file.size > 30 * 1024 * 1024) {
        this.$message.error('录音文件不能超过 30MB，请压缩后再导入')
        return false
      }
      return true
    },
    handleImportRecording(options) {
      const id = this.detailData && this.detailData.id
      if (!id) return
      this.recordingUploading = true
      uploadWhRecordingAPI(id, options.file)
        .then(res => {
          if (res.code === 200) {
            this.$message.success('录音已导入，正在识别转写稿…')
            this.loadRecording(id)
            this.transcript = Object.assign({}, this.transcript, { status: 'PENDING', lastError: null })
            this.startTranscriptPolling(id)
            this.getList()
          }
        })
        .finally(() => { this.recordingUploading = false })
    },
    retryTranscript() {
      const id = this.detailData && this.detailData.id
      if (!id) return
      this.transcriptRetrying = true
      retryWhTranscriptAPI(id)
        .then(res => {
          if (res.code === 200) {
            this.$message.success('已开始重新识别')
            this.transcript = Object.assign({}, this.transcript, { status: 'PENDING', lastError: null })
            this.startTranscriptPolling(id)
          }
        })
        .finally(() => { this.transcriptRetrying = false })
    },
    startTranscriptPolling(id) {
      this.stopTranscriptPolling()
      let ticks = 0
      this.transcriptTimer = setInterval(() => {
        ticks += 1
        if (ticks > 40) {
          this.stopTranscriptPolling()
          return
        }
        getWhTranscriptAPI(id).then(res => {
          if (res.code !== 200) return
          this.transcript = res.data || {}
          const status = this.transcript.status
          if (status === 'DONE') {
            this.stopTranscriptPolling()
            this.$message.success('转写稿已生成')
            this.getList()
          } else if (status === 'FAILED') {
            this.stopTranscriptPolling()
            this.$message.error('识别失败：' + (this.transcript.lastError || '未知原因'))
          }
        }).catch(() => {})
      }, 3000)
    },
    stopTranscriptPolling() {
      if (this.transcriptTimer) {
        clearInterval(this.transcriptTimer)
        this.transcriptTimer = null
      }
    },
    onDetailClosed() {
      this.stopTranscriptPolling()
      this.releaseAudio()
      this.postcall = null
    },
    /**
     * 后处理流水线：三阶段状态 + 时间线，列表中的状态列由后端聚合字段直出
     */
    loadPostcall(id) {
      if (!id) return
      this.postcallLoading = true
      getWhPostcallStatusAPI(id).then(res => {
        this.postcall = res && res.code === 200 ? res.data : null
      }).catch(() => {
        this.postcall = null
      }).finally(() => {
        this.postcallLoading = false
      })
    },
    retryPostcall(stage) {
      if (!this.detailData) return
      retryWhPostcallAPI(this.detailData.id, stage).then(res => {
        if (res.code === 200) {
          this.$message.success('已重新入队，稍后自动执行')
          this.loadPostcall(this.detailData.id)
        } else {
          this.$message.warning(res.msg || '重试失败')
        }
      })
    },
    skipPostcall(stage) {
      if (!this.detailData) return
      this.$prompt('请填写跳过原因（会写入操作审计）', '跳过后处理阶段', {
        confirmButtonText: '确认跳过',
        cancelButtonText: '取消',
        inputPattern: /\S+/,
        inputErrorMessage: '跳过原因不能为空'
      }).then(({ value }) => {
        skipWhPostcallAPI(this.detailData.id, stage, value).then(res => {
          if (res.code === 200) {
            this.$message.success('已跳过')
            this.loadPostcall(this.detailData.id)
          } else {
            this.$message.warning(res.msg || '跳过失败')
          }
        })
      }).catch(() => {})
    },
    canRetryPostcall(stage) {
      return stage && ['FAILED', 'DEAD', 'SKIPPED'].indexOf(stage.status) >= 0
    },
    canSkipPostcall(stage) {
      return stage && ['FAILED', 'DEAD', 'PENDING', 'RUNNING'].indexOf(stage.status) >= 0
    },
    postcallText(status) {
      const map = {
        NONE: '未处理',
        PENDING: '排队中',
        RUNNING: '处理中',
        SUCCESS: '已完成',
        PARTIAL: '部分成功',
        FAILED: '失败',
        SKIPPED: '已跳过',
        DEAD: '已死信'
      }
      return map[status] || '未处理'
    },
    postcallTag(status) {
      const map = {
        SUCCESS: 'success',
        PENDING: 'info',
        RUNNING: 'warning',
        PARTIAL: 'warning',
        FAILED: 'danger',
        DEAD: 'danger',
        SKIPPED: 'info',
        NONE: 'info'
      }
      return map[status] || 'info'
    },
    stageText(stage) {
      const map = { ASR: '转写', SUMMARY: '小结', ERP_WRITEBACK: 'ERP 写回' }
      return map[stage] || stage
    },
    loadTranscript(id) {
      this.transcript = {}
      getWhTranscriptAPI(id).then(res => {
        if (res.code === 200) {
          this.transcript = res.data || {}
          const status = this.transcript.status
          if (status === 'PENDING' || status === 'RUNNING') {
            this.startTranscriptPolling(id)
          }
        }
      })
    },
    loadRetention(id) {
      this.retention = null
      getWhRetentionAPI(id).then(res => {
        if (res.code === 200) {
          this.retention = res.data
          this.retentionForm.recordingMonths = res.data.currentRecordingMonths
          this.retentionForm.transcriptMonths = res.data.currentTranscriptMonths
        }
      })
    },
    saveRetention() {
      if (!this.detailData) return
      this.retentionLoading = true
      setWhRetentionAPI(this.detailData.id, {
        recordingMonths: this.retentionForm.recordingMonths,
        transcriptMonths: this.retentionForm.transcriptMonths
      }).then(res => {
        if (res.code === 200) {
          this.$message.success('保存期档位已更新')
          this.loadRetention(this.detailData.id)
          this.getList()
        } else {
          this.$message.error(res.msg || '设置失败')
        }
      }).finally(() => { this.retentionLoading = false })
    },
    copyDraft(id) {
      getWhFollowupDraftAPI(id).then(res => {
        if (res.code === 200) {
          const text = '【' + res.data.sourceFlag + '】\n' + res.data.draftText
          this.copyText(text)
          this.$notify({
            title: '跟进草稿已复制',
            message: '可直接粘贴到档案「电话」跟进记录文本框，编辑后提交',
            type: 'success',
            duration: 2600
          })
        } else {
          this.$message.error(res.msg || '获取草稿失败')
        }
      })
    },
    copyText(text) {
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      try {
        document.execCommand('copy')
      } catch (e) {
        this.$message.error('复制失败，请手动选择文本')
      }
      document.body.removeChild(textarea)
    },
    /**
     * 档案回溯列表点击某一行，直接跳到该通话的详情
     */
    jumpToArchiveRecord(row) {
      if (!row || !row.id) return
      this.archiveVisible = false
      this.showDetail(row)
    },
    openArchiveCalls() {
      if (!this.detailData) return
      this.archiveVisible = true
      this.loadArchiveCalls()
    },
    loadArchiveCalls() {
      this.archiveLoading = true
      this.archiveData = null
      const body = this.detailData.targetId
        ? { targetType: this.detailData.targetType, targetId: this.detailData.targetId }
        : { calleePhone: this.detailData.calleePhone }
      getWhRecordsByArchiveAPI(body).then(res => {
        if (res.code === 200) {
          this.archiveData = res.data
        } else {
          this.$message.error(res.msg || '查询失败')
        }
      }).finally(() => { this.archiveLoading = false })
    },
    playRecording(row) {
      this.showDetail(row)
    },
    showTranscript(row) {
      this.showDetail(row)
    },
    showSummary(row) {
      this.showAiAnalysis(row)
    },
    createSummary(row) {
      this.summaryLoading = true
      generateWhSummaryAPI(row.id).then(res => {
        if (res.code === 200) {
          this.$message.success('小结已生成：' + res.data.summaryCode)
          this.getList()
          this.showAiAnalysis(row)
        } else {
          this.$message.error(res.msg || '生成失败')
        }
      }).finally(() => { this.summaryLoading = false })
    },
    generateSummary(id) {
      this.summaryLoading = true
      generateWhSummaryAPI(id).then(res => {
        if (res.code === 200) {
          this.$message.success('小结已生成')
          this.detailData.summaryCode = res.data.summaryCode
          this.detailData.summaryText = res.data.summaryText
          this.getList()
        }
      }).finally(() => { this.summaryLoading = false })
    },
    writeFollowUp(id) {
      this.followLoading = true
      writeWhFollowUpAPI(id).then(res => {
        if (res.code === 200) {
          this.$message.success('已登记到久火云呼跟进流水（下方可查看，不写回 ERP 客户档案）')
          this.loadFollowups(id)
        } else {
          this.$message.error(res.msg || '写入失败')
        }
      }).finally(() => { this.followLoading = false })
    }
  }
}
</script>

<style lang="scss" scoped>
.search-form :deep(.el-form-item) {
  margin-bottom: 8px;
}
.sub-text {
  color: #667085;
  font-size: 12px;
  line-height: 18px;
}
.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  overflow-wrap: anywhere;
}
.party-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 2px 4px;
  line-height: 18px;

  & + & {
    margin-top: 2px;
  }
}
.party-label {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  flex: 0 0 18px;
  border-radius: 4px;
  background: #f0f2f5;
  color: #4f5665;
  font-size: 12px;
}
.archive-tag {
  display: inline-flex;
  margin-top: 4px;
}
.media-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;

  :deep(.el-button) {
    margin-left: 0;
  }
}
/* ================= 详情：两列布局 ================= */
.detail-scroll {
  max-height: 76vh;
  overflow-y: auto;
  padding-right: 4px;
}

.call-summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px 20px;
  padding: 12px 16px;
  background: #fafbfd;
  border: 1px solid #eceef3;
  border-radius: 12px;

  .sum-item { display: flex; align-items: center; gap: 6px; }
  .sum-label { font-size: 12px; color: #667085; }
  .sum-value { font-size: 14px; color: #16181d; font-weight: 500; }
  .sum-value em { font-style: normal; font-weight: 400; font-size: 12px; color: #667085; margin-left: 6px; }
  .mono { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; letter-spacing: .2px; }
  .sum-tail { margin-left: auto; display: flex; align-items: center; gap: 12px; }
  .sum-fee { font-size: 14px; font-weight: 600; color: #875100; }
}

.call-cols {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 14px;
  margin-top: 14px;
  align-items: start;

  .col { display: flex; flex-direction: column; gap: 14px; min-width: 0; }
}

.ai-card {
  background: #fff;
  border: 1px solid #eceef3;
  border-radius: 12px;
  padding: 14px 16px;
}

/* AI 分析弹窗：四块卡片纵向排列 */
.ai-dialog-scroll {
  max-height: 74vh;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding-right: 4px;
}

.ai-dialog-meta {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 10px 12px;
  background: #f7f8fb;
  border-radius: 10px;

  .meta-no { font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; letter-spacing: .2px; font-size: 12px; color: var(--wh-brand); }
  .meta-text { font-size: 12px; color: #6b7280; }
}

.card-head-line {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  min-height: 26px;

  .card-title-text { font-size: 14px; font-weight: 600; color: #16181d; letter-spacing: .2px; white-space: nowrap; flex: 0 0 auto; }
  .card-badge {
    flex: 0 0 auto;
    height: 18px;
    line-height: 18px;
    padding: 0 7px;
    border-radius: 9px;
    font-size: 12px;
    font-weight: 500;
    background: var(--wh-brand-soft);
    color: var(--wh-brand);
    white-space: nowrap;
  }
  .card-tools { margin-left: auto; display: flex; align-items: center; gap: 8px; flex: 0 0 auto; }
  .card-link { font-size: 12px; color: var(--wh-brand); cursor: pointer; white-space: nowrap; }
}

.card-desc {
  font-size: 12px;
  line-height: 1.7;
  color: #6b7180;
  background: #fafbfd;
  border-radius: 8px;
  padding: 8px 10px;
  margin-bottom: 10px;
}

/* 录音 */
.audio-wrap {
  background: #fafbfd;
  border-radius: 10px;
  padding: 10px 12px;
}
.audio-wrap :deep(audio) { width: 100%; }
.audio-meta { margin-top: 8px; font-size: 12px; color: #667085; display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.audio-meta .retention-mini { margin-left: auto; font-size: 12px; color: #667085; }
.local-flag { color: #875100; }
.audio-tip { margin-top: 8px; font-size: 12px; line-height: 1.6; color: #667085; }
.recording-upload { display: inline-block; }
.recording-upload :deep(.el-upload) { display: inline-block; }
.import-btn {
  height: 24px;
  padding: 0 8px;
  font-size: 12px;
}
.import-btn :deep(.el-icon) { margin-right: 2px; font-size: 12px; }

/* 档案回溯 */
.archive-jump-tip { margin-left: auto; font-size: 12px; color: #667085; }
.archive-table :deep(.el-table__row) { cursor: pointer; }
.transcript-error {
  margin-bottom: 8px;
  padding: 8px 10px;
  font-size: 12px;
  line-height: 1.6;
  color: #b42318;
  background: #fdf3f3;
  border-radius: 8px;
}

/* 转写 */
.transcript-list {
  max-height: 430px;
  overflow-y: auto;
  padding-right: 4px;
}
.tl-row {
  display: flex;
  gap: 10px;
  padding: 7px 0;
  border-bottom: 1px dashed #f1f2f6;
}
.tl-row:last-child { border-bottom: none; }
.tl-role {
  flex: 0 0 42px;
  height: 20px;
  line-height: 20px;
  text-align: center;
  border-radius: 5px;
  font-size: 12px;
  font-weight: 500;
}
.role-agent { background: var(--wh-brand-soft); color: var(--wh-brand); }
.role-customer { background: #e9f8ef; color: #106b3a; }
.tl-text { font-size: 12px; line-height: 1.75; color: #3d4351; }

/* 客户问题 */
.q-item {
  padding: 10px 12px;
  margin-bottom: 8px;
  background: #fbfcfe;
  border: 1px solid #eff1f6;
  border-left: 3px solid #dfe2ea;
  border-radius: 8px;
}
.q-item:last-child { margin-bottom: 0; }
.q-head { display: flex; gap: 8px; align-items: flex-start; }
.q-prio {
  flex: 0 0 auto;
  height: 19px;
  line-height: 19px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 12px;
  font-weight: 600;
}
.q-p0 { background: #fdecec; color: #b42318; }
.q-p1 { background: #fdf3e3; color: #875100; }
.q-p2 { background: #f2f3f7; color: #7b8090; }
.q-text { font-size: 14px; line-height: 1.65; color: #16181d; }
.q-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  font-size: 12px;
  color: #667085;
}
.q-status {
  height: 18px;
  line-height: 18px;
  padding: 0 6px;
  border-radius: 4px;
  font-size: 12px;
}
.qs-pending { background: #fdf3e3; color: #875100; }
.qs-in_pool { background: #e9f8ef; color: #106b3a; }
.qs-confirmed { background: var(--wh-brand-soft); color: var(--wh-brand); }
.qs-ignored { background: #f2f3f7; color: #667085; }
.q-ops { margin-left: auto; display: inline-flex; gap: 4px; }

/* 五维评分 */
.score-head { display: flex; align-items: center; gap: 14px; padding: 2px 0 14px; }
.score-num {
  font-size: 20px;
  font-weight: 700;
  line-height: 1;
  color: var(--wh-brand);
  letter-spacing: -1px;
  font-variant-numeric: tabular-nums;
}
.score-cap-main { font-size: 12px; font-weight: 500; color: #6b7180; }
.score-cap-sub { font-size: 12px; color: #667085; margin-top: 2px; }
.dims { display: flex; flex-direction: column; gap: 11px; }
.dim-top { display: flex; align-items: baseline; gap: 8px; margin-bottom: 5px; }
.dim-name { flex: 1; font-size: 12px; color: #3d4351; }
.dim-score { font-size: 12px; font-weight: 600; color: #16181d; }
.dim-score i { font-style: normal; font-weight: 400; font-size: 12px; color: #667085; }
.dim-pct { width: 38px; text-align: right; font-size: 12px; color: #667085; }
.dim-bar { height: 5px; border-radius: 3px; background: #f1f2f6; overflow: hidden; }
.dim-fill { display: block; height: 100%; border-radius: 3px; transition: width .3s ease; }

/* 优化建议 */
.advice-list { margin: 0; padding-left: 18px; }
.advice-list li { font-size: 12px; line-height: 1.85; color: #3d4351; margin-bottom: 4px; }
.advice-list li::marker { color: var(--wh-brand); font-weight: 600; }

/* 跟进小结 */
.summary-text {
  background: #fafbfd;
  border-radius: 8px;
  padding: 10px 12px;
  font-size: 12px;
  line-height: 1.8;
  color: #3d4351;
  white-space: pre-wrap;
  max-height: 200px;
  overflow-y: auto;
}

/* 跟进流水（写入跟进的真实落点） */
.followup-block { margin-top: 10px; border-top: 1px dashed #e8ecf3; padding-top: 10px; }
.followup-head { display: flex; align-items: baseline; gap: 8px; margin-bottom: 8px; }
.followup-title { font-size: 12px; font-weight: 600; color: #1d2733; }
.followup-desc { font-size: 12px; color: #667085; }
.followup-list { display: flex; flex-direction: column; gap: 6px; }
.followup-item { display: flex; align-items: center; gap: 10px; font-size: 12px; background: #f7f9fc; border-radius: 6px; padding: 6px 10px; }
.fu-time { color: #6b7785; }
.fu-type { color: var(--wh-brand-dark); }
.fu-status.ok { color: #106b3a; }
.fu-status.fail { color: #b42318; }
.fu-operator { margin-left: auto; color: #667085; }
.followup-empty { font-size: 12px; color: #667085; padding: 6px 0; }
.followup-foot { margin-top: 8px; font-size: 12px; color: #667085; }

/* 后处理流水线 */
.pc-list { display: flex; flex-direction: column; gap: 8px; }
.pc-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; padding: 8px 10px; border: 1px solid #eaecf0; border-radius: 8px; background: #fafbfd; }
.pc-stage { min-width: 68px; font-size: 12px; font-weight: 600; color: #1d2433; }
.pc-meta { font-size: 12px; color: #667085; }
.pc-actions { margin-left: auto; display: flex; gap: 4px; }
.pc-error { flex-basis: 100%; font-size: 12px; color: #d92d20; line-height: 1.6; }
.pc-tip { font-size: 12px; color: #667085; }

.empty-line {
  padding: 18px 12px;
  text-align: center;
  font-size: 12px;
  line-height: 1.8;
  color: #667085;
  background: #fafbfd;
  border-radius: 8px;
}

/* 保存期设置 */
.retention-pop { display: flex; flex-direction: column; gap: 10px; }
.rp-row { display: flex; align-items: center; justify-content: space-between; font-size: 12px; color: #3d4351; }

.archive-hint {
  font-size: 12px;
  color: #667085;
}
.archive-stat {
  display: flex;
  gap: 26px;
  padding: 10px 12px;
  background: #f8f9fb;
  border-radius: 8px;
  margin-bottom: 12px;
  font-size: 14px;
  color: #606266;
}
.archive-stat b {
  color: #303133;
}

/* 批量操作条 */
.record-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  margin-bottom: 0;
  padding: 8px 12px;
  background: #fff;
  border: 1px solid #e4e7ec;
  border-bottom: none;
  border-radius: 8px 8px 0 0;
  box-shadow: none;
}

.toolbar-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.sel-text {
  font-size: 12px;
  color: #6b7180;

  b {
    color: var(--wh-brand);
    font-weight: 600;
    font-variant-numeric: tabular-nums;
  }
}

.toolbar-tip {
  font-size: 12px;
  line-height: 18px;
  color: #667085;
}
.wh-record-container .table-wrap.record-table-wrap {
  border-top-left-radius: 0;
  border-top-right-radius: 0;
  overflow-x: auto !important;
  overflow-y: hidden;
}
.row-del-btn {
  color: #b42318;
}
.table-footer {
  display: flex;
  justify-content: flex-end;
  padding-top: 12px;
}
.fail-reason {
  margin-top: 2px;
  color: #b42318;
  font-size: 11px;
  line-height: 14px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.archive-stat,
.followup-head,
.followup-item {
  flex-wrap: wrap;
}
@media (max-width: 768px) {
  .record-toolbar {
    align-items: flex-start;
  }
  .toolbar-left {
    flex-wrap: wrap;
  }
  .toolbar-tip {
    width: 100%;
  }
  .archive-jump-tip,
  .audio-meta .retention-mini {
    width: 100%;
    margin-left: 0;
  }
  .sum-tail {
    width: 100%;
    margin-left: 0 !important;
  }
}
  @import "../wh-ui.scss";
</style>

<style lang="scss">
/* 通话详情弹窗：宽体两列，弹窗本体在 body 下，需要非 scoped 样式 */
.call-detail-dialog .el-dialog__body {
  padding: 16px 20px 18px;
}
.call-detail-dialog .el-dialog__header {
  padding: 15px 20px;
  margin-right: 0;
}
.call-detail-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 600;
}
/* AI 分析弹窗：与详情弹窗口径一致 */
.call-ai-dialog .el-dialog__body {
  padding: 16px 20px 18px;
}
.call-ai-dialog .el-dialog__header {
  padding: 15px 20px;
  margin-right: 0;
}
.call-ai-dialog .el-dialog__title {
  font-size: 20px;
  font-weight: 600;
}
</style>
