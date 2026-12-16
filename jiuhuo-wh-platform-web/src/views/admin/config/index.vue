<template>
  <div v-loading="loading" class="config-page">
    <div class="wh-page-head config-head">
      <div class="head-left">
        <h2 class="wh-page-title">系统配置</h2>
        <p class="head-sub">线路接入、录音留存、合规脱敏与 AI 分析，按分组维护，保存后立即对全平台生效</p>
      </div>
      <div class="head-actions">
        <el-button @click="loadConfig">
          <el-icon><Refresh /></el-icon><span>重新读取</span>
        </el-button>
        <el-button type="primary" :loading="saving" v-perm="'btn.platform.config.save'" @click="handleSave">
          <el-icon><Check /></el-icon><span>保存配置</span>
        </el-button>
      </div>
    </div>

    <div class="config-shell">
      <!-- 左：分组导航 -->
      <aside class="config-nav">
        <div class="nav-label">配置分组</div>
        <div
          v-for="t in tabs"
          :key="t.key"
          class="nav-item"
          :class="{ active: activeTab === t.key }"
          @click="activeTab = t.key"
        >
          <span class="nav-icon"><el-icon><component :is="t.icon" /></el-icon></span>
          <span class="nav-text">
            <span class="nav-title">{{ t.title }}</span>
            <span class="nav-desc">{{ t.desc }}</span>
          </span>
          <i v-if="tabDirty(t.key)" class="nav-dot" title="该分组有未保存修改"></i>
          <el-icon v-else class="nav-arrow"><ArrowRight /></el-icon>
        </div>

        <div class="nav-summary">
          <div class="sum-head">当前生效（已保存）</div>
          <div class="sum-row"><span>线路</span><b>{{ savedLineLabel }}</b></div>
          <div class="sum-row"><span>计费单价</span><b>¥{{ savedFeeText }} / 分钟</b></div>
          <div class="sum-row"><span>录音留存</span><b>{{ savedRetention }} 个月</b></div>
          <div class="sum-row">
            <span>AI 分析</span>
            <b :class="{ off: !savedAiOn }">{{ savedAiOn ? '已启用' : '已关闭' }}</b>
          </div>
        </div>
      </aside>

      <!-- 右：设置面板 -->
      <section class="config-panel">
        <!-- 外呼线路 -->
        <div v-show="activeTab === 'line'" class="panel-body">
          <div class="panel-head">
            <div>
              <h3>外呼线路</h3>
              <p>选择呼出通道并填写对应参数；参数不完整时，发起外呼会被直接拒绝</p>
            </div>
            <el-tag effect="light" round>{{ lineLabel }}</el-tag>
          </div>

          <div class="line-cards">
            <div
              v-for="l in lineOptions"
              :key="l.value"
              class="line-card"
              :class="{ active: form.platformType === l.value }"
              @click="form.platformType = l.value"
            >
              <div class="line-top">
                <span class="line-name">{{ l.label }}</span>
                <el-icon v-if="form.platformType === l.value" class="line-check"><CircleCheckFilled /></el-icon>
              </div>
              <p class="line-desc">{{ l.desc }}</p>
              <div class="line-tags">
                <span v-for="tag in l.tags" :key="tag" class="line-tag">{{ tag }}</span>
              </div>
            </div>
          </div>

          <div class="form-card">
            <div class="card-head">
              <span>线路参数</span>
              <span class="card-sub">{{ form.platformType === 'MOCK' ? '本地联调无需参数' : '密钥以掩码显示，保存后立即生效' }}</span>
            </div>

            <el-form :model="form" label-width="140px" class="config-form">
              <template v-if="form.platformType === 'ALI_CCC'">
                <el-form-item label="AccessKeyId">
                  <el-input v-model="form.accessKeyId" placeholder="阿里云访问密钥 ID" class="w-field" />
                </el-form-item>
                <el-form-item label="AccessKeySecret">
                  <el-input v-model="form.accessKeySecret" placeholder="阿里云访问密钥 Secret" show-password class="w-field" />
                </el-form-item>
                <el-form-item label="呼叫中心实例 ID">
                  <el-input v-model="form.aliInstanceId" placeholder="阿里云云呼叫中心实例 ID" class="w-field" />
                </el-form-item>
                <el-form-item label="坐席用户 ID">
                  <el-input v-model="form.aliUserId" placeholder="坐席在呼叫中心内的用户 ID" class="w-field" />
                </el-form-item>
                <el-form-item label="技能组 ID">
                  <el-input v-model="form.aliSkillGroupId" placeholder="可选" style="width: 220px" />
                </el-form-item>
                <el-form-item label="外显号码">
                  <el-input v-model="form.aliCaller" placeholder="须为实例下已申请号码" class="w-field" />
                </el-form-item>
                <el-form-item label="地域">
                  <el-input v-model="form.regionId" placeholder="cn-shanghai" style="width: 220px" />
                </el-form-item>
              </template>

              <template v-if="form.platformType === 'TENCENT_TCCC'">
                <el-form-item label="SecretId">
                  <el-input v-model="form.tencentSecretId" placeholder="腾讯云 API 密钥 SecretId" class="w-field" />
                </el-form-item>
                <el-form-item label="SecretKey">
                  <el-input v-model="form.tencentSecretKey" placeholder="腾讯云 API 密钥 SecretKey" show-password class="w-field" />
                </el-form-item>
                <el-form-item label="应用 SdkAppId">
                  <el-input v-model="form.tencentSdkAppId" placeholder="联络中心应用 SdkAppId" class="w-field" />
                </el-form-item>
                <el-form-item label="座席邮箱">
                  <el-input v-model="form.tencentStaffId" placeholder="agent@company.com" class="w-field" />
                </el-form-item>
                <el-form-item label="座席手机号">
                  <el-input v-model="form.tencentStaffMobile" placeholder="须先加入腾讯云「手机外呼白名单」" class="w-field" />
                  <div class="field-hint">腾讯云该接口仅支持手机外呼，号码需先在腾讯云控制台加白</div>
                </el-form-item>
                <el-form-item label="手机外呼">
                  <el-switch v-model="form.tencentForceUseMobile" active-text="强制手机外呼" inactive-text="非手机外呼" />
                </el-form-item>
                <el-form-item label="外显号码">
                  <el-input v-model="form.tencentCaller" placeholder="留空取坐席授权号码" class="w-field" />
                </el-form-item>
                <el-form-item label="地域">
                  <el-input v-model="form.tencentRegion" placeholder="ap-guangzhou" style="width: 220px" />
                </el-form-item>
                <el-form-item label="接口域名">
                  <el-input v-model="form.tencentEndpoint" placeholder="ccc.tencentcloudapi.com" class="w-field" />
                </el-form-item>
                <el-form-item label="接口动作 / 版本">
                  <el-input v-model="form.tencentAction" placeholder="CreateCallOutSession" style="width: 200px" />
                  <el-input v-model="form.tencentVersion" placeholder="2020-02-10" style="width: 160px; margin-left: 8px" />
                </el-form-item>
              </template>

              <template v-if="form.platformType === 'GENERIC_HTTP'">
                <el-form-item label="网关地址">
                  <el-input v-model="form.genericUrl" placeholder="http(s)://线路网关/dial" class="w-field" />
                </el-form-item>
                <el-form-item label="Bearer Token">
                  <el-input v-model="form.genericToken" placeholder="可选，自建网关鉴权用" show-password class="w-field" />
                </el-form-item>
                <el-form-item label="调用超时">
                  <el-input-number v-model="form.genericTimeoutMs" :min="1000" :max="60000" :step="1000" />
                  <span class="unit">毫秒</span>
                </el-form-item>
              </template>

              <template v-if="form.platformType === 'MOCK'">
                <div class="mock-tip">
                  <el-icon><InfoFilled /></el-icon>
                  <span>本地联调模式不会真实拨号，只写入通话记录用于流程验证；接入真实线路后请重新选择线路类型。</span>
                </div>
              </template>

              <el-form-item v-if="form.platformType !== 'MOCK'" label="回调地址">
                <span class="mono">/wh/call/cdr-callback</span>
                <div class="field-hint">线路回调话单到该地址；线路参数不完整时发起外呼会被拒绝</div>
              </el-form-item>
            </el-form>
          </div>

          <div class="form-card">
            <div class="card-head"><span>计费</span></div>
            <el-form :model="form" label-width="140px" class="config-form">
              <el-form-item label="计费单价">
                <el-input-number v-model="form.feePerMinute" :min="0" :step="0.01" :precision="2" />
                <span class="unit">元 / 分钟</span>
                <div class="field-hint">按通话时长计费，用于账单与用量统计的金额换算</div>
              </el-form-item>
            </el-form>
          </div>
        </div>

        <!-- 录音与转写 -->
        <div v-show="activeTab === 'recording'" class="panel-body">
          <div class="panel-head">
            <div>
              <h3>录音与转写</h3>
              <p>到期后由定时任务自动清理，转写稿建议保留更久，便于复盘与质检</p>
            </div>
          </div>

          <div class="form-card">
            <div class="card-head"><span>留存期限</span></div>
            <div class="seg-block">
              <div class="seg-label">录音保存期限</div>
              <div class="seg">
                <button
                  v-for="m in retentionOptions"
                  :key="m"
                  class="seg-btn"
                  :class="{ active: form.recordingRetention === m }"
                  @click="form.recordingRetention = m"
                >{{ m }} 个月</button>
              </div>
              <div class="field-hint">录音文件占用对象存储，超过期限自动删除，删除后不可恢复</div>
            </div>

            <div class="seg-block">
              <div class="seg-label">转写保存期限</div>
              <div class="seg">
                <button
                  v-for="m in transcriptOptions"
                  :key="m"
                  class="seg-btn"
                  :class="{ active: form.transcriptRetention === m }"
                  @click="form.transcriptRetention = m"
                >{{ m }} 个月</button>
              </div>
              <div class="field-hint">转写稿与 AI 分析结果依赖转写文本，保留更久可让历史质检可回溯</div>
            </div>
          </div>
        </div>

        <!-- 合规与跟进 -->
        <div v-show="activeTab === 'compliance'" class="panel-body">
          <div class="panel-head">
            <div>
              <h3>合规与跟进</h3>
              <p>面向通话合规与客户跟进链路的三个开关，默认全部开启</p>
            </div>
          </div>

          <div class="switch-card">
            <div class="switch-row">
              <div class="switch-text">
                <span class="switch-title">录音提示音</span>
                <p>接通时播放「本次通话将被录音」的提示音，满足合规告知要求</p>
              </div>
              <el-switch v-model="form.recordingPromptEnabled" />
            </div>
            <div class="switch-row">
              <div class="switch-text">
                <span class="switch-title">敏感信息脱敏</span>
                <p>通话记录、转写稿中的手机号、证件号等按规则脱敏展示，原始数据仅坐席可见</p>
              </div>
              <el-switch v-model="form.desensitizationEnabled" />
            </div>
            <div class="switch-row">
              <div class="switch-text">
                <span class="switch-title">小结自动写入跟进</span>
                <p>通话结束后把 AI 小结追加到客户跟进记录，减少坐席二次录入</p>
              </div>
              <el-switch v-model="form.autoWriteFollowUp" />
            </div>
            <div class="switch-row">
              <div class="switch-text">
                <span class="switch-title">无角色默认菜单</span>
                <p>开启：从未配置权限的账号仍可见工作台默认菜单（兼容历史行为）；关闭：严格 fail-close，无授权即空菜单</p>
              </div>
              <el-switch v-model="form.defaultMenuWhenNoRole" />
            </div>
          </div>

          <div class="mock-tip">
            <el-icon><InfoFilled /></el-icon>
            <span>开关保存后对后续通话生效，进行中的通话不会中断；如需按租户差异化，建议在租户维度单独约定。</span>
          </div>
        </div>

        <!-- AI 分析 -->
        <div v-show="activeTab === 'ai'" class="panel-body">
          <div class="panel-head">
            <div>
              <h3>AI 分析</h3>
              <p>通话结束后自动评分、提取问题与意向；关闭后不产生模型调用费用</p>
            </div>
            <el-tag :type="form.aiAnalysisEnabled ? 'success' : 'info'" effect="light" round>
              {{ form.aiAnalysisEnabled ? '已启用' : '已关闭' }}
            </el-tag>
          </div>

          <div class="switch-card master">
            <div class="switch-row">
              <div class="switch-text">
                <span class="switch-title">启用 AI 分析</span>
                <p>总开关，关闭后下方模型参数保留但不再调用</p>
              </div>
              <el-switch v-model="form.aiAnalysisEnabled" />
            </div>
          </div>

          <div class="form-card" :class="{ dim: !form.aiAnalysisEnabled }">
            <div class="card-head"><span>评分</span></div>
            <el-form :model="form" label-width="140px" class="config-form">
              <el-form-item label="低分关注阈值">
                <el-input-number v-model="form.lowScoreThreshold" :min="0" :max="100" :disabled="!form.aiAnalysisEnabled" />
                <span class="unit">分</span>
                <div class="field-hint">通话评分低于该分数时进入「关注列表」，建议 60 分</div>
              </el-form-item>
            </el-form>
          </div>

          <div class="form-card" :class="{ dim: !form.aiAnalysisEnabled }">
            <div class="card-head">
              <span>模型接入</span>
              <div class="card-head-side">
                <span class="card-sub">兼容 OpenAI 协议，试一下按当前表单值实时调用</span>
                <el-button class="card-test-btn" size="small" type="primary" plain :loading="aiTesting" @click="handleAiTest">
                  <el-icon v-if="!aiTesting"><Promotion /></el-icon>试一下
                </el-button>
              </div>
            </div>
            <el-form :model="form" label-width="140px" class="config-form">
              <el-form-item label="模型 BaseUrl">
                <el-input v-model="form.aiBaseUrl" type="textarea" :autosize="{ minRows: 2, maxRows: 3 }" :disabled="!form.aiAnalysisEnabled" placeholder="https://xxx/compatible-mode/v1" class="w-field w-field-wide" />
                <div class="field-hint">以 /v1 结尾的兼容地址，保存后下次分析调用生效</div>
              </el-form-item>
              <el-form-item label="API Key">
                <el-input v-model="form.aiApiKey" type="password" show-password :disabled="!form.aiAnalysisEnabled" placeholder="sk-..." class="w-field" />
              </el-form-item>
              <el-form-item label="模型名称">
                <el-input v-model="form.aiModel" :disabled="!form.aiAnalysisEnabled" placeholder="qwen3.8-flash" class="w-field w-field-sm" />
              </el-form-item>
              <el-form-item label="调用超时">
                <el-input-number v-model="form.aiTimeoutMs" :min="5000" :max="120000" :step="1000" :disabled="!form.aiAnalysisEnabled" />
                <span class="unit">毫秒</span>
                <div class="field-hint">单通通话分析的最长等待时间，超时按分析失败处理</div>
              </el-form-item>
            </el-form>

            <div v-if="aiTestResult" class="ai-test-result" :class="aiTestResult.success ? 'ok' : 'fail'">
              <el-icon class="test-icon">
                <CircleCheck v-if="aiTestResult.success" />
                <CircleClose v-else />
              </el-icon>
              <div class="test-body">
                <div class="test-line">
                  <b>{{ aiTestResult.success ? '模型可用' : '模型不可用' }}</b>
                  <span>{{ aiTestResult.model || form.aiModel }}<template v-if="aiTestResult.latencyMs != null"> · 耗时 {{ formatLatency(aiTestResult.latencyMs) }}</template></span>
                  <el-button link size="small" class="test-close" @click="aiTestResult = null">收起</el-button>
                </div>
                <p v-if="aiTestResult.success">模型返回：{{ aiTestResult.reply || '（空）' }}</p>
                <p v-else>失败原因：{{ aiTestResult.message }}</p>
              </div>
            </div>
          </div>
        </div>

        <!-- 底部操作条 -->
        <div class="panel-foot">
          <div class="foot-status">
            <template v-if="dirty">
              <i class="dot"></i><span>有未保存的修改</span>
            </template>
            <template v-else>
              <el-icon class="ok-icon"><CircleCheck /></el-icon><span>配置已同步{{ lastSaved ? ' · ' + lastSaved + ' 读取' : '' }}</span>
            </template>
          </div>
          <div class="foot-actions">
            <el-button :disabled="!dirty" @click="resetForm">放弃修改</el-button>
            <el-button type="primary" :loading="saving" v-perm="'btn.platform.config.save'" @click="handleSave">保存配置</el-button>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<script>
import { getWhConfigListAPI, saveWhConfigAPI, testWhAiAPI } from '@/api/wh'

const TAB_FIELDS = {
  line: [
    'platformType', 'accessKeyId', 'accessKeySecret', 'regionId',
    'aliInstanceId', 'aliUserId', 'aliSkillGroupId', 'aliCaller',
    'tencentSecretId', 'tencentSecretKey', 'tencentSdkAppId', 'tencentStaffId', 'tencentStaffMobile',
    'tencentForceUseMobile', 'tencentCaller', 'tencentRegion', 'tencentEndpoint', 'tencentAction', 'tencentVersion',
    'genericUrl', 'genericToken', 'genericTimeoutMs', 'feePerMinute'
  ],
  recording: ['recordingRetention', 'transcriptRetention'],
  compliance: ['recordingPromptEnabled', 'desensitizationEnabled', 'autoWriteFollowUp', 'defaultMenuWhenNoRole'],
  ai: ['aiAnalysisEnabled', 'lowScoreThreshold', 'aiBaseUrl', 'aiApiKey', 'aiModel', 'aiTimeoutMs']
}

export default {
  name: 'WhConfig',
  data() {
    return {
      loading: false,
      saving: false,
      aiTesting: false,
      aiTestResult: null,
      configList: [],
      activeTab: 'line',
      snapshot: '',
      lastSaved: '',
      tabs: [
        { key: 'line', title: '外呼线路', desc: '线路类型与计费', icon: 'Headset' },
        { key: 'recording', title: '录音与转写', desc: '留存期限与清理', icon: 'VideoCamera' },
        { key: 'compliance', title: '合规与跟进', desc: '提示音与脱敏', icon: 'Lock' },
        { key: 'ai', title: 'AI 分析', desc: '模型接入与阈值', icon: 'MagicStick' }
      ],
      lineOptions: [
        {
          value: 'MOCK',
          label: '本地联调',
          desc: '不真实拨号，只落通话记录，用于流程自测',
          tags: ['零成本', '仅调试']
        },
        {
          value: 'ALI_CCC',
          label: '阿里云云呼叫中心',
          desc: '阿里云 CCC 实例外呼，支持技能组与外显号码',
          tags: ['AccessKey', '实例 ID']
        },
        {
          value: 'TENCENT_TCCC',
          label: '腾讯云联络中心',
          desc: '腾讯云 TCCC 外呼，该接口仅支持手机外呼',
          tags: ['SecretId', 'SdkAppId']
        },
        {
          value: 'GENERIC_HTTP',
          label: '通用 HTTP 网关',
          desc: '对接自建线路网关，按约定协议发起拨号',
          tags: ['自建网关', 'Bearer']
        }
      ],
      retentionOptions: ['3', '6', '12'],
      transcriptOptions: ['3', '6', '12', '72'],
      form: {
        platformType: 'MOCK',
        accessKeyId: '',
        accessKeySecret: '',
        regionId: 'cn-shanghai',
        aliInstanceId: '',
        aliUserId: '',
        aliSkillGroupId: '',
        aliCaller: '',
        tencentSecretId: '',
        tencentSecretKey: '',
        tencentSdkAppId: '',
        tencentStaffId: '',
        tencentStaffMobile: '',
        tencentForceUseMobile: true,
        tencentCaller: '',
        tencentRegion: 'ap-guangzhou',
        tencentEndpoint: 'ccc.tencentcloudapi.com',
        tencentAction: 'CreateCallOutSession',
        tencentVersion: '2020-02-10',
        genericUrl: '',
        genericToken: '',
        genericTimeoutMs: 15000,
        feePerMinute: 0.15,
        recordingRetention: '6',
        transcriptRetention: '72',
        recordingPromptEnabled: true,
        desensitizationEnabled: true,
        autoWriteFollowUp: true,
        defaultMenuWhenNoRole: true,
        aiAnalysisEnabled: true,
        lowScoreThreshold: 60,
        aiBaseUrl: 'https://llm-tjn8dfdei85rop6v.cn-beijing.maas.aliyuncs.com/compatible-mode/v1',
        aiApiKey: '',
        aiModel: 'qwen3.8-flash',
        aiTimeoutMs: 30000
      }
    }
  },
  computed: {
    lineLabel() {
      const hit = this.lineOptions.find(l => l.value === this.form.platformType)
      return hit ? hit.label : '未知线路'
    },
    feeText() {
      return Number(this.form.feePerMinute || 0).toFixed(2)
    },
    saved() {
      try {
        return JSON.parse(this.snapshot)
      } catch (e) {
        return this.form
      }
    },
    savedLineLabel() {
      const hit = this.lineOptions.find(l => l.value === this.saved.platformType)
      return hit ? hit.label : '未知线路'
    },
    savedFeeText() {
      return Number(this.saved.feePerMinute || 0).toFixed(2)
    },
    savedRetention() {
      return this.saved.recordingRetention || '—'
    },
    savedAiOn() {
      return !!this.saved.aiAnalysisEnabled
    },
    dirty() {
      return !!this.snapshot && JSON.stringify(this.form) !== this.snapshot
    }
  },
  created() {
    this.loadConfig()
  },
  methods: {
    tabDirty(key) {
      if (!this.dirty) {
        return false
      }
      let base = {}
      try {
        base = JSON.parse(this.snapshot)
      } catch (e) {
        return false
      }
      const fields = TAB_FIELDS[key] || []
      return fields.some(f => String(this.form[f]) !== String(base[f]))
    },
    resetForm() {
      if (!this.snapshot) {
        return
      }
      this.form = JSON.parse(this.snapshot)
      this.$message.info('已放弃未保存的修改')
    },
    async loadConfig() {
      this.loading = true
      try {
        const res = await getWhConfigListAPI()
        if (res.code === 200) {
          this.configList = res.data || []
          const map = {}
          this.configList.forEach(item => { map[item.configKey] = item.configValue })
          this.form.platformType = map['platform.type'] || 'MOCK'
          this.form.accessKeyId = map['platform.accessKeyId'] || ''
          this.form.accessKeySecret = map['platform.accessKeySecret'] || ''
          this.form.regionId = map['platform.regionId'] || 'cn-shanghai'
          this.form.aliInstanceId = map['platform.ali.instanceId'] || ''
          this.form.aliUserId = map['platform.ali.userId'] || ''
          this.form.aliSkillGroupId = map['platform.ali.skillGroupId'] || ''
          this.form.aliCaller = map['platform.ali.caller'] || ''
          this.form.tencentSecretId = map['platform.tencent.secretId'] || ''
          this.form.tencentSecretKey = map['platform.tencent.secretKey'] || ''
          this.form.tencentSdkAppId = map['platform.tencent.sdkAppId'] || ''
          this.form.tencentStaffId = map['platform.tencent.staffId'] || ''
          this.form.tencentStaffMobile = map['platform.tencent.staffMobile'] || ''
          this.form.tencentForceUseMobile = (map['platform.tencent.forceUseMobile'] || 'true') !== 'false'
          this.form.tencentCaller = map['platform.tencent.caller'] || ''
          this.form.tencentRegion = map['platform.tencent.region'] || 'ap-guangzhou'
          this.form.tencentEndpoint = map['platform.tencent.endpoint'] || 'ccc.tencentcloudapi.com'
          this.form.tencentAction = map['platform.tencent.action'] || 'CreateCallOutSession'
          this.form.tencentVersion = map['platform.tencent.version'] || '2020-02-10'
          this.form.genericUrl = map['platform.generic.url'] || ''
          this.form.genericToken = map['platform.generic.token'] || ''
          this.form.genericTimeoutMs = Number(map['platform.generic.timeoutMs'] || 15000)
          this.form.feePerMinute = Number(map['call.fee.per.minute'] || 0.15)
          this.form.recordingRetention = map['recording.retention.months'] || '6'
          this.form.transcriptRetention = map['transcript.retention.months'] || '72'
          this.form.recordingPromptEnabled = map['recording.prompt.enabled'] !== 'false'
          this.form.desensitizationEnabled = map['data.masking.enabled'] !== 'false'
          this.form.autoWriteFollowUp = map['followup.auto.write.enabled'] !== 'false'
          this.form.defaultMenuWhenNoRole = map['menu.default.when.no.role'] !== 'false'
          this.form.aiAnalysisEnabled = map['ai.analysis.enabled'] !== 'false'
          this.form.lowScoreThreshold = Number(map['ai.low.score.threshold'] || 60)
          this.form.aiBaseUrl = map['ai.baseUrl'] || 'https://llm-tjn8dfdei85rop6v.cn-beijing.maas.aliyuncs.com/compatible-mode/v1'
          this.form.aiApiKey = map['ai.apiKey'] || ''
          this.form.aiModel = map['ai.model'] || 'qwen3.8-flash'
          this.form.aiTimeoutMs = Number(map['ai.timeoutMs'] || 30000)
          this.snapshot = JSON.stringify(this.form)
          this.lastSaved = new Date().toLocaleTimeString('zh-CN', { hour12: false }).slice(0, 5)
        }
      } finally {
        this.loading = false
      }
    },
    async handleAiTest() {
      if (!this.form.aiBaseUrl || !this.form.aiApiKey || !this.form.aiModel) {
        this.$message.warning('请先填写模型 BaseUrl、API Key 与模型名称')
        return
      }
      this.aiTesting = true
      this.aiTestResult = null
      try {
        const res = await testWhAiAPI({
          baseUrl: this.form.aiBaseUrl,
          apiKey: this.form.aiApiKey,
          model: this.form.aiModel,
          timeoutMs: this.form.aiTimeoutMs
        })
        if (res.code === 200 && res.data) {
          this.aiTestResult = res.data
          if (res.data.success) {
            this.$message.success('模型连通，测试通过')
          } else {
            this.$message.error('模型调用失败，请查看失败原因')
          }
        } else {
          this.$message.error(res.message || '测试失败')
        }
      } catch (e) {
        this.$message.error('测试请求失败，请检查后端服务或网络')
      } finally {
        this.aiTesting = false
      }
    },
    formatLatency(ms) {
      const value = Number(ms || 0)
      return value >= 1000 ? (value / 1000).toFixed(1) + ' s' : value + ' ms'
    },
    async handleSave() {
      this.saving = true
      const items = [
        { configKey: 'platform.type', configValue: this.form.platformType },
        { configKey: 'platform.accessKeyId', configValue: this.form.accessKeyId },
        { configKey: 'platform.accessKeySecret', configValue: this.form.accessKeySecret },
        { configKey: 'platform.regionId', configValue: this.form.regionId },
        { configKey: 'platform.ali.instanceId', configValue: this.form.aliInstanceId },
        { configKey: 'platform.ali.userId', configValue: this.form.aliUserId },
        { configKey: 'platform.ali.skillGroupId', configValue: this.form.aliSkillGroupId },
        { configKey: 'platform.ali.caller', configValue: this.form.aliCaller },
        { configKey: 'platform.tencent.secretId', configValue: this.form.tencentSecretId },
        { configKey: 'platform.tencent.secretKey', configValue: this.form.tencentSecretKey },
        { configKey: 'platform.tencent.sdkAppId', configValue: this.form.tencentSdkAppId },
        { configKey: 'platform.tencent.staffId', configValue: this.form.tencentStaffId },
        { configKey: 'platform.tencent.staffMobile', configValue: this.form.tencentStaffMobile },
        { configKey: 'platform.tencent.forceUseMobile', configValue: String(this.form.tencentForceUseMobile) },
        { configKey: 'platform.tencent.caller', configValue: this.form.tencentCaller },
        { configKey: 'platform.tencent.region', configValue: this.form.tencentRegion },
        { configKey: 'platform.tencent.endpoint', configValue: this.form.tencentEndpoint },
        { configKey: 'platform.tencent.action', configValue: this.form.tencentAction },
        { configKey: 'platform.tencent.version', configValue: this.form.tencentVersion },
        { configKey: 'platform.generic.url', configValue: this.form.genericUrl },
        { configKey: 'platform.generic.token', configValue: this.form.genericToken },
        { configKey: 'platform.generic.timeoutMs', configValue: String(this.form.genericTimeoutMs) },
        { configKey: 'call.fee.per.minute', configValue: String(this.form.feePerMinute) },
        { configKey: 'recording.retention.months', configValue: String(this.form.recordingRetention) },
        { configKey: 'transcript.retention.months', configValue: String(this.form.transcriptRetention) },
        { configKey: 'recording.prompt.enabled', configValue: String(this.form.recordingPromptEnabled) },
        { configKey: 'data.masking.enabled', configValue: String(this.form.desensitizationEnabled) },
        { configKey: 'followup.auto.write.enabled', configValue: String(this.form.autoWriteFollowUp) },
        { configKey: 'menu.default.when.no.role', configValue: String(this.form.defaultMenuWhenNoRole) },
        { configKey: 'ai.analysis.enabled', configValue: String(this.form.aiAnalysisEnabled) },
        { configKey: 'ai.low.score.threshold', configValue: String(this.form.lowScoreThreshold) },
        { configKey: 'ai.baseUrl', configValue: this.form.aiBaseUrl },
        { configKey: 'ai.apiKey', configValue: this.form.aiApiKey },
        { configKey: 'ai.model', configValue: this.form.aiModel },
        { configKey: 'ai.timeoutMs', configValue: String(this.form.aiTimeoutMs) }
      ]
      try {
        for (const item of items) {
          await saveWhConfigAPI(item)
        }
        this.snapshot = JSON.stringify(this.form)
        this.$message.success('配置已保存并生效')
        this.loadConfig()
      } catch (e) {
        this.$message.error('配置保存失败，请检查网络后重试')
      } finally {
        this.saving = false
      }
    }
  }
}
</script>

<style lang="scss" scoped>
$primary: var(--wh-brand);

.config-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.config-head {
  align-items: flex-start;
  padding: 2px 2px 0;

  .head-left {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }

  .head-sub {
    margin: 0;
    font-size: 12px;
    color: #667085;
  }

  .head-actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
}

.config-shell {
  display: flex;
  background: #fff;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  box-shadow: 0 1px 2px rgba(22, 24, 29, 0.03);
  overflow: hidden;
  min-height: 0;
}

/* ---------- 左侧导航 ---------- */
.config-nav {
  width: 216px;
  flex: 0 0 216px;
  padding: 14px 12px 16px;
  background: #fbfbfd;
  border-right: 1px solid #f0f2f6;
  display: flex;
  flex-direction: column;
}

.nav-label {
  padding: 2px 8px 10px;
  font-size: 12px;
  letter-spacing: 0.4px;
  color: #667085;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 10px;
  margin-bottom: 2px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;

  &:hover {
    background: #f3f4fa;
  }

  &.active {
    background: var(--wh-brand-soft);

    .nav-icon,
    .nav-title {
      color: $primary;
    }

    .nav-arrow {
      color: $primary;
    }
  }
}

.nav-icon {
  width: 26px;
  height: 26px;
  flex: 0 0 26px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: #fff;
  color: #6b6f80;
  font-size: 14px;

  .nav-item.active & {
    background: #fff;
    box-shadow: 0 1px 2px rgba(91, 84, 232, 0.12);
  }
}

.nav-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;

  .nav-title {
    font-size: 14px;
    font-weight: 600;
    color: #33384a;
    line-height: 1.3;
  }

  .nav-desc {
    color: #667085;
    font-size: 12px;
    line-height: 18px;
    white-space: normal;
    overflow-wrap: anywhere;
  }
}

.nav-arrow {
  font-size: 12px;
  color: #667085;
}

.nav-dot {
  width: 7px;
  height: 7px;
  flex: 0 0 7px;
  border-radius: 50%;
  background: #875100;
  box-shadow: 0 0 0 2px rgba(135, 81, 0, 0.12);
}

.nav-summary {
  margin-top: 18px;
  padding: 12px 12px 10px;
  border-radius: 8px;
  background: #f4f5fa;
  border: 1px solid #eceef5;

  .sum-head {
    font-size: 12px;
    color: #667085;
    margin-bottom: 8px;
  }

  .sum-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    font-size: 12px;
    color: #6b6f80;
    padding: 3px 0;

    b {
      color: #17263b;
      font-weight: 600;
      text-align: right;
    }

    b.off {
      color: #667085;
    }
  }
}

/* ---------- 右侧面板 ---------- */
.config-panel {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: #fff;
}

.panel-body {
  flex: 1;
  padding: 16px 20px 20px;
  overflow-y: auto;
  max-height: calc(100vh - 220px);
}

.panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid #f2f4f8;
  margin-bottom: 18px;

  h3 {
    margin: 0 0 4px;
    font-size: 20px;
    font-weight: 600;
    color: #17263b;
  }

  p {
    margin: 0;
    font-size: 12px;
    color: #667085;
    line-height: 1.6;
  }
}

/* 线路卡片 */
.line-cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 18px;
}

.line-card {
  padding: 14px 16px;
  border: 1px solid #eceef3;
  border-radius: 8px;
  cursor: pointer;
  background: #fff;
  transition: border-color 0.15s, box-shadow 0.15s, background 0.15s;

  &:hover {
    border-color: #d8d9f2;
  }

  &.active {
    border-color: #c9c4fb;
    background: #fafaff;
    box-shadow: 0 0 0 2px rgba(91, 84, 232, 0.08);
  }

  .line-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }

  .line-name {
    font-size: 14px;
    font-weight: 600;
    color: #17263b;
  }

  .line-check {
    color: $primary;
    font-size: 20px;
  }

  .line-desc {
    margin: 6px 0 10px;
    font-size: 12px;
    color: #667085;
    line-height: 1.55;
  }

  .line-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .line-tag {
    padding: 1px 8px;
    border-radius: 999px;
    background: #f2f3f8;
    color: #667085;
    font-size: 12px;
  }
}

/* 表单卡片 */
.form-card {
  border: 1px solid #f0f2f6;
  border-radius: 8px;
  padding: 14px 18px 4px;
  margin-bottom: 16px;
  background: #fff;

  &.dim {
    background: #fbfbfd;
  }
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding-bottom: 10px;
  margin-bottom: 6px;
  border-bottom: 1px dashed #f0f2f6;

  span:first-child {
    font-size: 14px;
    font-weight: 600;
    color: #33384a;
  }

  .card-sub {
    font-size: 12px;
    color: #667085;
  }
}

.card-head-side {
  display: flex;
  align-items: center;
  gap: 10px;
}

.card-test-btn {
  .el-icon {
    margin-right: 4px;
  }
}

.ai-test-result {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin: 2px 0 14px;
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid #e4e7ec;
  background: #fafbfc;

  .test-icon {
    margin-top: 2px;
    font-size: 16px;
  }

  .test-body {
    flex: 1;
    min-width: 0;
  }

  .test-line {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
    font-size: 13px;

    b {
      font-weight: 600;
    }

    span {
      color: #667085;
      font-size: 12px;
    }

    .test-close {
      margin-left: auto;
      color: #667085;
    }
  }

  p {
    margin: 4px 0 0;
    font-size: 12px;
    line-height: 1.6;
    overflow-wrap: anywhere;
  }

  &.ok {
    border-color: #b7ebc6;
    background: #f4fcf6;

    .test-icon,
    b {
      color: #1f8a4c;
    }
  }

  &.fail {
    border-color: #f3cfcf;
    background: #fef6f6;

    .test-icon,
    b {
      color: #c0392b;
    }
  }
}

.config-form {
  padding-top: 6px;
}

.w-field {
  width: 100%;
  max-width: 420px;
}

.w-field-sm {
  max-width: 264px;
}

.w-field-wide {
  max-width: 100%;
}

.w-field-wide :deep(.el-textarea__inner) {
  font-family: inherit;
  line-height: 1.6;
  resize: none;
}

.config-form :deep(.el-form-item__content) {
  flex-wrap: wrap;
  row-gap: 2px;
}

.field-hint {
  flex: 0 0 100%;
  font-size: 12px;
  color: #667085;
  line-height: 1.6;
  margin-top: 2px;
}

.unit {
  margin-left: 8px;
  font-size: 12px;
  color: #667085;
}

.mono {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  color: #4a4f5c;
  background: #f5f6fa;
  padding: 2px 8px;
  border-radius: 6px;
  overflow-wrap: anywhere;
}

.mock-tip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  margin: 2px 0 14px;
  border-radius: 8px;
  background: #f7f7fd;
  color: #6b6f80;
  font-size: 12px;
  line-height: 1.6;

  .el-icon {
    color: $primary;
    margin-top: 2px;
  }
}

/* 分段选择 */
.seg-block {
  padding: 4px 0 14px;
  border-bottom: 1px dashed #f4f5f9;
  margin-bottom: 12px;

  &:last-child {
    border-bottom: none;
    margin-bottom: 0;
  }
}

.seg-label {
  font-size: 14px;
  font-weight: 600;
  color: #33384a;
  margin-bottom: 8px;
}

.seg {
  display: inline-flex;
  flex-wrap: wrap;
  max-width: 100%;
  padding: 3px;
  gap: 2px;
  border-radius: 8px;
  background: #f4f5fa;
}

.seg-btn {
  min-width: 66px;
  padding: 6px 12px;
  border: none;
  border-radius: 7px;
  background: transparent;
  color: #6b6f80;
  font-size: 12px;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;

  &:hover {
    color: #33384a;
  }

  &.active {
    background: #fff;
    color: $primary;
    font-weight: 600;
    box-shadow: 0 1px 3px rgba(22, 24, 29, 0.08);
  }
}

/* 开关行 */
.switch-card {
  border: 1px solid #f0f2f6;
  border-radius: 8px;
  overflow: hidden;
  margin-bottom: 16px;

  &.master {
    margin-bottom: 16px;
  }
}

.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 14px 18px;
  border-bottom: 1px solid #f4f5f9;

  &:last-child {
    border-bottom: none;
  }

  .switch-text {
    min-width: 0;

    .switch-title {
      font-size: 14px;
      font-weight: 600;
      color: #33384a;
    }

    p {
      margin: 4px 0 0;
      font-size: 12px;
      color: #667085;
      line-height: 1.6;
    }
  }
}

/* 底部操作条 */
.panel-foot {
  position: sticky;
  bottom: 0;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 12px 20px;
  border-top: 1px solid #edf0f3;
  background: #fff;
}

.foot-status {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 12px;
  color: #667085;

  .dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: #875100;
  }

  .ok-icon {
    color: #106b3a;
    font-size: 14px;
  }
}

.foot-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

@media (max-width: 1100px) {
  .config-nav {
    width: 184px;
    flex-basis: 184px;
  }

  .line-cards {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 800px) {
  .config-shell {
    flex-direction: column;
  }

  .config-nav {
    width: 100%;
    flex-basis: auto;
    border-right: none;
    border-bottom: 1px solid #edf0f3;
  }

  .nav-summary {
    margin-top: 12px;
  }

  .panel-body {
    max-height: none;
    padding: 16px;
  }

  .config-form :deep(.el-form-item__label) {
    width: 120px !important;
  }

  .panel-foot {
    padding: 12px 16px;
  }
}
</style>


