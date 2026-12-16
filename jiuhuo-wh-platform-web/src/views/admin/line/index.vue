<template>
  <div class="line-wrap">
    <div class="wh-page-head">
      <h2 class="wh-page-title">线路管理</h2>
      <div class="head-actions">
        <el-tag :type="routingEnabled ? 'success' : 'info'" effect="plain">
          选路总开关：{{ routingEnabled ? '已开启' : '已关闭' }}
        </el-tag>
        <el-tag effect="plain">
          计费切片：{{ options.billingStep || 6 }} 秒{{ options.billingStep === 60 ? '（回退口径）' : '' }}
        </el-tag>
        <el-button plain @click="refreshAll"><el-icon><Refresh /></el-icon><span>刷新</span></el-button>
        <el-button type="primary" v-perm="'btn.platform.line.add'" @click="openCreate">
          <el-icon><Plus /></el-icon><span>新增线路</span>
        </el-button>
      </div>
    </div>

    <div class="summary-row">
      <div class="summary-card">
        <span class="summary-label">线路总数</span>
        <b class="summary-num">{{ summary.total || 0 }}</b>
      </div>
      <div class="summary-card is-healthy">
        <span class="summary-label">健康</span>
        <b class="summary-num">{{ summary.healthy || 0 }}</b>
      </div>
      <div class="summary-card is-degraded">
        <span class="summary-label">降级</span>
        <b class="summary-num">{{ summary.degraded || 0 }}</b>
      </div>
      <div class="summary-card is-offline">
        <span class="summary-label">离线</span>
        <b class="summary-num">{{ summary.offline || 0 }}</b>
      </div>
      <div class="summary-card is-unknown">
        <span class="summary-label">未探测</span>
        <b class="summary-num">{{ summary.unknown || 0 }}</b>
      </div>
    </div>

    <div class="toolbar">
      <wh-tenant-select v-model="query.tenantId" placeholder="全部租户" width="200px" @change="search" />
      <el-input v-model="query.keyword" placeholder="编码 / 名称" clearable style="width: 180px" @keyup.enter="search" />
      <el-select v-model="query.provider" placeholder="线路商" clearable style="width: 150px">
        <el-option v-for="p in options.providers" :key="p.value" :label="p.label" :value="p.value" />
      </el-select>
      <el-select v-model="query.state" placeholder="健康状态" clearable style="width: 130px">
        <el-option v-for="s in options.states" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-select v-model="query.status" placeholder="启停状态" clearable style="width: 120px">
        <el-option label="启用" :value="1" />
        <el-option label="停用" :value="0" />
      </el-select>
      <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
      <el-button @click="resetQuery">重置</el-button>
    </div>

    <el-table v-loading="loading" :data="list" border stripe style="width: 100%">
      <el-table-column prop="lineCode" label="编码" min-width="120" />
      <el-table-column prop="lineName" label="名称" min-width="150" />
      <el-table-column label="线路商" width="120">
        <template #default="{ row }">
          <el-tag effect="light" size="small">{{ providerText(row.provider) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="归属" min-width="150">
        <template #default="{ row }">
          <div class="cell-main">{{ row.ownerUserName || row.ownerType || '-' }}</div>
          <div class="cell-sub">租户 {{ row.tenantId || 0 }}<template v-if="row.orgName"> · {{ row.orgName }}</template></div>
        </template>
      </el-table-column>
      <el-table-column label="默认号码" width="130">
        <template #default="{ row }">
          <div>{{ row.defaultNumber || '-' }}</div>
          <div class="cell-sub">共 {{ row.numberCount || 0 }} 个</div>
        </template>
      </el-table-column>
      <el-table-column label="并发" width="110" align="center">
        <template #default="{ row }">
          {{ row.concurrencyUsed || 0 }} / {{ row.concurrencyLimit > 0 ? row.concurrencyLimit : '不限' }}
        </template>
      </el-table-column>
      <el-table-column label="健康灯" width="96" align="center">
        <template #default="{ row }">
          <span class="state-dot" :class="'is-' + (row.state || 'UNKNOWN').toLowerCase()"></span>
          <span class="state-text">{{ stateText(row.state) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="失败率" width="88" align="right">
        <template #default="{ row }">{{ Number(row.failRate || 0).toFixed(1) }}%</template>
      </el-table-column>
      <el-table-column label="最近拨测" width="150">
        <template #default="{ row }">{{ fmtTime(row.lastProbeTime) }}</template>
      </el-table-column>
      <el-table-column prop="todayCallCount" label="今日通话" width="90" align="right" />
      <el-table-column label="今日成本" width="100" align="right">
        <template #default="{ row }">{{ money(row.todayCost, 4) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button link type="primary" v-perm="'btn.platform.line.edit'" @click="openEdit(row)">编辑</el-button>
          <el-button link type="primary" v-perm="'btn.platform.line.probe'" @click="probe(row)">拨测</el-button>
          <el-dropdown trigger="click" @command="cmd => handleCommand(cmd, row)">
            <el-button link type="primary">更多<el-icon><ArrowDown /></el-icon></el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="probeHttp">HTTP 拨测</el-dropdown-item>
                <el-dropdown-item command="testCall" v-if="options.testCallEnabled">试呼拨测</el-dropdown-item>
                <el-dropdown-item command="group">主备组</el-dropdown-item>
                <el-dropdown-item command="rate">费率</el-dropdown-item>
                <el-dropdown-item command="bind">绑定</el-dropdown-item>
                <el-dropdown-item command="toggle" divided>{{ row.status === 1 ? '停用' : '启用' }}</el-dropdown-item>
                <el-dropdown-item command="delete" v-if="row.status !== 1">删除</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </template>
      </el-table-column>
      <template #empty><div class="empty">暂无线路，请先新增</div></template>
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

    <!-- 新增/编辑 -->
    <el-dialog v-model="editVisible" :title="form.id ? '编辑线路' : '新增线路'" width="880px" :close-on-click-modal="false">
      <el-form ref="editFormRef" :model="form" :rules="formRules" label-width="110px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="线路编码" prop="lineCode">
              <el-input v-model="form.lineCode" placeholder="如 SH-TEL-01" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="线路名称" prop="lineName">
              <el-input v-model="form.lineName" placeholder="如 上海电信中继01" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="线路类型">
              <el-select v-model="form.lineType" style="width: 100%">
                <el-option v-for="t in options.lineTypes" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="线路商" prop="provider">
              <el-select v-model="form.provider" style="width: 100%">
                <el-option v-for="p in options.providers" :key="p.value" :label="p.label" :value="p.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="线路商账号" prop="accountId">
              <el-select v-model="form.accountId" style="width: 100%" filterable>
                <el-option v-for="a in accountOptions" :key="a.id" :label="a.accountName" :value="String(a.id)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="主备组">
              <el-select v-model="form.groupId" clearable style="width: 100%">
                <el-option v-for="g in groups" :key="g.id" :label="g.groupName + '（' + g.groupCode + '）'" :value="String(g.id)" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="组内角色">
              <el-select v-model="form.groupRole" style="width: 100%">
                <el-option label="主线路" value="PRIMARY" />
                <el-option label="备线路" value="BACKUP" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="优先级">
              <el-input-number v-model="form.priority" :min="0" :max="9999" />
              <span class="inline-hint">数值小者优先</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属类型">
              <el-select v-model="form.ownerType" style="width: 100%">
                <el-option label="平台自持" value="PLATFORM" />
                <el-option label="租户专属" value="TENANT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属租户">
              <el-input v-model="form.tenantId" placeholder="0 = 平台通用" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属人">
              <el-input v-model="form.ownerUserName" placeholder="维护责任人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="归属人ID">
              <el-input v-model="form.ownerUserId" placeholder="可选，员工 id" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="并发上限">
              <el-input-number v-model="form.concurrencyLimit" :min="0" :max="100000" />
              <span class="inline-hint">0 = 不限</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="QPS 上限">
              <el-input-number v-model="form.qpsLimit" :min="0" :max="100000" />
              <span class="inline-hint">0 = 不限</span>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="落地区域">
              <el-input v-model="form.region" placeholder="如 上海" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="能力方向">
              <el-select v-model="form.direction" style="width: 100%">
                <el-option label="外呼" value="OUT" />
                <el-option label="呼入" value="IN" />
                <el-option label="双向" value="BOTH" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="协议参数">
              <el-input v-model="form.protocolJson" type="textarea" :rows="4"
                placeholder='JSON，如 {"endpoint":"https://...","action":"MakeCall","timeoutMs":8000}' />
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="备注">
              <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="200" show-word-limit />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="sub-title">号码池</div>
        <el-table :data="form.numbers" border size="small">
          <el-table-column label="号码" min-width="180">
            <template #default="{ row }">
              <el-input v-model="row.phoneNo" placeholder="外显号码" />
            </template>
          </el-table-column>
          <el-table-column label="默认外显" width="100" align="center">
            <template #default="{ row }">
              <el-radio v-model="defaultNumberIndex" :label="row.__index" @change="markDefault(row)">&nbsp;</el-radio>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="120">
            <template #default="{ row }">
              <el-select v-model="row.numberType" style="width: 100%">
                <el-option label="DID" value="DID" />
                <el-option label="400" value="400" />
                <el-option label="手机" value="MOBILE" />
              </el-select>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="80" align="center">
            <template #default="{ $index }">
              <el-button link type="danger" @click="removeNumberRow($index)">移除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-button class="add-number" plain size="small" @click="addNumberRow">+ 添加号码</el-button>
      </el-form>
      <template #footer>
        <el-button @click="editVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="线路详情" size="720px">
      <div v-if="detail.id" v-loading="detailLoading">
        <div class="detail-head">
          <div>
            <b>{{ detail.lineName }}</b>
            <span class="cell-sub">{{ detail.lineCode }} · {{ providerText(detail.provider) }}</span>
          </div>
          <span class="state-dot" :class="'is-' + (detail.state || 'UNKNOWN').toLowerCase()"></span>
          <el-tag size="small" :type="stateTagType(detail.state)">{{ stateText(detail.state) }}</el-tag>
        </div>
        <el-descriptions :column="2" border size="small" class="detail-desc">
          <el-descriptions-item label="归属">{{ detail.ownerUserName || '-' }}（租户 {{ detail.tenantId || 0 }}）</el-descriptions-item>
          <el-descriptions-item label="号码">{{ detail.defaultNumber || '-' }}（共 {{ detail.numberCount || 0 }}）</el-descriptions-item>
          <el-descriptions-item label="并发">{{ detail.concurrencyUsed || 0 }} / {{ detail.concurrencyLimit > 0 ? detail.concurrencyLimit : '不限' }}</el-descriptions-item>
          <el-descriptions-item label="失败率">{{ Number(detail.failRate || 0).toFixed(1) }}%</el-descriptions-item>
          <el-descriptions-item label="今日通话">{{ detail.todayCallCount || 0 }}</el-descriptions-item>
          <el-descriptions-item label="今日成本">{{ money(detail.todayCost, 4) }} 元</el-descriptions-item>
          <el-descriptions-item label="最近拨测">{{ fmtTime(detail.lastProbeTime) }}</el-descriptions-item>
          <el-descriptions-item label="最近错误">{{ detail.lastErrorMsg || '-' }}</el-descriptions-item>
        </el-descriptions>

        <div class="sub-title">号码池</div>
        <el-table :data="detail.numbers || []" border size="small">
          <el-table-column prop="phoneNo" label="号码" min-width="140" />
          <el-table-column prop="numberType" label="类型" width="90" />
          <el-table-column label="默认" width="70" align="center">
            <template #default="{ row }">{{ row.isDefault === 1 ? '是' : '-' }}</template>
          </el-table-column>
          <el-table-column prop="status" label="状态" width="70" align="center" />
        </el-table>

        <div class="sub-title">最近拨测</div>
        <el-table :data="detail.recentProbes || []" border size="small">
          <el-table-column prop="probeType" label="类型" width="80" />
          <el-table-column prop="result" label="结果" width="80">
            <template #default="{ row }">
              <el-tag size="small" :type="row.result === 'SUCCESS' ? 'success' : 'danger'">{{ row.result }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="rttMs" label="耗时(ms)" width="90" align="right" />
          <el-table-column prop="errorMsg" label="失败原因" min-width="160" />
          <el-table-column label="时间" width="150">
            <template #default="{ row }">{{ fmtTime(row.probeTime) }}</template>
          </el-table-column>
        </el-table>

        <div class="sub-title">事件时间线</div>
        <el-table :data="detail.events || []" border size="small">
          <el-table-column prop="eventType" label="事件" width="110" />
          <el-table-column prop="fromState" label="原状态" width="90" />
          <el-table-column prop="toState" label="新状态" width="90" />
          <el-table-column prop="reason" label="原因" min-width="180" />
          <el-table-column label="时间" width="150">
            <template #default="{ row }">{{ fmtTime(row.eventTime) }}</template>
          </el-table-column>
        </el-table>
      </div>
    </el-drawer>

    <!-- 主备组抽屉 -->
    <el-drawer v-model="groupVisible" title="主备组" size="900px">
      <div class="drawer-toolbar">
        <el-button type="primary" size="small" @click="openGroupCreate">新建主备组</el-button>
        <el-button size="small" @click="loadGroups">刷新</el-button>
      </div>
      <el-table :data="groups" border size="small" @row-click="showMembers">
        <el-table-column prop="groupCode" label="组编码" width="120" />
        <el-table-column prop="groupName" label="组名称" min-width="140" />
        <el-table-column label="生效线路" min-width="130">
          <template #default="{ row }">{{ row.activeLineCode || '-' }}</template>
        </el-table-column>
        <el-table-column prop="failoverMode" label="切换" width="80" />
        <el-table-column prop="failbackMode" label="回切" width="80" />
        <el-table-column prop="switchCooldownSec" label="冷却(s)" width="80" align="right" />
        <el-table-column label="状态" width="70" align="center">
          <template #default="{ row }">{{ row.status === 1 ? '启用' : '停用' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openGroupEdit(row)">编辑</el-button>
            <el-button link type="primary" v-perm="'btn.platform.line.switch'" @click="openSwitch(row)">切换</el-button>
            <el-button link type="primary" v-perm="'btn.platform.line.switch'" @click="doFailback(row)">回切</el-button>
            <el-button link type="danger" @click="removeGroup(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><div class="empty">暂无主备组</div></template>
      </el-table>

      <div class="sub-title">组成员</div>
      <el-table :data="groupMembers" border size="small">
        <el-table-column prop="lineCode" label="编码" width="120" />
        <el-table-column prop="lineName" label="名称" min-width="140" />
        <el-table-column prop="role" label="角色" width="90" />
        <el-table-column prop="priority" label="优先级" width="80" align="right" />
        <el-table-column prop="state" label="健康" width="100" />
        <el-table-column prop="status" label="启停" width="70" align="center" />
      </el-table>
    </el-drawer>

    <el-dialog v-model="groupFormVisible" :title="groupForm.id ? '编辑主备组' : '新建主备组'" width="620px">
      <el-form :model="groupForm" label-width="110px">
        <el-form-item label="组编码"><el-input v-model="groupForm.groupCode" /></el-form-item>
        <el-form-item label="组名称"><el-input v-model="groupForm.groupName" /></el-form-item>
        <el-form-item label="归属租户"><el-input v-model="groupForm.tenantId" placeholder="0 = 平台通用" /></el-form-item>
        <el-form-item label="生效线路">
          <el-select v-model="groupForm.activeLineId" clearable style="width: 100%">
            <el-option v-for="l in allLines" :key="l.id" :label="l.lineCode + ' · ' + l.lineName" :value="String(l.id)" />
          </el-select>
        </el-form-item>
        <el-form-item label="选路策略">
          <el-select v-model="groupForm.selectMode" style="width: 100%">
            <el-option label="优先级" value="PRIORITY" />
            <el-option label="加权" value="WEIGHTED" />
            <el-option label="轮询" value="ROUND_ROBIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="故障切换">
          <el-select v-model="groupForm.failoverMode" style="width: 100%">
            <el-option label="自动" value="AUTO" />
            <el-option label="人工" value="MANUAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="回切策略">
          <el-select v-model="groupForm.failbackMode" style="width: 100%">
            <el-option label="人工" value="MANUAL" />
            <el-option label="自动" value="AUTO" />
          </el-select>
        </el-form-item>
        <el-form-item label="失败阈值"><el-input-number v-model="groupForm.failThreshold" :min="1" :max="20" /></el-form-item>
        <el-form-item label="恢复阈值"><el-input-number v-model="groupForm.recoverThreshold" :min="1" :max="20" /></el-form-item>
        <el-form-item label="稳定时长(s)"><el-input-number v-model="groupForm.recoverStableSec" :min="0" :max="86400" /></el-form-item>
        <el-form-item label="冷却时间(s)"><el-input-number v-model="groupForm.switchCooldownSec" :min="0" :max="3600" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="groupForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="groupFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="groupSaving" @click="submitGroup">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="switchVisible" title="主备切换" width="520px">
      <el-form :model="switchForm" label-width="90px">
        <el-form-item label="主备组">
          <el-input :model-value="switchForm.groupCode" disabled />
        </el-form-item>
        <el-form-item label="切换至">
          <el-select v-model="switchForm.toLineId" style="width: 100%">
            <el-option v-for="m in switchTargets" :key="m.lineId" :label="m.lineCode + ' · ' + m.lineName + '（' + m.state + '）'" :value="m.lineId" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因">
          <el-input v-model="switchForm.reason" type="textarea" :rows="2" maxlength="200" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="switchVisible = false">取消</el-button>
        <el-button type="primary" :loading="switching" @click="submitSwitch">确认切换</el-button>
      </template>
    </el-dialog>

    <!-- 费率抽屉 -->
    <el-drawer v-model="rateVisible" :title="'线路费率 · ' + (currentLine.lineName || '')" size="760px">
      <div class="drawer-toolbar">
        <el-button type="primary" size="small" v-perm="'btn.platform.line.rate'" @click="openRateCreate">新增费率</el-button>
        <el-button size="small" @click="loadRates">刷新</el-button>
        <span class="inline-hint">成本价仅平台端可见，不展示给租户</span>
      </div>
      <el-table :data="rateList" border size="small">
        <el-table-column prop="direction" label="方向" width="70" />
        <el-table-column prop="unitPrice" label="成本价(元/分钟)" width="130" align="right" />
        <el-table-column prop="minBillSec" label="最低计费(s)" width="100" align="right" />
        <el-table-column prop="minCharge" label="单次最低(元)" width="110" align="right" />
        <el-table-column prop="crossPeriod" label="跨时段" width="90" />
        <el-table-column label="优惠时段" width="130">
          <template #default="{ row }">{{ row.timeFrom || '-' }} ~ {{ row.timeTo || '-' }}</template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="80" align="right" />
        <el-table-column label="状态" width="70" align="center">
          <template #default="{ row }">{{ row.status === 1 ? '生效' : '停用' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openRateEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="removeRate(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty><div class="empty">暂无费率，未命中费率时线路成本记 0</div></template>
      </el-table>
    </el-drawer>

    <el-dialog v-model="rateFormVisible" :title="rateForm.id ? '编辑费率' : '新增费率'" width="620px">
      <el-form :model="rateForm" label-width="120px">
        <el-form-item label="方向">
          <el-select v-model="rateForm.direction" style="width: 100%">
            <el-option label="外呼" value="OUT" />
            <el-option label="呼入" value="IN" />
          </el-select>
        </el-form-item>
        <el-form-item label="成本价(元/分钟)">
          <el-input v-model="rateForm.unitPrice" placeholder="如 0.0800" />
        </el-form-item>
        <el-form-item label="最低计费(s)">
          <el-input-number v-model="rateForm.minBillSec" :min="0" :max="600" />
        </el-form-item>
        <el-form-item label="单次最低(元)">
          <el-input v-model="rateForm.minCharge" placeholder="0.0000" />
        </el-form-item>
        <el-form-item label="跨时段">
          <el-select v-model="rateForm.crossPeriod" style="width: 100%">
            <el-option label="按切片分段" value="SPLIT" />
            <el-option label="按起始时间定档" value="FIRST" />
          </el-select>
        </el-form-item>
        <el-form-item label="优惠时段">
          <el-input v-model="rateForm.timeFrom" placeholder="HH:mm，留空=全天" style="width: 120px" />
          <span class="inline-hint">至</span>
          <el-input v-model="rateForm.timeTo" placeholder="HH:mm" style="width: 120px" />
        </el-form-item>
        <el-form-item label="生效日期">
          <el-date-picker v-model="rateForm.effectiveFrom" type="date" value-format="YYYY-MM-DD" placeholder="开始" style="width: 160px" />
          <span class="inline-hint">至</span>
          <el-date-picker v-model="rateForm.effectiveTo" type="date" value-format="YYYY-MM-DD" placeholder="结束" style="width: 160px" />
        </el-form-item>
        <el-form-item label="适用租户">
          <el-input v-model="rateForm.tenantId" placeholder="0 = 通用" />
        </el-form-item>
        <el-form-item label="优先级"><el-input-number v-model="rateForm.priority" :min="0" :max="9999" /></el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="rateForm.status" :active-value="1" :inactive-value="0" active-text="生效" inactive-text="停用" />
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="rateForm.remark" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rateFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="rateSaving" @click="submitRate">保存</el-button>
      </template>
    </el-dialog>

    <!-- 绑定抽屉 -->
    <el-drawer v-model="bindVisible" :title="'线路绑定 · ' + (currentLine.lineName || '')" size="760px">
      <div class="drawer-toolbar">
        <el-button type="primary" size="small" v-perm="'btn.platform.line.bind'" @click="openBindCreate">新增绑定</el-button>
        <el-button size="small" @click="loadBinds">刷新</el-button>
      </div>
      <el-table :data="bindList" border size="small">
        <el-table-column prop="bindType" label="类型" width="90" />
        <el-table-column prop="bindId" label="对象ID" min-width="160" />
        <el-table-column prop="lineCode" label="线路" width="120" />
        <el-table-column prop="groupCode" label="主备组" width="120" />
        <el-table-column label="默认" width="70" align="center">
          <template #default="{ row }">{{ row.isDefault === 1 ? '是' : '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button link type="danger" @click="removeBind(row)">解绑</el-button>
          </template>
        </el-table-column>
        <template #empty><div class="empty">暂无绑定</div></template>
      </el-table>
    </el-drawer>

    <el-dialog v-model="bindFormVisible" title="新增绑定" width="520px">
      <el-form :model="bindForm" label-width="100px">
        <el-form-item label="绑定类型">
          <el-select v-model="bindForm.bindType" style="width: 100%">
            <el-option label="坐席" value="SEAT" />
            <el-option label="任务" value="TASK" />
            <el-option label="组织" value="ORG" />
          </el-select>
        </el-form-item>
        <el-form-item label="对象ID"><el-input v-model="bindForm.bindId" placeholder="坐席id / 任务id / 组织id" /></el-form-item>
        <el-form-item label="绑定租户"><el-input v-model="bindForm.tenantId" placeholder="0 = 平台通用" /></el-form-item>
        <el-form-item label="默认路由">
          <el-switch v-model="bindForm.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bindFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="bindSaving" @click="submitBind">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getLineOptionsAPI, getLinePageAPI, getLineDetailAPI, saveLineAPI, updateLineAPI,
  toggleLineStatusAPI, deleteLineAPI, probeLineAPI, getLineHealthPageAPI,
  getLineGroupPageAPI, saveLineGroupAPI, deleteLineGroupAPI,
  switchLineAPI, failbackLineAPI, getLineRatePageAPI, saveLineRateAPI, deleteLineRateAPI,
  getLineBindPageAPI, saveLineBindAPI, deleteLineBindAPI
} from '@/api/wh/line'
import { getPlatformAccountPageAPI } from '@/api/wh/platform'

const EMPTY_FORM = () => ({
  id: null,
  lineCode: '',
  lineName: '',
  lineType: 'CLOUD_API',
  provider: 'TENCENT_TCCC',
  accountId: '',
  groupId: '',
  groupRole: 'PRIMARY',
  priority: 100,
  ownerType: 'PLATFORM',
  tenantId: '0',
  orgId: '0',
  ownerUserId: '',
  ownerUserName: '',
  concurrencyLimit: 0,
  qpsLimit: 0,
  region: '',
  direction: 'OUT',
  status: 1,
  protocolJson: '',
  remark: '',
  numbers: []
})

const EMPTY_GROUP = () => ({
  id: null, groupCode: '', groupName: '', tenantId: '0', activeLineId: '',
  selectMode: 'PRIORITY', failoverMode: 'AUTO', failbackMode: 'MANUAL',
  failThreshold: 3, recoverThreshold: 3, recoverStableSec: 300,
  switchCooldownSec: 60, status: 1
})

const EMPTY_RATE = () => ({
  id: null, direction: 'OUT', billUnit: 'SLICE6', billStep: 6, unitPrice: '0.0000',
  minBillSec: 30, minCharge: '0.0000', crossPeriod: 'SPLIT', timeFrom: '', timeTo: '',
  effectiveFrom: '', effectiveTo: '', tenantId: '0', priority: 0, status: 1, remark: ''
})

export default {
  name: 'PlatformLinePanel',
  data() {
    return {
      loading: false,
      saving: false,
      list: [],
      total: 0,
      summary: {},
      options: { providers: [], lineTypes: [], states: [], bindTypes: [] },
      routingEnabled: false,
      accounts: [],
      groups: [],
      allLines: [],
      query: { tenantId: '', keyword: '', provider: '', state: '', status: '', pageNum: 1, pageSize: 10 },
      form: EMPTY_FORM(),
      defaultNumberIndex: -1,
      formRules: {
        lineCode: [{ required: true, message: '请输入线路编码', trigger: 'blur' }],
        lineName: [{ required: true, message: '请输入线路名称', trigger: 'blur' }],
        provider: [{ required: true, message: '请选择线路商', trigger: 'change' }],
        accountId: [{ required: true, message: '请选择线路商账号', trigger: 'change' }]
      },
      editVisible: false,
      detailVisible: false,
      detailLoading: false,
      detail: {},
      groupVisible: false,
      groupMembers: [],
      groupFormVisible: false,
      groupForm: EMPTY_GROUP(),
      groupSaving: false,
      switchVisible: false,
      switching: false,
      switchForm: { groupId: '', groupCode: '', toLineId: '', reason: '' },
      switchTargets: [],
      rateVisible: false,
      rateList: [],
      rateFormVisible: false,
      rateForm: EMPTY_RATE(),
      rateSaving: false,
      bindVisible: false,
      bindList: [],
      bindFormVisible: false,
      bindForm: { bindType: 'SEAT', bindId: '', tenantId: '0', isDefault: 1 },
      bindSaving: false,
      currentLine: {}
    }
  },
  computed: {
    accountOptions() {
      return this.accounts.filter(a => !this.form.provider || a.provider === this.form.provider)
    }
  },
  created() {
    this.loadOptions()
    this.loadAccounts()
    this.loadGroups()
    this.loadAllLines()
    this.loadData()
    this.loadHealth()
  },
  methods: {
    providerText(v) {
      const map = { TENCENT_TCCC: '腾讯云 TCCC', ALI_CCC: '阿里云 CCC', GENERIC_HTTP: '通用 HTTP', MOCK: 'MOCK' }
      return map[v] || v || '-'
    },
    stateText(v) {
      const map = { HEALTHY: '健康', DEGRADED: '降级', OFFLINE: '离线', UNKNOWN: '未探测', RECOVERING: '恢复中' }
      return map[v] || '未探测'
    },
    stateTagType(v) {
      const map = { HEALTHY: 'success', DEGRADED: 'warning', OFFLINE: 'danger', RECOVERING: 'warning' }
      return map[v] || 'info'
    },
    money(v, digits) {
      return Number(v || 0).toFixed(digits == null ? 2 : digits)
    },
    fmtTime(v) {
      if (!v) return '-'
      const d = new Date(v)
      if (isNaN(d.getTime())) return String(v).substring(0, 16)
      const p = n => (n < 10 ? '0' + n : '' + n)
      return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate()) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes())
    },
    async loadOptions() {
      try {
        const res = await getLineOptionsAPI()
        if (res.code === 200 && res.data) {
          this.options = res.data
          this.routingEnabled = !!res.data.routingEnabled
        }
      } catch (e) { /* 选项失败不影响主流程 */ }
    },
    async loadAccounts() {
      try {
        const res = await getPlatformAccountPageAPI({ pageNum: 1, pageSize: 200 })
        if (res.code === 200) {
          this.accounts = (res.data && res.data.records) || []
        }
      } catch (e) { /* ignore */ }
    },
    async loadGroups() {
      try {
        const res = await getLineGroupPageAPI({ pageNum: 1, pageSize: 200 })
        if (res.code === 200) {
          this.groups = (res.data && res.data.list) || []
        }
      } catch (e) { /* ignore */ }
    },
    async loadAllLines() {
      try {
        const res = await getLinePageAPI({ pageNum: 1, pageSize: 200 })
        if (res.code === 200) {
          this.allLines = (res.data && res.data.list) || []
        }
      } catch (e) { /* ignore */ }
    },
    async loadData() {
      this.loading = true
      try {
        const res = await getLinePageAPI(this.query)
        if (res.code === 200) {
          this.list = (res.data && res.data.list) || []
          this.total = (res.data && res.data.total) || 0
        }
      } finally {
        this.loading = false
      }
    },
    async loadHealth() {
      try {
        const res = await getLineHealthPageAPI({
          tenantId: this.query.tenantId,
          keyword: this.query.keyword
        })
        if (res.code === 200 && res.data && res.data.summary) {
          this.summary = res.data.summary
        }
      } catch (e) { /* ignore */ }
    },
    refreshAll() {
      this.loadOptions()
      this.loadAccounts()
      this.loadGroups()
      this.loadAllLines()
      this.loadData()
      this.loadHealth()
    },
    search() {
      this.query.pageNum = 1
      this.loadData()
      this.loadHealth()
    },
    resetQuery() {
      this.query = { tenantId: '', keyword: '', provider: '', state: '', status: '', pageNum: 1, pageSize: 10 }
      this.search()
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
      this.form = EMPTY_FORM()
      this.defaultNumberIndex = -1
      this.editVisible = true
    },
    async openEdit(row) {
      const res = await getLineDetailAPI(row.id)
      if (res.code !== 200) return
      const d = res.data || {}
      this.form = {
        id: d.id,
        lineCode: d.lineCode,
        lineName: d.lineName,
        lineType: d.lineType || 'CLOUD_API',
        provider: d.provider,
        accountId: d.accountId,
        groupId: d.groupId || '',
        groupRole: d.groupRole || 'PRIMARY',
        priority: d.priority || 100,
        ownerType: d.ownerType || 'PLATFORM',
        tenantId: d.tenantId || '0',
        orgId: d.orgId || '0',
        ownerUserId: d.ownerUserId || '',
        ownerUserName: d.ownerUserName || '',
        concurrencyLimit: d.concurrencyLimit || 0,
        qpsLimit: d.qpsLimit || 0,
        region: d.region || '',
        direction: d.direction || 'OUT',
        status: d.status == null ? 1 : d.status,
        protocolJson: d.protocol ? JSON.stringify(d.protocol, null, 2) : '',
        remark: d.remark || '',
        numbers: (d.numbers || []).map((n, i) => Object.assign({ __index: i }, n))
      }
      this.defaultNumberIndex = this.form.numbers.findIndex(n => n.isDefault === 1)
      this.editVisible = true
    },
    addNumberRow() {
      this.form.numbers.push({ __index: this.form.numbers.length, phoneNo: '', numberType: 'DID', isDefault: 0 })
    },
    removeNumberRow(index) {
      this.form.numbers.splice(index, 1)
      if (this.defaultNumberIndex === index) this.defaultNumberIndex = -1
    },
    markDefault(row) {
      this.form.numbers.forEach(n => { n.isDefault = 0 })
      row.isDefault = 1
      this.defaultNumberIndex = row.__index
    },
    submitEdit() {
      this.$refs.editFormRef.validate(async valid => {
        if (!valid) return
        if (this.form.protocolJson) {
          try {
            JSON.parse(this.form.protocolJson)
          } catch (e) {
            this.$message.error('协议参数不是合法 JSON')
            return
          }
        }
        const numbers = (this.form.numbers || [])
          .filter(n => n.phoneNo && n.phoneNo.trim())
          .map(n => ({ phoneNo: n.phoneNo.trim(), numberType: n.numberType || 'DID', isDefault: n.isDefault || 0 }))
        if (numbers.filter(n => n.isDefault === 1).length > 1) {
          this.$message.error('默认外显只能设置一个号码')
          return
        }
        const payload = Object.assign({}, this.form, {
          tenantId: this.form.tenantId || '0',
          orgId: this.form.orgId || '0',
          groupId: this.form.groupId || null,
          numbers
        })
        this.saving = true
        try {
          const res = this.form.id ? await updateLineAPI(payload) : await saveLineAPI(payload)
          if (res.code === 200) {
            this.$message.success('保存成功')
            this.editVisible = false
            this.refreshAll()
          }
        } finally {
          this.saving = false
        }
      })
    },
    async probe(row) {
      const res = await probeLineAPI({ lineIds: [row.id], probeType: 'TCP' })
      if (res.code === 200) {
        const result = (res.data && res.data.results && res.data.results[0]) || {}
        if (result.result === 'SUCCESS') {
          this.$message.success('拨测成功，耗时 ' + (result.rttMs || 0) + 'ms，状态 ' + this.stateText(result.state))
        } else {
          this.$message.error('拨测失败：' + (result.errorMsg || result.errorCode || '未知原因'))
        }
        this.loadData()
        this.loadHealth()
      }
    },
    async probeHttp(row) {
      const res = await probeLineAPI({ lineIds: [row.id], probeType: 'HTTP' })
      if (res.code === 200) {
        const result = (res.data && res.data.results && res.data.results[0]) || {}
        if (result.result === 'SUCCESS') {
          this.$message.success('HTTP 拨测成功，耗时 ' + (result.rttMs || 0) + 'ms')
        } else {
          this.$message.error('HTTP 拨测失败：' + (result.errorMsg || result.errorCode || '未知原因'))
        }
        this.loadData()
        this.loadHealth()
      }
    },
    async testCall(row) {
      let phone
      try {
        const prompt = await this.$prompt('请输入试呼号码（会产生真实通话费用）', '试呼拨测', {
          confirmButtonText: '发起试呼',
          cancelButtonText: '取消',
          inputPattern: /^1[3-9]\d{9}$/,
          inputErrorMessage: '请输入正确的手机号'
        })
        phone = prompt.value
      } catch (e) {
        return
      }
      const res = await probeLineAPI({ lineIds: [row.id], probeType: 'TEST_CALL', testPhone: phone })
      if (res.code === 200) {
        const result = (res.data && res.data.results && res.data.results[0]) || {}
        if (result.disabled) {
          this.$message.warning(result.errorMsg || '试呼拨测未开启')
        } else if (result.result === 'SUCCESS') {
          this.$message.success('试呼已受理，结果单独记录，不影响健康判定')
        } else {
          this.$message.error('试呼失败：' + (result.errorMsg || result.errorCode || '未知原因'))
        }
        this.loadData()
        this.loadHealth()
      }
    },
    async toggleStatus(row) {
      const target = row.status === 1 ? 0 : 1
      try {
        await this.$confirm(`确认${target === 1 ? '启用' : '停用'}线路「${row.lineName}」？`, '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await toggleLineStatusAPI({ id: row.id, status: target })
      if (res.code === 200) {
        this.$message.success('已更新')
        this.refreshAll()
      }
    },
    async remove(row) {
      try {
        await this.$confirm(`确认删除线路「${row.lineName}」？`, '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await deleteLineAPI({ id: row.id })
      if (res.code === 200) {
        this.$message.success('已删除')
        this.refreshAll()
      }
    },
    handleCommand(cmd, row) {
      if (cmd === 'group') this.openGroup(row)
      if (cmd === 'rate') this.openRate(row)
      if (cmd === 'bind') this.openBind(row)
      if (cmd === 'toggle') this.toggleStatus(row)
      if (cmd === 'delete') this.remove(row)
      if (cmd === 'probeHttp') this.probeHttp(row)
      if (cmd === 'testCall') this.testCall(row)
    },
    async openDetail(row) {
      this.detailVisible = true
      this.detailLoading = true
      try {
        const res = await getLineDetailAPI(row.id)
        if (res.code === 200) this.detail = res.data || {}
      } finally {
        this.detailLoading = false
      }
    },
    async openGroup(row) {
      this.currentLine = row
      this.groupVisible = true
      await this.loadGroups()
      const group = this.groups.find(g => String(g.id) === String(row.groupId)) || this.groups[0]
      this.groupMembers = group ? (group.members || []) : []
    },
    openGroupCreate() {
      this.groupForm = EMPTY_GROUP()
      this.groupFormVisible = true
    },
    openGroupEdit(row) {
      this.groupForm = Object.assign(EMPTY_GROUP(), row, {
        activeLineId: row.activeLineId || ''
      })
      this.groupFormVisible = true
      this.showMembers(row)
    },
    showMembers(row) {
      this.groupMembers = row.members || []
    },
    async submitGroup() {
      if (!this.groupForm.groupCode || !this.groupForm.groupName) {
        this.$message.warning('请填写组编码和组名称')
        return
      }
      this.groupSaving = true
      try {
        const res = await saveLineGroupAPI(this.groupForm)
        if (res.code === 200) {
          this.$message.success('保存成功')
          this.groupFormVisible = false
          this.loadGroups()
        }
      } finally {
        this.groupSaving = false
      }
    },
    async removeGroup(row) {
      try {
        await this.$confirm(`确认删除主备组「${row.groupName}」？`, '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await deleteLineGroupAPI({ id: row.id })
      if (res.code === 200) {
        this.$message.success('已删除')
        this.loadGroups()
      }
    },
    openSwitch(row) {
      this.switchForm = {
        groupId: row.id,
        groupCode: row.groupCode,
        toLineId: '',
        reason: ''
      }
      this.switchTargets = (row.members || []).filter(m => m.lineId !== row.activeLineId && m.status === 1 && m.state !== 'OFFLINE')
      this.switchVisible = true
    },
    async submitSwitch() {
      if (!this.switchForm.toLineId) {
        this.$message.warning('请选择目标线路')
        return
      }
      this.switching = true
      try {
        const res = await switchLineAPI(this.switchForm)
        if (res.code === 200) {
          this.$message.success('已切换至 ' + ((res.data && res.data.toLineCode) || ''))
          this.switchVisible = false
          this.loadGroups()
          this.refreshAll()
        }
      } finally {
        this.switching = false
      }
    },
    async doFailback(row) {
      try {
        await this.$confirm('确认回切到组内优先级最高的健康线路？', '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await failbackLineAPI({ groupId: row.id, reason: '人工回切' })
      if (res.code === 200) {
        this.$message.success('已回切至 ' + ((res.data && res.data.toLineCode) || ''))
        this.loadGroups()
        this.refreshAll()
      }
    },
    async openRate(row) {
      this.currentLine = row
      this.rateVisible = true
      this.loadRates()
    },
    async loadRates() {
      if (!this.currentLine.id) return
      const res = await getLineRatePageAPI({ lineId: this.currentLine.id, pageNum: 1, pageSize: 200 })
      if (res.code === 200) {
        this.rateList = (res.data && res.data.list) || []
      }
    },
    openRateCreate() {
      this.rateForm = Object.assign(EMPTY_RATE(), {
        lineId: this.currentLine.id,
        tenantId: this.currentLine.tenantId || '0'
      })
      this.rateFormVisible = true
    },
    openRateEdit(row) {
      this.rateForm = Object.assign(EMPTY_RATE(), row, { lineId: this.currentLine.id })
      this.rateFormVisible = true
    },
    async submitRate() {
      this.rateSaving = true
      try {
        const res = await saveLineRateAPI(this.rateForm)
        if (res.code === 200) {
          this.$message.success('保存成功')
          this.rateFormVisible = false
          this.loadRates()
        }
      } finally {
        this.rateSaving = false
      }
    },
    async removeRate(row) {
      try {
        await this.$confirm('确认删除该费率？', '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await deleteLineRateAPI({ id: row.id })
      if (res.code === 200) {
        this.$message.success('已删除')
        this.loadRates()
      }
    },
    openBind(row) {
      this.currentLine = row
      this.bindVisible = true
      this.loadBinds()
    },
    async loadBinds() {
      if (!this.currentLine.id) return
      const res = await getLineBindPageAPI({ lineId: this.currentLine.id, pageNum: 1, pageSize: 200 })
      if (res.code === 200) {
        this.bindList = (res.data && res.data.list) || []
      }
    },
    openBindCreate() {
      this.bindForm = {
        bindType: 'SEAT',
        bindId: '',
        tenantId: this.currentLine.tenantId || '0',
        isDefault: 1
      }
      this.bindFormVisible = true
    },
    async submitBind() {
      if (!this.bindForm.bindId) {
        this.$message.warning('请填写绑定对象 id')
        return
      }
      this.bindSaving = true
      try {
        const res = await saveLineBindAPI(Object.assign({}, this.bindForm, { lineId: this.currentLine.id }))
        if (res.code === 200) {
          this.$message.success('绑定成功')
          this.bindFormVisible = false
          this.loadBinds()
        }
      } finally {
        this.bindSaving = false
      }
    },
    async removeBind(row) {
      try {
        await this.$confirm('确认解绑？', '提示', { type: 'warning' })
      } catch (e) { return }
      const res = await deleteLineBindAPI({ id: row.id })
      if (res.code === 200) {
        this.$message.success('已解绑')
        this.loadBinds()
      }
    }
  }
}
</script>

<style scoped>
.line-wrap { padding: 16px; border: 1px solid #e4e7ec; border-radius: 8px; background: #ffffff; box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04); }
.head-actions { display: flex; align-items: center; gap: 8px; }
.summary-row { display: flex; gap: 12px; margin-bottom: 12px; flex-wrap: wrap; }
.summary-card { flex: 1; min-width: 120px; padding: 12px 14px; border: 1px solid #e4e7ec; border-radius: 8px; background: #fbfcfe; }
.summary-card.is-healthy { border-color: #b7ebc6; background: #f2fcf5; }
.summary-card.is-degraded { border-color: #ffe1a8; background: #fffaf0; }
.summary-card.is-offline { border-color: #ffc9c9; background: #fff5f5; }
.summary-card.is-unknown { border-color: #e4e7ec; }
.summary-label { display: block; color: #667085; font-size: 12px; }
.summary-num { display: block; margin-top: 4px; font-size: 22px; color: #1d2433; }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.pager { display: flex; justify-content: flex-end; margin-top: 12px; }
.empty { padding: 24px 0; color: #667085; font-size: 12px; }
.cell-main { color: #1d2433; }
.cell-sub { color: #667085; font-size: 12px; }
.state-dot { display: inline-block; width: 8px; height: 8px; margin-right: 4px; border-radius: 50%; background: #98a2b3; vertical-align: middle; }
.state-dot.is-healthy { background: #22c55e; }
.state-dot.is-degraded { background: #f59e0b; }
.state-dot.is-offline { background: #ef4444; }
.state-dot.is-recovering { background: #f59e0b; }
.state-text { font-size: 12px; color: #475467; }
.sub-title { margin: 16px 0 8px; font-weight: 600; color: #1d2433; }
.add-number { margin-top: 8px; }
.inline-hint { margin-left: 8px; color: #667085; font-size: 12px; }
.drawer-toolbar { display: flex; align-items: center; gap: 8px; margin-bottom: 12px; }
.detail-head { display: flex; align-items: center; gap: 10px; margin-bottom: 12px; }
.detail-desc { margin-bottom: 8px; }
</style>
