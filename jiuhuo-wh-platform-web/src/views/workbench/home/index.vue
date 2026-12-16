<template>
  <div class="wh-page">
    <!-- 常驻通话控制条：首屏集中呈现坐席状态、当前对象与高频操作 -->
    <section class="agent-console" :class="'is-' + consolePhase" aria-label="通话控制条">
      <div class="agent-state-block">
        <span class="agent-state-icon"><el-icon><Headset /></el-icon></span>
        <div>
          <span class="console-label">坐席工作台</span>
          <strong class="console-state">{{ consoleStatusText }}</strong>
        </div>
      </div>

      <div class="console-context" aria-live="polite">
        <template v-if="currentCall">
          <strong>{{ currentCall.calleeName || currentCall.calleePhone || '未知联系人' }}</strong>
          <span>{{ currentCall.targetCompany || '未建档号码' }} · {{ currentCall.calleePhone }}</span>
          <span class="console-live-text">{{ phaseText }} {{ callTimerText }}<template v-if="callPhase === 'calling'"> · 请接听回拨座机</template></span>
        </template>
        <template v-else>
          <strong>{{ stats.pendingCount ? `待拨 ${stats.pendingCount} 位联系人` : '当前没有待拨联系人' }}</strong>
          <span>{{ consoleAuthText }}</span>
        </template>
      </div>

      <div class="console-actions">
        <el-button
          v-if="!currentCall"
          type="primary"
          :loading="dialLoading"
          :disabled="!authInfo.canCall || lineBlocked"
          @click="handleDial()"
        ><el-icon><Phone /></el-icon><span>发起外呼</span></el-button>
        <el-button
          v-else
          type="danger"
          :loading="endLoading"
          @click="handleHangup"
        ><el-icon><Phone /></el-icon><span>{{ currentCall.id ? '挂断并结束' : '取消呼叫' }}</span></el-button>
        <el-button
          :disabled="!!currentCall || dialLoading || !pendingList.length || !authInfo.canCall"
          @click="dialNext"
        ><el-icon><Right /></el-icon><span>下一通</span></el-button>
        <el-button v-if="currentCall && currentCall.id" @click="loadContext">
          <el-icon><Refresh /></el-icon><span>刷新状态</span>
        </el-button>
      </div>
    </section>

    <!-- 线路状态条：工作台只展示可用性，不展示成本价 -->
    <section v-if="lineInfo.list.length" class="line-strip" aria-label="线路状态">
      <div class="line-strip-left">
        <span class="line-strip-label">当前线路</span>
        <span v-if="currentLine" class="line-state-dot" :class="'is-' + String(currentLine.state || 'UNKNOWN').toLowerCase()"></span>
        <b v-if="currentLine">{{ currentLine.lineCode }} · {{ currentLine.lineName }}</b>
        <span v-else class="line-strip-muted">未选择线路</span>
        <el-tag v-if="currentLine" size="small" :type="lineStateTagType(currentLine.state)">{{ lineStateText(currentLine.state) }}</el-tag>
        <span v-if="currentLine" class="line-strip-ext">外显 {{ currentLine.defaultNumber || authInfo.displayPhone || '待获取' }}</span>
      </div>
      <div class="line-strip-right">
        <el-select
          v-model="selectedLineId"
          size="small"
          style="width: 230px"
          placeholder="选择线路"
          :disabled="!lineInfo.routingEnabled"
          @change="handleLineChange"
        >
          <el-option
            v-for="l in selectableLines"
            :key="l.id"
            :label="l.lineCode + ' · ' + l.lineName + '（' + lineStateText(l.state) + '）'"
            :value="l.id"
          />
        </el-select>
        <span v-if="!lineInfo.routingEnabled" class="line-strip-muted">选路总开关未开启，线路仅展示</span>
        <span v-else-if="lineBlocked" class="line-strip-warn">当前线路离线，已禁止发起外呼</span>
      </div>
    </section>

    <!-- 顶部统计 -->
    <el-row :gutter="14" class="stat-row">
      <el-col :xs="12" :sm="6">
        <div class="stat-card is-link" @click="goRecordToday()">
          <div class="stat-icon blue"><el-icon><Phone /></el-icon></div>
          <div>
            <div class="stat-num">{{ stats.todayCalls }}</div>
            <div class="stat-label">今日已拨</div>
          </div>
          <span class="stat-go">查看 ›</span>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card is-link" @click="goRecordToday('CONNECTED')">
          <div class="stat-icon green"><el-icon><Connection /></el-icon></div>
          <div>
            <div class="stat-num">{{ stats.connectedCount }}</div>
            <div class="stat-label">今日接通</div>
          </div>
          <span class="stat-go">查看 ›</span>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-icon orange"><el-icon><Clock /></el-icon></div>
          <div>
            <div class="stat-num">{{ stats.avgDuration }}</div>
            <div class="stat-label">平均时长</div>
          </div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="stat-card">
          <div class="stat-icon purple"><el-icon><User /></el-icon></div>
          <div>
            <div class="stat-num">{{ stats.pendingCount }}</div>
            <div class="stat-label">待拨名单</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="12" class="workspace-row">
      <!-- 左侧：快捷拨号 + 待拨名单 -->
      <el-col :xs="24" :lg="14">
        <el-card shadow="never" class="panel">
          <template #header><div class="panel-head">
            <span>快捷拨号</span>
            <span class="panel-head-tags">
              <el-tooltip :content="platform.describe" placement="top">
                <el-tag :type="platform.realCall ? 'success' : 'info'" size="small" class="platform-tag">
                  <el-icon><Connection v-if="platform.realCall" /><Monitor v-else /></el-icon>
                  {{ platform.realCall ? '真实线路' : '联调模式' }} · {{ platform.type }}
                </el-tag>
              </el-tooltip>
              <el-tag v-if="currentLine" :type="lineStateTagType(currentLine.state)" size="small" class="platform-tag">
                <el-icon><Connection /></el-icon>
                线路 {{ currentLine.lineCode }} · {{ lineStateText(currentLine.state) }}
              </el-tag>
              <el-tag v-if="authInfo.displayPhone" type="success" size="small">呼出号码 {{ currentLine && currentLine.defaultNumber ? currentLine.defaultNumber : authInfo.displayPhone }}</el-tag>
              <el-tag v-else type="info" size="small">未获取授权信息</el-tag>
            </span>
          </div></template>
          <el-form size="small" label-width="76px" class="dial-form">
            <div class="dial-grid">
              <div class="dial-main">
                <el-form-item label="呼叫号码" class="phone-item">
                  <el-input
                    v-model="dialForm.calleePhone"
                    placeholder="手机号或带区号固话，自动关联档案"
                    clearable
                    maxlength="20"
                    @input="handlePhoneInput"
                    @blur="matchArchiveByPhone"
                    @keyup.enter="matchArchiveByPhone"
                  >
                    <template #suffix>
                      <el-icon v-if="phoneMatchLoading" class="is-loading"><Loading /></el-icon>
                    </template>
                  </el-input>
                </el-form-item>
                <div class="dial-pair">
                  <el-form-item label="档案归属">
                    <el-select v-model="dialForm.targetType" @change="handleTargetTypeChange">
                      <el-option label="客户" value="CUSTOMER" />
                      <el-option label="供货商" value="SUPPLIER" />
                      <el-option label="承运商" value="CARRIER" />
                      <el-option label="服务商" value="DEALINGS" />
                      <el-option label="单位同事" value="OTHER" />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="关联档案" class="archive-item">
                    <div class="archive-row">
                      <el-select
                        v-model="dialForm.targetId"
                        filterable
                        remote
                        clearable
                        :remote-method="searchArchives"
                        :loading="archiveLoading"
                        :disabled="dialForm.targetType === 'OTHER'"
                        :placeholder="dialForm.targetCompany || '输入档案名称搜索'"
                        style="flex: 1; min-width: 0; width: auto"
                        @change="handleArchiveChange"
                      >
                        <el-option
                          v-for="a in archiveOptions"
                          :key="a.id"
                          :label="archiveLabel(a)"
                          :value="a.id"
                        />
                      </el-select>
                      <button
                        class="contact-link"
                        :class="{ disabled: dialForm.targetType === 'OTHER' }"
                        @click.prevent="openContactPicker"
                      >选择联系人</button>
                    </div>
                  </el-form-item>
                </div>
                <div v-if="showPhoneMatch" class="phone-match">
                  <div class="pm-head">
                    <span class="pm-title"><el-icon><MagicStick /></el-icon>号码智能关联</span>
                    <el-tag v-if="phoneMatchLoading" size="small" type="info">匹配中…</el-tag>
                    <el-tag v-else-if="phoneCandidates.length" size="small" type="success">匹配到 {{ phoneCandidates.length }} 个档案</el-tag>
                    <el-tag v-else size="small" type="warning">号码未建档</el-tag>
                  </div>
                  <div v-if="phoneCandidates.length" class="pm-candidates">
                    <div
                      v-for="c in phoneCandidates"
                      :key="c.archiveType + '-' + c.id"
                      class="pm-item"
                      :class="{ active: isCurrentArchive(c) }"
                      @click="applyMatchedArchive(c)"
                    >
                      <div class="pm-main">
                        <span class="pm-name">{{ c.name }}</span>
                        <el-tag size="mini" effect="plain">{{ archiveTypeText(c.archiveType) }}</el-tag>
                        <span v-if="c.level" class="pm-meta">等级 {{ c.level }}</span>
                        <span v-if="c.code" class="pm-meta">{{ c.code }}</span>
                        <el-tag v-if="isCurrentArchive(c)" size="mini" type="success" effect="dark">已关联</el-tag>
                      </div>
                      <div class="pm-sub">
                        <span v-if="c.contactName">联系人 {{ c.contactName }}</span>
                        <span v-if="c.contactPhone">{{ c.contactPhone }}</span>
                      </div>
                    </div>
                  </div>
                  <div v-if="phoneRecentCalls.length" class="pm-recent">
                    <span class="pm-recent-title">最近外呼</span>
                    <span v-for="r in phoneRecentCalls" :key="r.callId" class="pm-recent-item">
                      {{ formatDateTime(r.callTime) }} · {{ r.callerUserName || '—' }} · {{ statusText(r.status) }}
                      <template v-if="r.durationSec"> · {{ formatDuration(r.durationSec) }}</template>
                    </span>
                  </div>
                  <div v-if="!phoneMatchLoading && !phoneCandidates.length" class="pm-empty">
                    号码未匹配到客户/供货商/承运商档案，将按「公共外呼」记录；可手动修改档案归属。
                  </div>
                </div>
                <div class="dial-actions">
                  <el-button type="primary" :loading="dialLoading" :disabled="!authInfo.canCall || lineBlocked" @click="handleDial()"><el-icon><Phone /></el-icon><span>发起外呼</span></el-button>
                  <el-tag v-if="!authInfo.canCall" type="danger" size="small">未授权，请联系行政管理员开通</el-tag>
                  <div v-if="lastCallError" class="dial-error">{{ lastCallError }}</div>
                </div>
              </div>
              <!-- 右栏：呼叫对象与左侧多行表单垂直居中对齐 -->
              <div class="dial-side">
                <el-form-item label="呼叫对象" class="caller-item">
                  <el-input v-model="dialForm.calleeName" placeholder="呼叫对象姓名" />
                </el-form-item>
              </div>
            </div>
          </el-form>
          <div class="dial-tip">
            回拨至 {{ authInfo.displayPhone || '（未授权）' }}，接听后转呼客户
            <span v-if="authInfo.promptText" class="prompt-tip"> · 接通播放「{{ authInfo.promptText }}」</span>
            <span v-if="!platform.realCall" class="platform-tip"> · 联调模式，不产生真实呼叫</span>
          </div>
        </el-card>

        <el-card shadow="never" class="panel pending-panel" style="margin-top: 14px">
          <template #header><div class="panel-head">
            <span>待拨名单</span>
            <el-button type="text" @click="loadPendingList"><el-icon><Refresh /></el-icon><span>刷新</span></el-button>
          </div></template>
          <el-table v-loading="listLoading" :data="pendingList" size="mini" border max-height="360">
            <el-table-column prop="customerName" label="客户/公司" min-width="150" />
            <el-table-column prop="contactName" label="联系人" width="90" />
            <el-table-column prop="phone" label="电话" width="120" />
            <el-table-column prop="taskName" label="所属任务" min-width="140" />
            <el-table-column prop="dialStatus" label="状态" width="90" align="center">
              <template #default="s">
                <el-tag :type="s.row.dialStatus === 'CONNECTED' ? 'success' : (s.row.dialStatus === 'NO_ANSWER' ? 'danger' : 'info')" size="mini">
                  {{ dialStatusText(s.row.dialStatus) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" align="center">
              <template #default="s">
                <el-button type="primary" size="mini" plain @click="dialFromList(s.row)">拨打</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="!pendingList.length && !listLoading" class="empty-tip">暂无待拨名单</div>
        </el-card>
      </el-col>

      <!-- 右侧：通话中面板 -->
      <el-col :xs="24" :lg="10">
        <el-card shadow="never" class="panel call-panel">
          <template #header><div class="panel-head">
            <span>通话工作台</span>
            <span class="head-state" :class="currentCall ? 'is-' + callPhase : 'is-idle'">
              <i class="state-dot"></i>
              <template v-if="currentCall">{{ phaseText }} · {{ callTimerText }}</template>
              <template v-else>空闲</template>
            </span>
          </div></template>

          <div v-if="!currentCall" class="call-empty">
            <div class="empty-orb">
              <el-icon><Headset /></el-icon>
            </div>
            <div class="empty-title">等待发起外呼</div>
            <p class="empty-desc">从左侧快捷拨号或待拨名单发起，通话对象档案、历史通话与实时转写会在这里同屏呈现</p>
            <div class="empty-flow">
              <span class="flow-node">发起外呼</span>
              <span class="flow-arrow"></span>
              <span class="flow-node">接听转呼</span>
              <span class="flow-arrow"></span>
              <span class="flow-node">通话留痕</span>
            </div>
          </div>

          <div v-else class="call-active">
            <div class="call-hero" :class="'is-' + callPhase">
              <div class="hero-row">
                <div class="hero-avatar">{{ avatarText }}</div>
                <div class="hero-main">
                  <div class="hero-name">{{ currentCall.calleeName || '未知联系人' }}</div>
                  <div class="hero-company">
                    <span class="hero-company-text">{{ currentCall.targetCompany || '未建档号码' }}</span>
                    <span v-if="targetTypeText" class="hero-type">{{ targetTypeText }}</span>
                  </div>
                </div>
                <span class="hero-badge" :class="'is-' + callPhase"><i class="state-dot"></i>{{ phaseText }}</span>
              </div>
              <div class="hero-mid">
                <div class="hero-timer-block">
                  <div class="hero-timer">{{ callTimerText }}</div>
                  <div class="hero-timer-label">{{ callPhase === 'calling' ? '呼叫时长' : '通话时长' }}</div>
                </div>
                <div class="hero-phone-wrap">
                  <span class="hero-phone"><el-icon><Phone /></el-icon>{{ currentCall.calleePhone }}</span>
                  <span v-if="currentCall.callNo" class="hero-no">通话号 {{ currentCall.callNo }}</span>
                </div>
              </div>
            </div>

            <div v-if="context.recordingPrompt" class="notice-bar">
              <el-icon><VideoCamera /></el-icon>
              <span>{{ context.recordingPrompt }}</span>
            </div>

            <div class="call-actions">
              <button class="btn-hangup" :disabled="endLoading" @click="handleHangup">
                <el-icon><Phone /></el-icon>
                <span>{{ currentCall.id ? (endLoading ? '结束中…' : '挂断并结束') : '取消呼叫' }}</span>
              </button>
              <button class="btn-ghost" @click="loadContext">
                <el-icon><Refresh /></el-icon>
                <span>刷新</span>
              </button>
            </div>

            <div class="section-head">
              <span>同档案历史通话</span>
              <em v-if="context.history && context.history.length">{{ context.history.length }} 条</em>
            </div>
            <div v-if="context.history && context.history.length" class="history-list">
              <div v-for="item in context.history" :key="item.id" class="history-item">
                <div class="history-top">
                  <span class="history-time">
                    <i class="history-dot" :class="item.status === 'CONNECTED' ? 'ok' : 'mute'"></i>
                    {{ formatDateTime(item.callTime) }}
                  </span>
                  <el-tag :type="item.status === 'CONNECTED' ? 'success' : 'info'" size="mini" effect="plain">{{ statusText(item.status) }}</el-tag>
                </div>
                <div class="history-body">
                  {{ item.summaryText || '无小结' }}
                </div>
              </div>
            </div>
            <div v-else class="empty-tip small">暂无历史通话记录</div>

            <div class="section-head">
              <span>实时转写</span>
              <span class="live-badge" :class="{ on: callPhase === 'talking' }"><i></i>实时</span>
            </div>
            <div class="live-transcript" :class="{ 'is-waiting': !(context.transcript && context.transcript.fullText) }">
              {{ (context.transcript && context.transcript.fullText) || '转写中，请稍候…' }}
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 从 ERP 写信页「选择联系人」借鉴：选档案 → 选联系人 → 回填被叫号码 -->
    <ContactPicker
      v-model="contactPickerVisible"
      :default-type="dialForm.targetType"
      @confirm="handleContactPicked"
    />
  </div>
</template>

<script>
import {
  startCallAPI,
  endCallAPI,
  getCallContextAPI,
  getWhCallRecordPageAPI,
  getWhTaskPageAPI,
  getWhTaskCustomersAPI,
  getWhPhoneAuthStatisticsAPI,
  getWhCurrentAuthAPI,
  getWhCallPlatformAPI,
  getWhSelectorArchivesAPI,
  getWhArchiveByPhoneAPI
} from '@/api/wh'
import { getMyLinesAPI, selectMyLineAPI } from '@/api/wh/line'
import ContactPicker from './components/ContactPicker.vue'

export default {
  name: 'WhWorkbench',
  components: { ContactPicker },
  data() {
    return {
      stats: { todayCalls: 0, connectedCount: 0, avgDuration: '00:00', pendingCount: 0 },
      authInfo: { displayPhone: '', promptText: '', canCall: null },
      authLoaded: false,
      authLoadFailed: false,
      platform: { type: 'MOCK', describe: '', realCall: false, configured: false },
      // 线路状态：只展示可用性与外显，不展示成本
      lineInfo: { routingEnabled: false, list: [] },
      selectedLineId: '',
      dialForm: {
        calleePhone: '',
        calleeName: '',
        targetCompany: '',
        targetType: 'CUSTOMER',
        targetId: ''
      },
      dialLoading: false,
      // 最近一次外呼失败原因：留在面板上，避免只靠 2 秒 toast
      lastCallError: '',
      archiveOptions: [],
      archiveLoading: false,
      // 号码智能关联：输入号码后自动匹配 ERP 档案
      phoneMatch: null,
      phoneMatchLoading: false,
      phoneMatchTimer: null,
      contactPickerVisible: false,
      listLoading: false,
      pendingList: [],
      currentCall: null,
      context: {},
      callTimer: null,
      contextTimer: null,
      previewTimer: null,
      callSeconds: 0,
      lastPickedPhone: '',
      endLoading: false
    }
  },
  computed: {
    callTimerText() {
      const m = Math.floor(this.callSeconds / 60)
      const s = this.callSeconds % 60
      return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
    },
    // 通话阶段：取后端通话记录状态，没有状态时按已发起视为呼叫中
    callPhase() {
      const status = (this.context.call && this.context.call.status) || 'DIALING'
      if (status === 'CONNECTED') return 'talking'
      if (['NO_ANSWER', 'BUSY', 'INVALID', 'FAILED', 'CANCELLED'].indexOf(status) >= 0) return 'ended'
      return 'calling'
    },
    phaseText() {
      const map = { calling: '呼叫中', talking: '通话中', ended: '已结束' }
      return map[this.callPhase] || '呼叫中'
    },
    consolePhase() {
      if (this.currentCall) return this.callPhase
      if (!this.authLoaded) return 'loading'
      if (this.authLoadFailed) return 'unknown'
      return this.authInfo.canCall ? 'ready' : 'offline'
    },
    consoleStatusText() {
      if (this.currentCall) return this.phaseText
      if (!this.authLoaded) return '检测中'
      if (this.authLoadFailed) return '授权未知'
      return this.authInfo.canCall ? '就绪' : '未授权'
    },
    consoleAuthText() {
      if (!this.authLoaded) return '正在核验坐席授权…'
      if (this.authLoadFailed) return '授权状态获取失败，请刷新重试'
      return this.authInfo.canCall
        ? `线路就绪 · 呼出号码 ${this.authInfo.displayPhone || '待获取'}`
        : '外呼授权未开通，请联系管理员'
    },
    avatarText() {
      if (!this.currentCall) return ''
      const name = this.currentCall.calleeName || ''
      if (name) return name.slice(0, 1)
      const phone = this.currentCall.calleePhone || ''
      return phone.slice(-4, -2) || '呼'
    },
    targetTypeText() {
      const map = {
        CUSTOMER: '客户',
        SUPPLIER: '供货商',
        CARRIER: '承运商',
        DEALINGS: '服务商',
        LOGISTICS: '承运商',
        OTHER: '单位同事'
      }
      return map[(this.currentCall && this.currentCall.targetType) || ''] || ''
    },
    phoneCandidates() {
      return (this.phoneMatch && this.phoneMatch.candidates) || []
    },
    phoneRecentCalls() {
      return (this.phoneMatch && this.phoneMatch.recentCalls) || []
    },
    showPhoneMatch() {
      if (this.phoneMatchLoading) return true
      if (!this.phoneMatch) return false
      return this.phoneCandidates.length > 0 || this.phoneRecentCalls.length > 0
    },
    currentLine() {
      return this.lineInfo.list.find(l => String(l.id) === String(this.selectedLineId))
        || this.lineInfo.list.find(l => l.current)
        || this.lineInfo.list[0]
        || null
    },
    lineBlocked() {
      return !!this.currentLine && this.currentLine.state === 'OFFLINE'
    },
    selectableLines() {
      return this.lineInfo.list.filter(l => l.status === 1)
    }
  },
  watch: {
    // 号码被手动改写后，原联系人/档案已不对应，清空避免带着别人的信息拨出去
    'dialForm.calleePhone'(val) {
      if (!this.dialForm.targetId || !this.lastPickedPhone) return
      if (String(val || '').trim() === String(this.lastPickedPhone).trim()) return
      this.dialForm.targetId = ''
      this.dialForm.targetCompany = ''
      this.dialForm.calleeName = ''
      this.lastPickedPhone = ''
      this.$message.info('号码已修改，已清空原联系人/档案信息')
    }
  },
  created() {
    this.fillFromQuery()
    this.loadPlatform()
    this.loadMyLines()
    this.loadArchives('')
    this.loadStats()
    this.loadPendingList()
  },
  beforeDestroy() {
    this.clearTimer()
    this.clearPreviewTimer()
  },
  methods: {
    // 当前线路平台状态（联调 / 真实线路）
    async loadPlatform() {
      try {
        const res = await getWhCallPlatformAPI()
        this.platform = res.data || this.platform
      } catch (e) {
        // 平台状态接口不可用时保持默认联调模式
      }
    },
    // 线路状态：只读可用线路，不展示成本价
    async loadMyLines() {
      try {
        const res = await getMyLinesAPI()
        if (res.code === 200 && res.data) {
          this.lineInfo = {
            routingEnabled: !!res.data.routingEnabled,
            list: res.data.lines || []
          }
          const current = this.lineInfo.list.find(l => l.current) || this.lineInfo.list[0]
          this.selectedLineId = current ? String(current.id) : ''
        }
      } catch (e) {
        // 线路接口不可用时保持空状态，不影响原有拨号
      }
    },
    async handleLineChange(lineId) {
      try {
        const res = await selectMyLineAPI({ lineId })
        if (res.code === 200) {
          this.$message.success('已切换当前线路')
          await this.loadMyLines()
        }
      } catch (e) {
        this.selectedLineId = this.currentLine ? String(this.currentLine.id) : ''
      }
    },
    lineStateText(v) {
      const map = { HEALTHY: '健康', DEGRADED: '降级', OFFLINE: '离线', UNKNOWN: '未探测', RECOVERING: '恢复中' }
      return map[v] || '未探测'
    },
    lineStateTagType(v) {
      const map = { HEALTHY: 'success', DEGRADED: 'warning', OFFLINE: 'danger', RECOVERING: 'warning' }
      return map[v] || 'info'
    },
    // 从档案页「拨打」入口带入参数：/wh/workbench?targetType=CUSTOMER&targetId=..&phone=..&name=..&company=..
    fillFromQuery() {
      const q = this.$route.query || {}
      if (!q.phone && !q.targetId) return
      this.dialForm.calleePhone = q.phone || ''
      this.dialForm.calleeName = q.name ? decodeURIComponent(q.name) : ''
      this.dialForm.targetCompany = q.company ? decodeURIComponent(q.company) : ''
      this.dialForm.targetType = q.targetType || 'CUSTOMER'
      this.dialForm.targetId = q.targetId || ''
      this.lastPickedPhone = this.dialForm.calleePhone
      this.$message.info('已带入档案信息，确认后点击「发起外呼」')
    },
    // 档案下拉：按档案归属类型加载，支持远程搜索
    loadArchives(keyword) {
      if (this.dialForm.targetType === 'OTHER') {
        this.archiveOptions = []
        return
      }
      this.archiveLoading = true
      getWhSelectorArchivesAPI({ type: this.dialForm.targetType, keyword: keyword || '' })
        .then(res => {
          if (res.code === 200) {
            this.archiveOptions = res.data || []
          }
        })
        .catch(() => {
          // 档案服务不可用（ERP 未启动）时保持下拉为空，不再反复弹全局错误
          this.archiveOptions = []
        })
        .finally(() => {
          this.archiveLoading = false
        })
    },
    searchArchives(keyword) {
      this.loadArchives(keyword)
    },
    handleTargetTypeChange() {
      this.dialForm.targetId = ''
      this.dialForm.targetCompany = ''
      this.loadArchives('')
    },
    handleArchiveChange(id) {
      const archive = this.archiveOptions.find(a => String(a.id) === String(id))
      if (!archive) return
      this.dialForm.targetCompany = archive.name
      // 优先带出档案默认联系人与手机号，直接填到被叫号码
      if (archive.contactName) {
        this.dialForm.calleeName = archive.contactName
      } else if (!this.dialForm.calleeName) {
        this.dialForm.calleeName = archive.shortName || archive.name
      }
      if (archive.contactPhone) {
        this.dialForm.calleePhone = archive.contactPhone
        this.lastPickedPhone = archive.contactPhone
      }
    },
    archiveLabel(a) {
      const extra = [a.contactName, a.contactPhone].filter(Boolean).join(' ')
      return a.name + (extra ? '（' + extra + '）' : '') + (a.code ? ' ' + a.code : '')
    },
    /** 输入号码时防抖匹配档案：7 位以上有效数字才触发，避免中途误匹配 */
    handlePhoneInput(val) {
      if (this.phoneMatchTimer) {
        clearTimeout(this.phoneMatchTimer)
        this.phoneMatchTimer = null
      }
      const digits = String(val || '').replace(/\D/g, '')
      if (digits.length < 7) {
        this.phoneMatch = null
        return
      }
      this.phoneMatchTimer = setTimeout(() => this.matchArchiveByPhone(), 450)
    },
    /** 按号码反查档案 + 最近外呼；未手动指定档案时自动带出第一条 */
    async matchArchiveByPhone() {
      if (this.phoneMatchTimer) {
        clearTimeout(this.phoneMatchTimer)
        this.phoneMatchTimer = null
      }
      const digits = String(this.dialForm.calleePhone || '').replace(/\D/g, '')
      if (digits.length < 7) {
        this.phoneMatch = null
        return
      }
      if (this.phoneMatch && this.phoneMatch.phone === digits) {
        return
      }
      this.phoneMatchLoading = true
      try {
        const res = await getWhArchiveByPhoneAPI({ phone: digits })
        if (res.code === 200) {
          this.phoneMatch = res.data || { phone: digits, candidates: [], recentCalls: [] }
          if (!this.dialForm.targetId && this.phoneCandidates.length) {
            this.applyMatchedArchive(this.phoneCandidates[0], true)
          }
        }
      } catch (e) {
        // 匹配失败不打断拨号，保持手填
      } finally {
        this.phoneMatchLoading = false
      }
    },
    applyMatchedArchive(item, silent) {
      if (!item) return
      const typeMap = { CUSTOMER: 'CUSTOMER', SUPPLIER: 'SUPPLIER', CARRIER: 'CARRIER' }
      this.dialForm.targetType = typeMap[item.archiveType] || 'CUSTOMER'
      this.dialForm.targetId = String(item.id)
      this.dialForm.targetCompany = item.name || ''
      if (item.contactName) {
        this.dialForm.calleeName = item.contactName
      } else if (!this.dialForm.calleeName) {
        this.dialForm.calleeName = item.shortName || item.name || ''
      }
      // 档案下拉补一条，避免下拉框显示成 id
      if (!this.archiveOptions.some(a => String(a.id) === String(item.id))) {
        this.archiveOptions = [{
          id: item.id,
          name: item.name,
          code: item.code,
          contactName: item.contactName,
          contactPhone: item.contactPhone
        }].concat(this.archiveOptions)
      }
      this.lastPickedPhone = this.dialForm.calleePhone
      if (!silent) {
        this.$message.success(`已关联档案「${item.name}」`)
      }
    },
    isCurrentArchive(item) {
      return !!item && String(this.dialForm.targetId) === String(item.id)
    },
    archiveTypeText(type) {
      const map = { CUSTOMER: '客户', SUPPLIER: '供货商', CARRIER: '承运商', LOGISTICS: '承运商', DEALINGS: '服务商', OTHER: '单位同事' }
      return map[type] || '档案'
    },
    formatDuration(sec) {
      const total = Number(sec) || 0
      const m = Math.floor(total / 60)
      const s = total % 60
      return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
    },
    // 统计卡跳转：今日通话记录，可带状态限定
    goRecordToday(status) {
      const query = { today: '1' }
      if (status) query.status = status
      this.$router.push({ name: 'WhRecord', query })
    },
    openContactPicker() {
      this.contactPickerVisible = true
    },
    /**
     * 选择联系人结果回填：档案归属、关联档案、联系人、被叫号码一次性带过来
     */
    handleContactPicked(payload) {
      if (!payload) {
        return
      }
      this.dialForm.targetType = payload.type
      this.dialForm.targetId = payload.archiveId
      this.dialForm.targetCompany = payload.archiveName || ''
      this.dialForm.calleeName = payload.contactName || ''
      this.dialForm.calleePhone = payload.phone || ''
      this.lastPickedPhone = this.dialForm.calleePhone
      // 弹窗里选中的档案可能不在下拉当前选项里，补一条，避免下拉显示成空值
      if (!this.archiveOptions.some(a => String(a.id) === String(payload.archiveId))) {
        this.archiveOptions = [{
          id: payload.archiveId,
          name: payload.archiveName,
          code: payload.archiveCode,
          contactName: payload.contactName,
          contactPhone: payload.phone
        }].concat(this.archiveOptions)
      }
      this.$message.success('已填入 ' + (payload.contactName || '联系人') + ' 的号码 ' + payload.phone)
    },
    formatDateTime(time) {
      if (!time) return '-'
      const d = new Date(time)
      const pad = n => String(n).padStart(2, '0')
      return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
    },
    statusText(status) {
      // 与通话记录页共用同一套口径：INVALID 表示平台拒绝/号码无效，统一显示「呼叫失败」
      const map = { DIALING: '通话中', CONNECTED: '已接通', NO_ANSWER: '未接通', BUSY: '占线', INVALID: '呼叫失败' }
      return map[status] || status || '-'
    },
    dialStatusText(status) {
      const map = { PENDING: '待拨', DIALING: '拨打中', CONNECTED: '已接通', NO_ANSWER: '未接通', FAILED: '失败' }
      return map[status] || status || '待拨'
    },
    async loadStats() {
      const today = new Date()
      today.setHours(0, 0, 0, 0)
      const tomorrow = new Date(today.getTime() + 24 * 3600 * 1000)
      try {
        const res = await getWhCallRecordPageAPI({
          startTime: today, endTime: tomorrow, pageNum: 1, pageSize: 200
        })
        if (res.code === 200) {
          const records = res.data.records || []
          const connected = records.filter(r => r.status === 'CONNECTED')
          const totalDuration = connected.reduce((sum, r) => sum + (r.durationSec || 0), 0)
          this.stats.todayCalls = records.length
          this.stats.connectedCount = connected.length
          const avg = connected.length ? Math.floor(totalDuration / connected.length) : 0
          this.stats.avgDuration = `${String(Math.floor(avg / 60)).padStart(2, '0')}:${String(avg % 60).padStart(2, '0')}`
        }
      } catch (e) {
        // 统计失败不影响工作台使用
      }
      getWhPhoneAuthStatisticsAPI().then(res => {
        if (res.code === 200) {
          // 借用统计接口获取授权总量，具体外显号在发起外呼时由后端返回
          this.stats.pendingCount = this.pendingList.length
        }
      }).catch(() => {})
      // 需求 F2 / 4.1：取当前登录人的外显号码与启用状态，未授权不允许拨打
      getWhCurrentAuthAPI().then(res => {
        if (res.code === 200 && res.data) {
          this.authInfo = {
            displayPhone: res.data.displayPhone || '',
            promptText: res.data.promptText || '',
            canCall: !!res.data.canCall
          }
          this.authLoadFailed = false
        } else {
          this.authLoadFailed = true
        }
        this.authLoaded = true
      }).catch(() => {
        this.authLoadFailed = true
        this.authLoaded = true
      })
    },
    async loadPendingList() {
      this.listLoading = true
      try {
        const res = await getWhTaskPageAPI({ pageNum: 1, pageSize: 20 })
        if (res.code !== 200) return
        const tasks = (res.data.records || []).filter(t => t.status !== 'CLOSED')
        const list = []
        for (const task of tasks.slice(0, 5)) {
          const custRes = await getWhTaskCustomersAPI(task.id)
          if (custRes.code === 200 && Array.isArray(custRes.data)) {
            custRes.data.forEach(c => {
              if ((!c.dialStatus || c.dialStatus === 'PENDING') && list.length < 30) {
                list.push({ ...c, taskName: task.taskName })
              }
            })
          }
          if (list.length >= 30) break
        }
        this.pendingList = list
        this.stats.pendingCount = list.length
      } finally {
        this.listLoading = false
      }
    },
    dialFromList(row) {
      this.dialForm.calleePhone = row.phone
      this.dialForm.calleeName = row.contactName
      this.dialForm.targetCompany = row.customerName
      this.dialForm.targetType = row.sourceType === 'SUPPLIER' ? 'SUPPLIER' : 'CUSTOMER'
      // 优先用档案下拉里的真实 ID 回填，避免列表返回的雪花 ID 精度丢失
      const matched = this.archiveOptions.find(a => a.name === row.customerName)
      this.dialForm.targetId = matched ? matched.id : (row.sourceId || '')
      this.lastPickedPhone = row.phone || ''
      this.loadArchives('')
      this.handleDial(row)
    },
    dialNext() {
      if (this.currentCall || !this.pendingList.length) return
      this.dialFromList(this.pendingList[0])
    },
    async handleDial(row, forceRestricted) {
      if (this.lineBlocked) {
        this.$message.error('当前线路 ' + (this.currentLine.lineCode || '') + ' 已离线，请切换线路后再发起外呼')
        return
      }
      if (!this.authInfo.canCall) {
        const message = this.authLoadFailed
          ? '坐席授权状态获取失败，请刷新页面重试'
          : '当前账号未开通外呼授权，请联系行政管理员在「电话授权」中启用'
        this.$message.error(message)
        return
      }
      if (!this.dialForm.calleePhone) {
        this.$message.warning('请输入呼叫号码')
        return
      }
      // 号码格式前置校验：与后端 normalizePhone 口径一致，脏号码不发起请求
      const digits = String(this.dialForm.calleePhone).replace(/[\s\-()（）]/g, '').replace(/^(\+86|0086|86)/, '')
      const validPhone = /^1[3-9]\d{9}$/.test(digits) || /^0\d{9,11}$/.test(digits) || /^[48]00\d{7}$/.test(digits)
      if (!validPhone) {
        this.lastCallError = '号码格式不正确，请输入 11 位手机号或带区号固话'
        this.$message.warning(this.lastCallError)
        return
      }
      this.lastCallError = ''
      this.dialLoading = true
      // 先进入「呼叫中」视觉：即使接口报错/超时，右侧面板也先展示，至少 3 秒后再回空闲
      this.enterDialingPreview()
      const dialStartedAt = Date.now()
      try {
        const payload = {
          calleePhone: this.dialForm.calleePhone,
          calleeName: this.dialForm.calleeName,
          targetCompany: this.dialForm.targetCompany,
          targetType: this.dialForm.targetType,
          targetId: this.dialForm.targetId || null,
          taskCustomerId: row ? row.id : null,
          lineId: this.lineInfo.routingEnabled && this.currentLine ? this.currentLine.id : null,
          forceRestricted: forceRestricted === true
        }
        const res = await startCallAPI(payload)
        if (res.code === 200) {
          this.currentCall = {
            id: res.data.callId,
            callNo: res.data.callNo,
            calleeName: this.dialForm.calleeName,
            calleePhone: this.dialForm.calleePhone,
            targetCompany: this.dialForm.targetCompany,
            targetType: this.dialForm.targetType,
            pending: false
          }
          this.clearPreviewTimer()
          this.authInfo.displayPhone = res.data.displayPhone
          this.authInfo.promptText = res.data.recordingPrompt
          this.startTimer()
          this.loadContext()
          this.loadPendingList()
          this.$notify({
            title: res.data.realCall ? '真实线路外呼已发起' : '外呼已发起（联调模式）',
            message: (res.data.platformMessage ? res.data.platformMessage + '；' : '')
              + `平台将先呼叫 ${res.data.displayPhone}，接听后转呼 ${res.data.calleePhone}`,
            type: 'success',
            duration: 5000
          })
        } else {
          this.lastCallError = res.msg || '外呼发起失败，请稍后重试'
          this.exitDialingPreview(dialStartedAt)
        }
      } catch (e) {
        // 受限电话提醒：策略为「提醒后可强制拨」时由坐席二次确认后带 forceRestricted 重发
        if (e && e.code === 4604) {
          this.exitDialingPreview(dialStartedAt)
          this.lastCallError = e.message || '该号码在受限电话名单中'
          this.$confirm(e.message || '该号码在受限电话名单中，确认继续外呼？', '受限电话提醒', {
            confirmButtonText: '仍要拨打',
            cancelButtonText: '取消呼叫',
            type: 'warning'
          })
            .then(() => this.handleDial(row, true))
            .catch(() => {})
          return
        }
        // 失败提示：startCallAPI 走 silent，这里按业务码自行提示
        const message = (e && (e.message || (e.body && e.body.msg) || e.msg)) || '外呼发起失败，请检查网络或线路配置'
        this.lastCallError = message
        this.$message.error(message)
        this.exitDialingPreview(dialStartedAt)
      } finally {
        this.dialLoading = false
      }
    },
    // 呼叫中占位态：先把目标与被叫号码显示出来，计时从 0 开始走
    enterDialingPreview() {
      this.clearTimer()
      this.clearPreviewTimer()
      this.context = {}
      this.callSeconds = 0
      this.currentCall = {
        id: null,
        callNo: '',
        calleeName: this.dialForm.calleeName,
        calleePhone: this.dialForm.calleePhone,
        targetCompany: this.dialForm.targetCompany,
        targetType: this.dialForm.targetType,
        pending: true
      }
      this.startTimer(false)
    },
    // 结束占位态：从点击起算，至少展示 3 秒呼叫中，再回到空闲
    exitDialingPreview(startedAt) {
      this.clearPreviewTimer()
      const remain = Math.max(0, 3000 - (Date.now() - startedAt))
      this.previewTimer = setTimeout(() => {
        if (this.currentCall && this.currentCall.pending) {
          this.clearTimer()
          this.currentCall = null
          this.context = {}
          this.callSeconds = 0
        }
        this.previewTimer = null
      }, remain)
    },
    clearPreviewTimer() {
      if (this.previewTimer) {
        clearTimeout(this.previewTimer)
        this.previewTimer = null
      }
    },
    startTimer(withContext = true) {
      this.clearTimer()
      this.callTimer = setInterval(() => {
        this.callSeconds += 1
      }, 1000)
      // 拿到真实通话 id 后才轮询上下文：状态胶囊与实时转写随之更新
      if (withContext) {
        this.contextTimer = setInterval(() => {
          this.loadContext()
        }, 4000)
      }
    },
    clearTimer() {
      if (this.callTimer) {
        clearInterval(this.callTimer)
        this.callTimer = null
      }
      if (this.contextTimer) {
        clearInterval(this.contextTimer)
        this.contextTimer = null
      }
    },
    loadContext() {
      if (!this.currentCall || !this.currentCall.id) return
      getCallContextAPI(this.currentCall.id).then(res => {
        if (res.code === 200) {
          this.context = res.data
        }
      })
    },
    handleHangup() {
      if (!this.currentCall) return
      // 还在呼叫中占位态（尚未拿到通话 id）：直接取消，不走结束接口
      if (!this.currentCall.id) {
        this.clearTimer()
        this.clearPreviewTimer()
        this.currentCall = null
        this.context = {}
        this.callSeconds = 0
        this.$message.info('已取消本次呼叫')
        return
      }
      this.endLoading = true
      const duration = this.callSeconds > 0 ? this.callSeconds : 1
      endCallAPI(this.currentCall.id, {
        durationSec: duration,
        status: 'CONNECTED',
        recordingUrl: 'https://demo-recording.local/' + this.currentCall.callNo + '.mp3'
      }).then(res => {
        if (res.code === 200) {
          this.$message.success(`通话已结束，时长 ${duration} 秒，费用 ¥${Number(res.data.fee || 0).toFixed(2)}`)
          this.clearTimer()
          this.currentCall = null
          this.context = {}
          this.dialForm.calleePhone = ''
          this.loadStats()
          this.loadPendingList()
        } else {
          this.$message.error(res.msg || '结束通话失败')
        }
      }).finally(() => {
        this.endLoading = false
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.agent-console {
  position: sticky;
  top: 0;
  z-index: 20;
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 16px;
  min-height: 72px;
  margin-bottom: 12px;
  padding: 12px 16px;
  border: 1px solid #dcd9fa;
  border-left: 4px solid var(--wh-brand);
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 2px 8px rgba(29, 36, 51, 0.06);

  &.is-talking {
    border-color: #cde8d6;
    border-left-color: #106b3a;
  }

  &.is-calling,
  &.is-unknown {
    border-color: #ead3a8;
    border-left-color: #875100;
  }

  &.is-offline {
    border-color: #efc5c0;
    border-left-color: #b42318;
  }
}
.agent-state-block {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 128px;
}
.agent-state-icon {
  width: 36px;
  height: 36px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: var(--wh-brand-soft);
  color: var(--wh-brand-dark);
  font-size: 20px;

  .is-talking & {
    background: #eaf6ee;
    color: #106b3a;
  }
  .is-calling &,
  .is-unknown & {
    background: #fff4df;
    color: #875100;
  }
  .is-offline & {
    background: #fff0ee;
    color: #b42318;
  }
}
.console-label {
  display: block;
  color: #667085;
  font-size: 12px;
  line-height: 18px;
}
.console-state {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #1d2433;
  font-size: 20px;
  line-height: 28px;

  &::before {
    content: '';
    width: 8px;
    height: 8px;
    flex: 0 0 8px;
    border-radius: 50%;
    background: var(--wh-brand);
  }

  .is-talking & { color: #106b3a; }
  .is-talking &::before { background: #106b3a; }
  .is-calling &,
  .is-unknown & { color: #875100; }
  .is-calling &::before,
  .is-unknown &::before { background: #875100; }
  .is-offline & { color: #b42318; }
  .is-offline &::before { background: #b42318; }
}
.console-context {
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-width: 0;
  color: #667085;
  font-size: 12px;
  line-height: 18px;

  strong {
    color: #1d2433;
    font-size: 14px;
    line-height: 20px;
    overflow-wrap: anywhere;
  }

  span {
    overflow-wrap: anywhere;
  }
}
.console-live-text {
  color: var(--wh-brand-dark);
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}
.console-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;

  :deep(.el-button) {
    margin-left: 0;
  }

  :deep(.el-button--danger) {
    border-color: #b42318;
    background: #b42318;
    color: #ffffff;

    &:hover,
    &:focus {
      border-color: #932017;
      background: #932017;
      color: #ffffff;
    }
  }
}
.workspace-row {
  align-items: stretch;
  :deep(.el-col) {
    display: flex;
    flex-direction: column;
  }
  :deep(.el-col > .panel:last-child) {
    flex: 1;
  }
}
.stat-row {
  margin-bottom: 14px;
}
.stat-card {
  display: flex;
  align-items: center;
  background: #fff;
  border-radius: 8px;
  padding: 16px 18px;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.05);
}
.stat-card.is-link {
  cursor: pointer;
  transition: box-shadow 0.2s, transform 0.2s;

  &:hover {
    box-shadow: 0 4px 16px rgba(0, 0, 0, 0.09);
    transform: translateY(-1px);
  }
}
.stat-go {
  margin-left: auto;
  font-size: 12px;
  color: var(--wh-brand, #2563eb);
  white-space: nowrap;
}
.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  margin-right: 14px;
}
.stat-icon.blue { background: var(--wh-brand-soft); color: var(--wh-brand-dark); }
.stat-icon.green { background: #eaf6ee; color: #106b3a; }
.stat-icon.orange { background: #fff4df; color: #875100; }
.stat-icon.purple { background: #edf4f5; color: #176b73; }
.stat-num {
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}
.stat-label {
  font-size: 12px;
  color: #667085;
  margin-top: 2px;
}
.panel {
  border-radius: 8px;
}
.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  color: #303133;

  > span:first-child {
    flex-shrink: 0;
    white-space: nowrap;
  }
}
.panel-head-tags {
  display: inline-flex;
  align-items: center;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}
.platform-tag {
  cursor: default;
}
/* 快捷拨号：统一 label 宽度，三列栅格「上三下二」，标签与输入框左缘对齐 */
.dial-form :deep(.el-form-item) {
  margin-bottom: 0;
}
.dial-form :deep(.el-form-item__label) {
  padding-right: 10px;
  color: #3d4351;
  font-weight: 400;
}
/* 快捷拨号：左栏堆叠表单，右栏「呼叫对象」垂直居中，两栏整体上下对齐 */
.dial-grid {
  display: flex;
  align-items: stretch;
  gap: 12px 18px;
}
.dial-main {
  flex: 1 1 auto;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.dial-pair {
  display: grid;
  grid-template-columns: minmax(0, 220px) minmax(0, 1fr);
  gap: 12px 18px;
  align-items: center;
}
.dial-side {
  flex: 0 0 260px;
  display: flex;
  align-items: center;
}
.dial-side .caller-item {
  width: 100%;
}
.dial-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  min-height: 32px;
}
.dial-error {
  flex: 1 1 100%;
  padding: 6px 10px;
  border: 1px solid #fecdca;
  border-radius: 6px;
  background: #fef3f2;
  color: #b42318;
  font-size: 12px;
  line-height: 18px;
}
/* 号码智能关联档案卡片：占满拨号区整行 */
.phone-match {
  padding: 10px 12px;
  border: 1px dashed #d7d5f7;
  border-radius: 8px;
  background: linear-gradient(180deg, #f8f7ff 0%, #fbfbff 100%);
}
.pm-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.pm-title {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  font-weight: 600;
  color: var(--wh-brand-dark);
}
.pm-candidates {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.pm-item {
  padding: 6px 10px;
  border: 1px solid #e6e4f8;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}
.pm-item:hover {
  border-color: var(--wh-brand);
  box-shadow: 0 2px 8px rgba(91, 84, 232, 0.12);
}
.pm-item.active {
  border-color: var(--wh-brand);
  background: #f6f5ff;
}
.pm-main {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #1d2939;
}
.pm-name {
  font-weight: 600;
}
.pm-meta {
  color: #667085;
  font-size: 12px;
}
.pm-sub {
  display: flex;
  gap: 12px;
  margin-top: 2px;
  color: #667085;
  font-size: 12px;
}
.pm-recent {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed #e6e4f8;
  font-size: 12px;
  color: #667085;
}
.pm-recent-title {
  font-weight: 600;
  color: #475467;
}
.pm-empty {
  font-size: 12px;
  color: #b26a00;
  line-height: 18px;
}
@media (max-width: 1400px) {
  .dial-side {
    flex-basis: 220px;
  }
  .dial-pair {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 768px) {
  .dial-grid {
    flex-direction: column;
  }
  .dial-side {
    flex-basis: auto;
  }
}
/* 关联档案 + 选择联系人：对齐 ERP 写信页收件人后的「选择联系人」小链接 */
.archive-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.contact-link {
  border: none;
  background: transparent;
  padding: 0 2px;
  font-size: 12px;
  color: var(--wh-brand);
  cursor: pointer;
  white-space: nowrap;
}
.contact-link:hover {
  text-decoration: underline;
}
.contact-link.disabled {
  color: #c0c4cc;
  cursor: not-allowed;
  text-decoration: none;
}
.dial-tip {
  font-size: 12px;
  color: #667085;
  line-height: 1.8;
  background: #f8f9fb;
  border-radius: 6px;
  padding: 10px 12px;
}
.prompt-tip {
  display: block;
  color: #875100;
}
.platform-tip {
  display: block;
  color: var(--wh-brand-dark);
}
.call-panel {
  min-height: 620px;
}

/* ---------- 头部状态胶囊 ---------- */
.head-state {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;

  &.is-idle {
    background: #f2f3f7;
    color: #667085;
    border: 1px solid #e9ebf1;
  }
  &.is-calling {
    background: #fdf3e3;
    color: #875100;
    border: 1px solid #f3e5cd;
  }
  &.is-talking {
    background: #e9f8ef;
    color: #106b3a;
    border: 1px solid #cdeeda;
  }
  &.is-ended {
    background: #f2f3f7;
    color: #7b8090;
    border: 1px solid #e9ebf1;
  }
}
.state-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  opacity: 0.9;
  flex-shrink: 0;
}
.head-state.is-calling .state-dot,
.head-state.is-talking .state-dot,
.hero-badge.is-calling .state-dot,
.hero-badge.is-talking .state-dot {
  animation: wh-pulse 1.6s ease-in-out infinite;
}
@keyframes wh-pulse {
  0%, 100% { transform: scale(1); opacity: 0.9; }
  50% { transform: scale(1.4); opacity: 0.4; }
}

/* ---------- 空闲态 ---------- */
.call-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
  padding: 52px 20px 44px;
  color: #667085;

  .empty-orb {
    width: 76px;
    height: 76px;
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    background: var(--wh-brand-soft);
    box-shadow: none;
    color: var(--wh-brand);
    font-size: 20px;
  }
  .empty-title {
    margin-top: 18px;
    font-size: 14px;
    font-weight: 600;
    color: #16181d;
  }
  .empty-desc {
    margin: 8px 0 0;
    max-width: 330px;
    font-size: 12px;
    line-height: 1.8;
    color: #667085;
  }
  .empty-flow {
    margin-top: 22px;
    max-width: 100%;
    box-sizing: border-box;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 9px 14px;
    background: #fafbfc;
    border: 1px solid #f0f2f7;
    border-radius: 12px;
  }
  .flow-node {
    font-size: 12px;
    color: #7b8090;
    white-space: nowrap;
  }
  .flow-arrow {
    width: 14px;
    height: 1px;
    background: #d8dce6;
    position: relative;
    font-size: 0;
    flex-shrink: 0;

    &::after {
      content: '';
      position: absolute;
      right: 0;
      top: -2px;
      width: 5px;
      height: 5px;
      border-top: 1px solid #d8dce6;
      border-right: 1px solid #d8dce6;
      transform: rotate(45deg);
    }
  }
}

/* ---------- 通话主卡 ---------- */
.call-hero {
  border-radius: 14px;
  padding: 16px 16px 12px;
  border: 1px solid #e6e3fb;
  background: #f8f7ff;

  &.is-talking {
    border-color: #d5eedd;
    background: #f3faf5;
  }
  &.is-ended {
    border-color: #e9ebf1;
    background: #f8f9fb;
  }
}
.hero-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}
.hero-avatar {
  width: 46px;
  height: 46px;
  flex: 0 0 46px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
  font-weight: 600;
  color: #fff;
  background: var(--wh-brand);
  box-shadow: none;
}
.call-hero.is-talking .hero-avatar {
  background: #106b3a;
  box-shadow: none;
}
.hero-main {
  flex: 1;
  min-width: 0;
}
.hero-name {
  font-size: 20px;
  font-weight: 600;
  color: #16181d;
  line-height: 1.35;
}
.hero-company {
  margin-top: 3px;
  font-size: 12px;
  color: #667085;
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.hero-company-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.hero-type {
  flex-shrink: 0;
  padding: 1px 7px;
  border-radius: 999px;
  background: #fff;
  border: 1px solid #e0ddf9;
  color: var(--wh-brand);
  font-size: 12px;
}
.hero-badge {
  flex-shrink: 0;
  margin-top: 2px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 22px;
  padding: 0 9px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;

  &.is-calling { background: #fdf3e3; color: #875100; }
  &.is-talking { background: #e9f8ef; color: #106b3a; }
  &.is-ended { background: #f2f3f7; color: #7b8090; }
}
.hero-mid {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed #e6e3fb;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}
.call-hero.is-talking .hero-mid {
  border-top-color: #d9eee1;
}
.call-hero.is-ended .hero-mid {
  border-top-color: #e9ebf1;
}
.hero-timer-block {
  min-width: 0;
}
.hero-timer {
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.5px;
  color: #16181d;
  font-variant-numeric: tabular-nums;
  line-height: 1.1;
}
.hero-timer-label {
  font-size: 12px;
  color: #667085;
  margin-top: 2px;
}
.hero-phone-wrap {
  text-align: right;
  min-width: 0;
}
.hero-phone {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 14.5px;
  font-weight: 600;
  color: var(--wh-brand);
  font-variant-numeric: tabular-nums;
}
.hero-no {
  display: block;
  margin-top: 3px;
  font-size: 12px;
  color: #667085;
}

/* ---------- 录音提示条 ---------- */
.notice-bar {
  margin-top: 12px;
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 9px 12px;
  border-radius: 10px;
  background: #fdf8ec;
  border: 1px solid #f4e8cf;
  color: #a4660f;
  font-size: 12px;
  line-height: 1.6;

  .el-icon {
    font-size: 14px;
    margin-top: 2px;
  }
}

/* ---------- 操作按钮 ---------- */
.call-actions {
  display: flex;
  gap: 10px;
  margin: 14px 0 4px;

  .btn-hangup {
    flex: 1;
    height: 38px;
    border: none;
    border-radius: 10px;
    cursor: pointer;
    color: #fff;
    font-size: 14px;
    font-weight: 600;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 7px;
    background: #b42318;
    box-shadow: none;
    transition: all 0.18s ease;

    &:hover:not(:disabled) {
      background: #932017;
      box-shadow: none;
    }
    &:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }
    .el-icon {
      font-size: 14px;
    }
  }
  .btn-ghost {
    height: 38px;
    padding: 0 16px;
    border-radius: 10px;
    border: 1px solid #e2e4ea;
    background: #fff;
    color: #3d4351;
    font-size: 14px;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 6px;
    transition: all 0.18s ease;

    &:hover {
      border-color: var(--el-color-primary-light-7);
      color: var(--wh-brand);
      background: #faf9ff;
    }
  }
}

/* ---------- 分区标题 ---------- */
.section-head {
  margin: 18px 0 10px;

  span:first-child {
    font-size: 14px;
    font-weight: 600;
    color: #16181d;
  }
  em {
    font-style: normal;
    font-weight: 500;
    font-size: 12px;
    color: #667085;
    background: #f4f5f9;
    border-radius: 999px;
    padding: 2px 8px;
  }
}
.live-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
  color: #667085;

  i {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: #c8ccd6;
  }
  &.on {
    color: #106b3a;

    i {
      background: #106b3a;
      animation: wh-pulse 1.6s ease-in-out infinite;
    }
  }
}

/* ---------- 历史通话卡片 ---------- */
.history-list {
  max-height: 200px;
  overflow-y: auto;
  padding-right: 2px;
}
.history-item {
  padding: 10px 12px;
  border-radius: 10px;
  background: #fafbfc;
  border: 1px solid #f0f2f7;
  margin-bottom: 8px;
  transition: all 0.16s ease;

  &:hover {
    background: #f6f5ff;
    border-color: #e6e3fb;
  }
  &:last-child {
    margin-bottom: 0;
  }
}
.history-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 5px;
}
.history-time {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #667085;
  font-variant-numeric: tabular-nums;
}
.history-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c8ccd6;
  flex-shrink: 0;

  &.ok {
    background: #106b3a;
  }
}
.history-body {
  font-size: 12px;
  color: #3d4351;
  line-height: 1.65;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

/* ---------- 实时转写 ---------- */
.live-transcript {
  position: relative;
  border-radius: 12px;
  border: 1px solid #eef0f5;
  background: #fbfcfe;
  padding: 12px 14px 12px 18px;
  min-height: 96px;
  max-height: 180px;
  overflow-y: auto;
  font-size: 12px;
  line-height: 1.9;
  color: #3d4351;
  white-space: pre-wrap;

  &::before {
    content: '';
    position: absolute;
    left: 7px;
    top: 10px;
    bottom: 10px;
    width: 3px;
    border-radius: 3px;
      background: var(--wh-brand);
    opacity: 0.85;
  }
  &.is-waiting {
    color: #667085;
  }
}
.empty-tip {
  text-align: center;
  color: #667085;
  font-size: 14px;
  padding: 24px;
}
.empty-tip.small {
  padding: 12px;
  font-size: 12px;
}
.call-panel {
  min-height: 0;
}
@media (max-width: 1200px) {
  .agent-console {
    grid-template-columns: auto minmax(0, 1fr);
    gap: 8px 16px;
  }
  .console-actions {
    grid-column: 1 / -1;
    justify-content: flex-start;
  }
}
@media (max-width: 768px) {
  .agent-console {
    position: relative;
    grid-template-columns: minmax(0, 1fr);
    padding: 12px;
  }
  .console-actions {
    grid-column: auto;
  }
  .hero-mid,
  .hero-phone-wrap {
    align-items: flex-start;
    text-align: left;
  }
  .hero-mid {
    flex-direction: column;
  }
}
.line-strip {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin: 10px 0 0;
  padding: 8px 12px;
  border: 1px solid var(--wh-border-light, #e4e7ec);
  border-radius: 8px;
  background: #fbfcfe;
  font-size: 12px;
}
.line-strip-left,
.line-strip-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.line-strip-label { color: #667085; }
.line-strip-ext { color: #475467; }
.line-strip-muted { color: #98a2b3; }
.line-strip-warn { color: #d92d20; }
.line-state-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #98a2b3;
}
.line-state-dot.is-healthy { background: #22c55e; }
.line-state-dot.is-degraded,
.line-state-dot.is-recovering { background: #f59e0b; }
.line-state-dot.is-offline { background: #ef4444; }

  @import "../wh-ui.scss";
</style>
