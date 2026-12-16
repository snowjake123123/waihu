<template>
  <div class="tenant-page">
    <div class="page-head">
      <div>
        <h2>坐席管理</h2>
        <p>坐席是可派单的服务单元：维护坐席号、技能组、并发与实时在线状态</p>
      </div>
      <div class="stat-strip">
        <div class="stat-item"><span class="stat-label">在线</span><b>{{ stats.online || 0 }}</b></div>
        <div class="stat-item"><span class="stat-label">空闲</span><b>{{ stats.idle || 0 }}</b></div>
        <div class="stat-item"><span class="stat-label">通话中</span><b>{{ stats.talking || 0 }}</b></div>
        <div class="stat-item"><span class="stat-label">小休</span><b>{{ stats.break || 0 }}</b></div>
        <div class="stat-item"><span class="stat-label">当前并发</span><b>{{ stats.currentConcurrency || 0 }}</b></div>
        <div class="stat-item"><span class="stat-label">今日接通</span><b>{{ stats.todayConnected || 0 }}</b></div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="seat-tabs" @tab-change="handleTabChange">
      <el-tab-pane label="坐席列表" name="seat">
        <div class="toolbar">
          <el-input v-model="seatQuery.keyword" placeholder="坐席号 / 姓名" clearable style="width: 180px" @keyup.enter="loadSeats" />
          <el-select v-model="seatQuery.appId" placeholder="全部应用" clearable style="width: 170px" @change="loadSeats">
            <el-option v-for="a in apps" :key="a.id" :label="a.appName" :value="String(a.id)" />
          </el-select>
          <el-select v-model="seatQuery.skillGroupId" placeholder="全部技能组" clearable style="width: 160px" @change="loadSeats">
            <el-option v-for="s in skills" :key="s.id" :label="s.groupName" :value="String(s.id)" />
          </el-select>
          <el-select v-model="seatQuery.status" placeholder="启用状态" clearable style="width: 120px" @change="loadSeats">
            <el-option label="启用" value="ENABLED" />
            <el-option label="停用" value="DISABLED" />
          </el-select>
          <el-button type="primary" @click="loadSeats">查询</el-button>
          <el-button @click="resetSeatQuery">重置</el-button>
          <div class="flex-1"></div>
          <el-button type="primary" v-perm="'btn.tenant.seat.add'" @click="openSeatDialog()">新增坐席</el-button>
        </div>

        <el-table v-loading="seatLoading" :data="seatRows" border>
          <el-table-column prop="seatNo" label="坐席号" width="100" />
          <el-table-column prop="seatName" label="坐席名称" min-width="110" show-overflow-tooltip />
          <el-table-column label="员工/部门" min-width="140">
            <template #default="{ row }">
              <div>{{ row.userName || '—' }}</div>
              <div class="sub">{{ row.deptName || '未设置部门' }}</div>
            </template>
          </el-table-column>
          <el-table-column prop="appName" label="应用" min-width="110">
            <template #default="{ row }">{{ row.appName || '未绑定' }}</template>
          </el-table-column>
          <el-table-column label="技能组" min-width="150">
            <template #default="{ row }">
              <el-tag v-for="s in row.skillGroups || []" :key="s.skillGroupId" size="small" class="skill-tag" :type="s.isPrimary ? 'success' : 'info'">
                {{ s.groupName }}<span v-if="s.level">·L{{ s.level }}</span>
              </el-tag>
              <span v-if="!(row.skillGroups || []).length" class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="并发" width="82" align="center">
            <template #default="{ row }">{{ row.concurrencyUsed || 0 }} / {{ row.maxConcurrent || 1 }}</template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <span class="state-dot" :class="stateClass(row.workStatus)"></span>
              <span>{{ stateText(row.workStatus) }}</span>
              <div class="sub">{{ row.status === 'ENABLED' ? '启用' : '停用' }}</div>
            </template>
          </el-table-column>
          <el-table-column label="当前通话" width="100" align="center">
            <template #default="{ row }">
              <span v-if="row.currentCallId" class="link-text">通话中</span>
              <span v-else class="muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="今日通话/接通" width="118" align="center">
            <template #default="{ row }">{{ row.todayCalls || 0 }} / {{ row.todayConnected || 0 }}</template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.edit'" @click="openSeatDialog(row)">编辑</el-button>
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.edit'" @click="toggleSeatStatus(row)">{{ row.status === 'ENABLED' ? '停用' : '启用' }}</el-button>
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.edit'" @click="openChangeNo(row)">改号</el-button>
              <el-button type="text" size="small" class="del-btn" v-perm="'btn.tenant.seat.del'" @click="removeSeat(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <el-pagination
            v-if="Number(seatTotal) > 0"
            background
            :current-page="seatQuery.pageNum"
            :page-size="seatQuery.pageSize"
            :page-sizes="[10, 20, 50, 100]"
            :total="Number(seatTotal) || 0"
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="s => { seatQuery.pageSize = s; seatQuery.pageNum = 1; loadSeats() }"
            @current-change="p => { seatQuery.pageNum = p; loadSeats() }"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="技能组" name="skill">
        <div class="toolbar">
          <el-input v-model="skillQuery.keyword" placeholder="编码 / 名称" clearable style="width: 180px" @keyup.enter="loadSkills" />
          <el-button type="primary" @click="loadSkills">查询</el-button>
          <div class="flex-1"></div>
          <el-button type="primary" v-perm="'btn.tenant.seat.skill'" @click="openSkillDialog()">新增技能组</el-button>
        </div>
        <el-table v-loading="skillLoading" :data="skillRows" border>
          <el-table-column prop="groupCode" label="编码" width="120" />
          <el-table-column prop="groupName" label="名称" min-width="140" />
          <el-table-column prop="providerSkillId" label="线路商技能组ID" min-width="150">
            <template #default="{ row }">{{ row.providerSkillId || '—' }}</template>
          </el-table-column>
          <el-table-column prop="strategy" label="分配策略" width="130" />
          <el-table-column prop="priority" label="优先级" width="80" align="center" />
          <el-table-column label="状态" width="80" align="center">
            <template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template>
          </el-table-column>
          <el-table-column label="操作" width="130">
            <template #default="{ row }">
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.skill'" @click="openSkillDialog(row)">编辑</el-button>
              <el-button type="text" size="small" class="del-btn" v-perm="'btn.tenant.seat.skill'" @click="removeSkill(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="tip-line">技能组编码用于 SKILL 分配策略匹配；线路商技能组ID 留空时拨号回退系统配置</div>
      </el-tab-pane>

      <el-tab-pane label="状态看板" name="state">
        <div class="toolbar">
          <el-select v-model="stateQuery.state" placeholder="全部状态" clearable style="width: 140px" @change="loadStatePage">
            <el-option v-for="s in stateOptions" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
          <el-input v-model="stateQuery.keyword" placeholder="坐席号 / 姓名" clearable style="width: 160px" @keyup.enter="loadStatePage" />
          <el-button type="primary" @click="loadStatePage">刷新</el-button>
          <div class="flex-1"></div>
          <el-button @click="loadStats">刷新汇总</el-button>
        </div>
        <el-table v-loading="stateLoading" :data="stateRows" border>
          <el-table-column prop="seatNo" label="坐席号" width="100" />
          <el-table-column prop="seatName" label="坐席" min-width="120" />
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <span class="state-dot" :class="stateClass(row.state)"></span>
              <span>{{ stateText(row.state) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="持续时长" width="100" align="center">
            <template #default="{ row }">{{ durationText(row.stateDuration) }}</template>
          </el-table-column>
          <el-table-column label="并发" width="80" align="center">
            <template #default="{ row }">{{ row.concurrencyUsed || 0 }} / {{ row.maxConcurrent || 1 }}</template>
          </el-table-column>
          <el-table-column prop="breakReason" label="小休原因" min-width="110">
            <template #default="{ row }">{{ row.breakReason || '—' }}</template>
          </el-table-column>
          <el-table-column label="最近心跳" width="150">
            <template #default="{ row }">{{ formatTime(row.heartbeatTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="150">
            <template #default="{ row }">
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.force'" @click="openForce(row, 'OFFLINE')">强制下线</el-button>
              <el-button type="text" size="small" v-perm="'btn.tenant.seat.force'" @click="openForce(row, 'BREAK')">强制小休</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination
            v-if="Number(stateTotal) > 0"
            background
            :current-page="stateQuery.pageNum"
            :page-size="stateQuery.pageSize"
            :total="Number(stateTotal) || 0"
            layout="total, prev, pager, next"
            @current-change="p => { stateQuery.pageNum = p; loadStatePage() }"
          />
        </div>
      </el-tab-pane>

      <el-tab-pane label="工时报表" name="worktime">
        <div class="toolbar">
          <el-date-picker v-model="workRange" type="daterange" value-format="YYYY-MM-DD" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 260px" />
          <el-button type="primary" @click="loadWorktime">查询</el-button>
        </div>
        <el-table v-loading="workLoading" :data="workRows" border empty-text="暂无工时流水">
          <el-table-column label="日期" width="110"><template #default="{ row }">{{ row.workDate }}</template></el-table-column>
          <el-table-column prop="seatNo" label="坐席号" width="100" />
          <el-table-column prop="seatName" label="坐席" min-width="120" />
          <el-table-column label="在线" width="90" align="right"><template #default="{ row }">{{ durationText(row.onlineSec) }}</template></el-table-column>
          <el-table-column label="空闲" width="90" align="right"><template #default="{ row }">{{ durationText(row.idleSec) }}</template></el-table-column>
          <el-table-column label="振铃" width="90" align="right"><template #default="{ row }">{{ durationText(row.ringingSec) }}</template></el-table-column>
          <el-table-column label="通话" width="90" align="right"><template #default="{ row }">{{ durationText(row.talkSec) }}</template></el-table-column>
          <el-table-column label="话后" width="90" align="right"><template #default="{ row }">{{ durationText(row.acwSec) }}</template></el-table-column>
          <el-table-column label="小休" width="90" align="right"><template #default="{ row }">{{ durationText(row.breakSec) }}</template></el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <!-- 坐席编辑 -->
    <el-dialog v-model="seatDialogVisible" :title="seatForm.id ? '编辑坐席' : '新增坐席'" width="640px" destroy-on-close>
      <el-form :model="seatForm" label-width="96px">
        <el-form-item label="坐席号">
          <el-input v-model="seatForm.seatNo" :disabled="!!seatForm.id" placeholder="留空自动生成（应用前缀+序号）" maxlength="32" />
        </el-form-item>
        <el-form-item label="坐席名称">
          <el-input v-model="seatForm.seatName" placeholder="默认取员工姓名" maxlength="64" />
        </el-form-item>
        <el-form-item label="关联员工">
          <el-select v-model="seatForm.userId" filterable :disabled="!!seatForm.id" placeholder="按姓名/手机号搜索" style="width: 100%" @change="handleUserChange">
            <el-option v-for="u in userOptions" :key="u.userId" :label="(u.userName || u.realName || u.userId) + (u.deptName ? '（' + u.deptName + '）' : '')" :value="u.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="部门">
          <el-input v-model="seatForm.deptName" placeholder="选择员工后自动带出" />
        </el-form-item>
        <el-form-item label="所属应用">
          <el-select v-model="seatForm.appId" placeholder="不绑定则占用租户级配额" clearable style="width: 100%">
            <el-option v-for="a in apps" :key="a.id" :label="a.appName + (a.seatQuota ? '（' + (a.seatUsed || 0) + '/' + a.seatQuota + '）' : '')" :value="String(a.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="分机号">
          <el-input v-model="seatForm.extension" placeholder="软电话分机（选填）" maxlength="32" />
        </el-form-item>
        <el-form-item label="座席账号">
          <el-input v-model="seatForm.staffId" placeholder="线路商侧座席账号（选填）" maxlength="128" />
        </el-form-item>
        <el-form-item label="最大并发">
          <el-input-number v-model="seatForm.maxConcurrent" :min="1" :max="10" controls-position="right" style="width: 150px" />
          <span class="field-tip inline">默认 1，超过 1 才允许并行接听</span>
        </el-form-item>
        <el-form-item label="日呼叫上限">
          <el-input-number v-model="seatForm.dailyCallLimit" :min="0" :max="99999" controls-position="right" style="width: 150px" />
          <span class="field-tip inline">0 = 不限</span>
        </el-form-item>
        <el-form-item label="坐席类型">
          <el-radio-group v-model="seatForm.seatType">
            <el-radio label="NORMAL">普通坐席</el-radio>
            <el-radio label="SUPERVISOR">班长</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="技能组">
          <div class="skill-edit-list">
            <div v-for="(item, i) in seatForm.skillGroups" :key="i" class="skill-edit-row">
              <el-select v-model="item.skillGroupId" placeholder="选择技能组" style="width: 200px">
                <el-option v-for="s in skills" :key="s.id" :label="s.groupName" :value="String(s.id)" />
              </el-select>
              <el-select v-model="item.level" style="width: 100px">
                <el-option v-for="l in [1,2,3,4,5]" :key="l" :label="'等级 ' + l" :value="l" />
              </el-select>
              <el-checkbox v-model="item.isPrimary" @change="v => handlePrimaryChange(i, v)">主技能组</el-checkbox>
              <el-button type="text" class="del-btn" @click="seatForm.skillGroups.splice(i, 1)">移除</el-button>
            </div>
            <el-button type="text" @click="seatForm.skillGroups.push({ skillGroupId: '', level: 1, isPrimary: false })">+ 添加技能组</el-button>
          </div>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="seatForm.remark" type="textarea" :rows="2" maxlength="255" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="seatDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="seatSaving" @click="saveSeat">确定</el-button>
      </template>
    </el-dialog>

    <!-- 技能组编辑 -->
    <el-dialog v-model="skillDialogVisible" :title="skillForm.id ? '编辑技能组' : '新增技能组'" width="500px" destroy-on-close>
      <el-form :model="skillForm" label-width="120px">
        <el-form-item label="技能组编码"><el-input v-model="skillForm.groupCode" placeholder="如 VIP / COMPLAINT" maxlength="32" /></el-form-item>
        <el-form-item label="技能组名称"><el-input v-model="skillForm.groupName" maxlength="64" /></el-form-item>
        <el-form-item label="线路商技能组ID"><el-input v-model="skillForm.providerSkillId" placeholder="选填，拨号时优先使用" maxlength="64" /></el-form-item>
        <el-form-item label="分配策略">
          <el-select v-model="skillForm.strategy" style="width: 100%">
            <el-option label="最长空闲" value="LONGEST_IDLE" />
            <el-option label="轮询" value="ROUND_ROBIN" />
            <el-option label="最少通话" value="LEAST_CALLS" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级"><el-input-number v-model="skillForm.priority" :min="1" :max="9999" controls-position="right" style="width: 150px" /></el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="skillForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="skillDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="skillSaving" @click="saveSkill">确定</el-button>
      </template>
    </el-dialog>

    <!-- 改坐席号 -->
    <el-dialog v-model="changeNoVisible" title="修改坐席号" width="420px">
      <el-input v-model="changeNoValue" placeholder="2-32 位字母、数字、下划线或短横线" maxlength="32" />
      <template #footer>
        <el-button @click="changeNoVisible = false">取消</el-button>
        <el-button type="primary" @click="submitChangeNo">确定</el-button>
      </template>
    </el-dialog>

    <!-- 强制下线 / 小休 -->
    <el-dialog v-model="forceVisible" :title="forceForm.state === 'OFFLINE' ? '强制下线' : '强制小休'" width="440px">
      <div class="force-tip">坐席：{{ forceForm.seatName }}（{{ forceForm.seatNo }}）</div>
      <el-input v-model="forceForm.reason" type="textarea" :rows="2" placeholder="请填写原因（必填）" maxlength="128" />
      <template #footer>
        <el-button @click="forceVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForce">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getWhSeatPageAPI, saveWhSeatAPI, updateWhSeatAPI, changeWhSeatStatusAPI, deleteWhSeatAPI,
  changeWhSeatNoAPI, getWhSeatSkillPageAPI, saveWhSeatSkillAPI, deleteWhSeatSkillAPI,
  getWhSeatStatePageAPI, forceWhSeatStateAPI, getWhSeatStatisticsAPI, getWhSeatWorktimeAPI
} from '@/api/wh/seat'
import { getWhSelectorUsersAPI, getWhTenantAppListAPI } from '@/api/wh'

export default {
  name: 'WhTenantSeat',
  data() {
    return {
      activeTab: 'seat',
      stats: {},
      apps: [],
      skills: [],
      userOptions: [],
      seatLoading: false,
      seatRows: [],
      seatTotal: 0,
      seatQuery: { keyword: '', appId: '', skillGroupId: '', status: '', pageNum: 1, pageSize: 10 },
      seatDialogVisible: false,
      seatSaving: false,
      seatForm: this.emptySeat(),
      skillLoading: false,
      skillRows: [],
      skillTotal: 0,
      skillQuery: { keyword: '', pageNum: 1, pageSize: 100 },
      skillDialogVisible: false,
      skillSaving: false,
      skillForm: this.emptySkill(),
      stateLoading: false,
      stateRows: [],
      stateTotal: 0,
      stateQuery: { state: '', keyword: '', pageNum: 1, pageSize: 50 },
      stateOptions: [
        { label: '空闲', value: 'IDLE' }, { label: '振铃', value: 'RINGING' },
        { label: '通话中', value: 'TALKING' }, { label: '话后处理', value: 'ACW' },
        { label: '小休', value: 'BREAK' }, { label: '离线', value: 'OFFLINE' }
      ],
      workRange: [],
      workLoading: false,
      workRows: [],
      changeNoVisible: false,
      changeNoValue: '',
      changeNoRow: null,
      forceVisible: false,
      forceForm: { seatId: '', seatNo: '', seatName: '', state: 'OFFLINE', reason: '' }
    }
  },
  created() {
    this.loadStats()
    this.loadApps()
    this.loadSkills()
    this.loadUsers()
    this.loadSeats()
  },
  methods: {
    emptySeat() {
      return {
        id: null, seatNo: '', seatName: '', userId: '', userName: '', deptId: null, deptName: '',
        orgId: 0, appId: '', extension: '', staffId: '', maxConcurrent: 1, dailyCallLimit: 0,
        seatType: 'NORMAL', remark: '', skillGroups: []
      }
    },
    emptySkill() {
      return { id: null, groupCode: '', groupName: '', providerSkillId: '', strategy: 'LONGEST_IDLE', priority: 100, status: 1 }
    },
    async loadStats() {
      try {
        const r = await getWhSeatStatisticsAPI()
        if (r.code === 200) this.stats = r.data || {}
      } catch (e) { /* 汇总失败不影响列表 */ }
    },
    async loadApps() {
      try {
        const r = await getWhTenantAppListAPI()
        if (r.code === 200) this.apps = r.data || []
      } catch (e) { this.apps = [] }
    },
    async loadUsers() {
      try {
        const r = await getWhSelectorUsersAPI()
        if (r.code === 200) this.userOptions = r.data || []
      } catch (e) { this.userOptions = [] }
    },
    async loadSkills() {
      this.skillLoading = true
      try {
        const r = await getWhSeatSkillPageAPI(this.skillQuery)
        if (r.code === 200) {
          this.skillRows = (r.data && r.data.records) || []
          this.skillTotal = Number(r.data && r.data.total) || 0
          this.skills = this.skillRows
        }
      } finally {
        this.skillLoading = false
      }
    },
    async loadSeats() {
      this.seatLoading = true
      try {
        const r = await getWhSeatPageAPI(this.seatQuery)
        if (r.code === 200) {
          this.seatRows = (r.data && r.data.records) || []
          this.seatTotal = Number(r.data && r.data.total) || 0
        }
      } finally {
        this.seatLoading = false
      }
    },
    resetSeatQuery() {
      this.seatQuery = { keyword: '', appId: '', skillGroupId: '', status: '', pageNum: 1, pageSize: 10 }
      this.loadSeats()
    },
    handleTabChange(name) {
      if (name === 'state') { this.loadStats(); this.loadStatePage() }
      if (name === 'worktime' && !this.workRows.length) this.loadWorktime()
      if (name === 'skill') this.loadSkills()
    },
    openSeatDialog(row) {
      if (!row) {
        this.seatForm = this.emptySeat()
      } else {
        this.seatForm = {
          id: row.id,
          seatNo: row.seatNo || '',
          seatName: row.seatName || '',
          userId: row.userId || '',
          userName: row.userName || '',
          deptId: row.deptId || null,
          deptName: row.deptName || '',
          orgId: row.orgId || 0,
          appId: row.appId || '',
          extension: row.extension || '',
          staffId: row.staffId || '',
          maxConcurrent: row.maxConcurrent || 1,
          dailyCallLimit: row.dailyCallLimit || 0,
          seatType: row.seatType || 'NORMAL',
          remark: row.remark || '',
          skillGroups: (row.skillGroups || []).map(s => ({
            skillGroupId: String(s.skillGroupId), level: s.level || 1, isPrimary: !!s.isPrimary
          }))
        }
      }
      this.seatDialogVisible = true
    },
    handleUserChange(userId) {
      const user = this.userOptions.find(u => String(u.userId) === String(userId))
      if (!user) return
      this.seatForm.userName = user.userName || user.realName || ''
      this.seatForm.deptId = user.deptId || null
      this.seatForm.deptName = user.deptName || ''
      this.seatForm.orgId = user.orgId || 0
      if (!this.seatForm.seatName) this.seatForm.seatName = this.seatForm.userName
      if (!this.seatForm.seatNo && this.seatForm.userName) {
        this.seatForm.seatNo = ''
      }
    },
    handlePrimaryChange(index, checked) {
      if (checked) {
        this.seatForm.skillGroups.forEach((item, i) => { if (i !== index) item.isPrimary = false })
      }
    },
    saveSeat() {
      if (!this.seatForm.userId) { this.$message.warning('请选择关联员工'); return }
      const payload = {
        ...this.seatForm,
        appId: this.seatForm.appId || null,
        orgId: this.seatForm.orgId || 0,
        skillGroups: this.seatForm.skillGroups
          .filter(s => s.skillGroupId)
          .map(s => ({ skillGroupId: s.skillGroupId, level: s.level, isPrimary: s.isPrimary ? 1 : 0 }))
      }
      this.seatSaving = true
      const api = this.seatForm.id ? updateWhSeatAPI : saveWhSeatAPI
      api(payload).then(r => {
        if (r.code === 200) {
          this.$message.success('已保存')
          this.seatDialogVisible = false
          this.loadSeats()
          this.loadStats()
        }
      }).finally(() => { this.seatSaving = false })
    },
    toggleSeatStatus(row) {
      const target = row.status === 'ENABLED' ? 'DISABLED' : 'ENABLED'
      const action = target === 'DISABLED' ? '停用（会强制下线）' : '启用'
      this.$confirm(`确认${action}坐席 ${row.seatNo}？`, '变更坐席状态', { type: 'warning' })
        .then(() => changeWhSeatStatusAPI(row.id, target))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已更新')
            this.loadSeats()
            this.loadStats()
          }
        })
        .catch(() => {})
    },
    removeSeat(row) {
      this.$confirm(`确认删除坐席 ${row.seatNo}？历史通话记录会保留。`, '删除坐席', { type: 'warning' })
        .then(() => deleteWhSeatAPI(row.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已删除')
            this.loadSeats()
            this.loadStats()
          }
        })
        .catch(() => {})
    },
    openChangeNo(row) {
      this.changeNoRow = row
      this.changeNoValue = row.seatNo
      this.changeNoVisible = true
    },
    submitChangeNo() {
      if (!this.changeNoValue || this.changeNoValue.length < 2) { this.$message.warning('请输入合法坐席号'); return }
      changeWhSeatNoAPI(this.changeNoRow.id, this.changeNoValue).then(r => {
        if (r.code === 200) {
          this.$message.success('坐席号已修改')
          this.changeNoVisible = false
          this.loadSeats()
        }
      })
    },
    openSkillDialog(row) {
      this.skillForm = row ? { ...row } : this.emptySkill()
      this.skillDialogVisible = true
    },
    saveSkill() {
      if (!this.skillForm.groupCode || !this.skillForm.groupName) {
        this.$message.warning('请填写技能组编码与名称')
        return
      }
      this.skillSaving = true
      saveWhSeatSkillAPI(this.skillForm).then(r => {
        if (r.code === 200) {
          this.$message.success('已保存')
          this.skillDialogVisible = false
          this.loadSkills()
        }
      }).finally(() => { this.skillSaving = false })
    },
    removeSkill(row) {
      this.$confirm(`确认删除技能组「${row.groupName}」？`, '删除技能组', { type: 'warning' })
        .then(() => deleteWhSeatSkillAPI(row.id))
        .then(r => {
          if (r && r.code === 200) {
            this.$message.success('已删除')
            this.loadSkills()
          }
        })
        .catch(() => {})
    },
    async loadStatePage() {
      this.stateLoading = true
      try {
        const r = await getWhSeatStatePageAPI(this.stateQuery)
        if (r.code === 200) {
          this.stateRows = (r.data && r.data.records) || []
          this.stateTotal = Number(r.data && r.data.total) || 0
        }
      } finally {
        this.stateLoading = false
      }
    },
    openForce(row, state) {
      this.forceForm = { seatId: row.seatId, seatNo: row.seatNo, seatName: row.seatName, state, reason: '' }
      this.forceVisible = true
    },
    submitForce() {
      if (!this.forceForm.reason.trim()) { this.$message.warning('请填写原因'); return }
      forceWhSeatStateAPI({
        seatId: this.forceForm.seatId,
        state: this.forceForm.state,
        reason: this.forceForm.reason
      }).then(r => {
        if (r.code === 200) {
          this.$message.success('已执行')
          this.forceVisible = false
          this.loadStatePage()
          this.loadStats()
        }
      })
    },
    async loadWorktime() {
      const params = {}
      if (this.workRange && this.workRange.length === 2) {
        params.startDate = this.workRange[0]
        params.endDate = this.workRange[1]
      }
      this.workLoading = true
      try {
        const r = await getWhSeatWorktimeAPI(params)
        if (r.code === 200) this.workRows = r.data || []
      } finally {
        this.workLoading = false
      }
    },
    stateText(s) {
      return { OFFLINE: '离线', IDLE: '空闲', RINGING: '振铃', TALKING: '通话中', ACW: '话后处理', BREAK: '小休' }[s] || s || '离线'
    },
    stateClass(s) {
      return {
        OFFLINE: 'is-offline', IDLE: 'is-idle', RINGING: 'is-ringing',
        TALKING: 'is-talking', ACW: 'is-acw', BREAK: 'is-break'
      }[s] || 'is-offline'
    },
    durationText(sec) {
      const s = Number(sec) || 0
      if (!s) return '0 分'
      const h = Math.floor(s / 3600)
      const m = Math.floor((s % 3600) / 60)
      return h ? `${h} 时 ${m} 分` : `${m} 分`
    },
    formatTime(t) {
      if (!t) return '—'
      const d = new Date(t)
      if (isNaN(d.getTime())) return String(t).slice(0, 16).replace('T', ' ')
      const p = n => String(n).padStart(2, '0')
      return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
    }
  }
}
</script>

<style lang="scss" scoped>
.tenant-page { padding: 20px; }
.page-head { display: flex; justify-content: space-between; gap: 24px; align-items: flex-start; margin-bottom: 12px; }
.page-head h2 { margin: 0; font-size: 20px; color: #1f2937; }
.page-head p { margin: 6px 0 0; color: #667085; font-size: 13px; }
.stat-strip { display: flex; flex-wrap: wrap; gap: 10px; }
.stat-item { min-width: 84px; padding: 8px 12px; border: 1px solid #eaecf0; border-radius: 8px; background: #fcfdff; display: flex; flex-direction: column; gap: 2px; }
.stat-label { color: #667085; font-size: 12px; }
.stat-item b { font-size: 20px; color: #1f2937; font-variant-numeric: tabular-nums; }
.toolbar { display: flex; flex-wrap: wrap; gap: 10px; align-items: center; margin-bottom: 12px; }
.flex-1 { flex: 1; }
.sub { color: #98a2b3; font-size: 12px; }
.muted { color: #98a2b3; }
.del-btn { color: #d92d20; }
.skill-tag { margin-right: 4px; margin-bottom: 2px; }
.state-dot { display: inline-block; width: 8px; height: 8px; border-radius: 50%; margin-right: 5px; background: #98a2b3; }
.state-dot.is-idle { background: #12b76a; }
.state-dot.is-ringing { background: #f79009; }
.state-dot.is-talking { background: #2563eb; }
.state-dot.is-acw { background: #7a5af8; }
.state-dot.is-break { background: #f04438; }
.state-dot.is-offline { background: #98a2b3; }
.skill-edit-list { display: flex; flex-direction: column; gap: 8px; }
.skill-edit-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.field-tip { color: #98a2b3; font-size: 12px; }
.field-tip.inline { margin-left: 10px; }
.force-tip { color: #344054; margin-bottom: 10px; font-size: 13px; }
.tip-line { margin-top: 10px; color: #98a2b3; font-size: 12px; }
.pager { display: flex; justify-content: flex-end; padding-top: 12px; }
.link-text { color: #2563eb; }
</style>
