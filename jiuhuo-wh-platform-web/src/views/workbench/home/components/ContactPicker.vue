<template>
  <el-dialog
    :model-value="modelValue"
    title="选择联系人"
    width="1020px"
    top="6vh"
    class="contact-picker"
    @update:model-value="val => $emit('update:modelValue', val)"
    @closed="handleClosed"
  >
    <el-tabs v-model="activeType" class="picker-tabs" @tab-change="handleTabChange">
      <el-tab-pane
        v-for="t in visibleTabs"
        :key="t.name"
        :label="t.label"
        :name="t.name"
      />
    </el-tabs>
    <div v-if="isLocked" class="picker-lock-tip">
      当前任务档案归属为「{{ lockTypeLabel }}」，仅可选该类型下的联系人；如需其他类型请先修改任务的档案归属。单位同事不受归属限制，可直接选择
    </div>

    <!-- 单位同事：直接选人，不再走「档案 → 联系人」两级 -->
    <div v-if="isColleague" class="picker-colleague">
      <div class="picker-search">
        <el-input
          v-model="keyword"
          placeholder="姓名 / 手机号 / 部门"
          clearable
          style="width: 280px"
          @keyup.enter="loadColleagues"
          @clear="loadColleagues"
        />
        <el-button plain type="primary" @click="loadColleagues"><el-icon><Search /></el-icon><span>查询</span></el-button>
        <span class="picker-tip">选中后按公共外呼发起，号码直接回填被叫</span>
      </div>
      <el-table
        v-loading="colleagueLoading"
        :data="colleagues"
        border
        size="small"
        highlight-current-row
        max-height="360"
        @row-click="handleColleagueRowClick"
      >
        <el-table-column type="index" label="行号" width="60" align="center" />
        <el-table-column prop="userName" label="姓名" width="120" />
        <el-table-column prop="deptName" label="部门" min-width="160">
          <template #default="{ row }">{{ row.deptName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" min-width="150">
          <template #default="{ row }">
            <el-checkbox
              v-if="multiple"
              :model-value="isColleagueChecked(row)"
              @change="val => toggleColleague(row, val)"
              @click.stop
            ><span>{{ row.phone || '未登记' }}</span></el-checkbox>
            <el-radio v-else v-model="selectedUserId" :label="String(row.userId)"><span>{{ row.phone || '未登记' }}</span></el-radio>
          </template>
        </el-table-column>
      </el-table>
      <div v-if="!colleagues.length" class="picker-empty">{{ colleagueTip }}</div>
    </div>

    <div v-else>
      <div class="picker-search">
        <el-input
          v-model="keyword"
          placeholder="档案编码 / 档案名称 / 简称"
          clearable
          style="width: 280px"
          @keyup.enter="search"
          @clear="search"
        />
        <el-button plain type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
        <span class="picker-tip">{{ multiple ? '可勾选多个档案，再在下方勾选联系人，可跨档案累计' : '选中上方档案后，在下方选择要拨打的联系人电话' }}</span>
      </div>

      <el-table
        v-loading="archiveLoading"
        :data="pagedArchives"
        border
        size="small"
        highlight-current-row
        max-height="250"
        @row-click="handleArchiveClick"
      >
        <el-table-column width="52" align="center">
          <template #header>
            <el-checkbox
              v-if="multiple"
              :model-value="isAllArchivesChecked"
              :indeterminate="isArchiveIndeterminate"
              @change="toggleAllArchives"
              @click.stop
            ><span></span></el-checkbox>
            <span v-else>选择</span>
          </template>
          <template #default="{ row }">
            <el-checkbox
              v-if="multiple"
              :model-value="isArchiveChecked(row)"
              @change="val => toggleArchive(row, val)"
              @click.stop
            ><span></span></el-checkbox>
            <el-radio v-else v-model="selectedArchiveId" :label="String(row.id)" @click.stop><span></span></el-radio>
          </template>
        </el-table-column>
        <el-table-column type="index" label="行号" width="60" align="center" :index="archiveIndex" />
        <el-table-column prop="code" label="档案编码" width="140">
          <template #default="{ row }">{{ row.code || '-' }}</template>
        </el-table-column>
        <el-table-column prop="name" label="档案名称" min-width="200" />
        <el-table-column prop="shortName" label="简称" width="120">
          <template #default="{ row }">{{ row.shortName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactName" label="默认联系人" width="110">
          <template #default="{ row }">{{ row.contactName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactPhone" label="默认电话" width="130">
          <template #default="{ row }">{{ row.contactPhone || '-' }}</template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-if="archives.length > archivePage.pageSize"
        class="picker-pager"
        :current-page="archivePage.pageNum"
        :page-size="archivePage.pageSize"
        :total="archives.length"
        layout="total, prev, pager, next"
        small
        @current-change="handleArchivePage"
      />

      <div class="picker-sub-head">
        <span class="sub-title">联系人</span>
        <span v-if="multiple" class="sub-name">
          {{ selectedArchiveIds.length ? '已勾选 ' + selectedArchiveIds.length + ' 个档案' : '可勾选多个档案' }}
        </span>
        <span v-else-if="selectedArchive" class="sub-name">{{ selectedArchive.name }}</span>
        <span v-else class="sub-name muted">请先选择档案</span>
        <span v-if="multiple" class="picker-picked">
          <span class="picked-count">已选 {{ pickedTotal }} 个联系人</span>
          <a v-if="pickedTotal" href="javascript:;" class="picked-clear" @click="clearPicked">清空</a>
        </span>
      </div>

      <el-table
        v-loading="contactTableLoading"
        :data="contactRows"
        border
        size="small"
        highlight-current-row
        max-height="260"
        @row-click="handleContactRowClick"
      >
        <el-table-column type="index" label="行号" width="60" align="center" />
        <el-table-column v-if="multiple" prop="__archiveName" label="所属档案" min-width="160">
          <template #default="{ row }">{{ row.__archiveName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" width="120">
          <template #default="{ row }">{{ row.contactName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="sex" label="性别" width="70" align="center">
          <template #default="{ row }">{{ sexText(row.sex) }}</template>
        </el-table-column>
        <el-table-column prop="duty" label="职务" width="120">
          <template #default="{ row }">{{ row.duty || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="联系电话" min-width="150">
          <template #default="{ row }">
            <el-checkbox
              v-if="multiple"
              :model-value="isContactChecked(row)"
              @change="val => toggleContact(row, val)"
              @click.stop
            ><span>{{ row.phone || '-' }}</span></el-checkbox>
            <el-radio v-else v-model="selectedContactKey" :label="String(row.__key)"><span>{{ row.phone || '-' }}</span></el-radio>
          </template>
        </el-table-column>
        <el-table-column prop="backupPhone" label="备用电话" min-width="150">
          <template #default="{ row }">{{ row.backupPhone || '-' }}</template>
        </el-table-column>
      </el-table>
      <div v-if="!contactRows.length" class="picker-empty">{{ contactTip }}</div>
    </div>

    <template #footer>
      <el-button @click="close">取消</el-button>
      <el-button type="primary" :disabled="!canConfirm" @click="confirm">
        <span v-if="multiple && pickedTotal">确定（已选 {{ pickedTotal }} 个）</span>
        <span v-else>确定</span>
      </el-button>
    </template>
  </el-dialog>
</template>

<script>
import { getWhSelectorArchivesAPI, getWhSelectorContactsAPI, getWhSelectorUsersAPI } from '@/api/wh'

const TYPE_TIP = {
  CUSTOMER: '客户档案',
  SUPPLIER: '供货商档案',
  CARRIER: '承运商档案',
  DEALINGS: '服务商档案'
}

// 页签定义：name 为内部类型，label 为展示名
const TABS = [
  { name: 'CUSTOMER', label: '客户' },
  { name: 'SUPPLIER', label: '供货商' },
  { name: 'CARRIER', label: '承运商' },
  { name: 'DEALINGS', label: '服务商' },
  { name: 'COLLEAGUE', label: '单位同事' }
]

// 任务的「档案归属」取值 → 选择联系人页签
const LOCK_TYPE_TO_TAB = {
  CUSTOMER: 'CUSTOMER',
  SUPPLIER: 'SUPPLIER',
  CARRIER: 'CARRIER',
  LOGISTICS: 'CARRIER',
  DEALINGS: 'DEALINGS',
  OTHER: 'COLLEAGUE'
}

const LOCK_TYPE_LABEL = {
  CUSTOMER: '客户',
  SUPPLIER: '供货商',
  CARRIER: '承运商',
  // 物流服务商与承运商是同一类档案，历史任务统一按承运商展示
  LOGISTICS: '承运商',
  DEALINGS: '服务商',
  OTHER: '单位同事'
}

// ERP 承运商没有联系人子表，档案上的电话直接当联系人电话
const ARCHIVE_PHONE_TYPES = ['CARRIER', 'LOGISTICS']

const EMPTY_LIST = []

export default {
  name: 'WhContactPicker',
  props: {
    modelValue: { type: Boolean, default: false },
    // 代入当前「档案归属」，弹窗打开时默认停在该类档案上
    defaultType: { type: String, default: 'CUSTOMER' },
    // 多选模式：可勾选多个档案下的多个联系人，确定时一次性返回
    multiple: { type: Boolean, default: false },
    // 锁定档案归属：传入后只展示该类型页签，联系人归属自动取该值（任务新建用）
    lockType: { type: String, default: '' }
  },
  emits: ['update:modelValue', 'confirm'],
  data() {
    return {
      activeType: 'CUSTOMER',
      keyword: '',
      archives: [],
      archiveLoading: false,
      archivePage: { pageNum: 1, pageSize: 8 },
      selectedArchiveId: '',
      selectedArchiveIds: [],
      contacts: [],
      contactLoading: false,
      mergedContacts: [],
      mergedLoading: false,
      selectedContactKey: '',
      pickedContacts: [],
      pickedColleagues: [],
      colleagues: [],
      colleagueLoading: false,
      selectedUserId: ''
    }
  },
  computed: {
    isColleague() {
      return this.activeType === 'COLLEAGUE'
    },
    // 锁定时只留对应页签 + 单位同事，否则全部展示
    visibleTabs() {
      if (!this.lockType) {
        return TABS
      }
      const tab = LOCK_TYPE_TO_TAB[this.lockType]
      const list = TABS.filter(t => t.name === tab)
      // 历史任务的归属（如营销线索 / 手工名单）没有对应页签，回退全部页签避免弹窗空白
      if (!list.length) {
        return TABS
      }
      // 单位同事不属于任何档案，不受档案归属限制，锁定时依然可选
      const colleague = TABS.filter(t => t.name === 'COLLEAGUE' && t.name !== tab)
      return list.concat(colleague)
    },
    isLocked() {
      return !!this.lockType && !!LOCK_TYPE_TO_TAB[this.lockType]
    },
    lockTypeLabel() {
      return LOCK_TYPE_LABEL[this.lockType] || this.lockType
    },
    // 联系人归属：锁定时一律取任务档案归属，保证任务列表归属与名单一致
    pickType() {
      return this.isLocked ? this.lockType : this.activeType
    },
    // 同事外呼不属于任何档案，固定按公共外呼处理
    colleagueType() {
      return 'OTHER'
    },
    typeTip() {
      return TYPE_TIP[this.activeType] || '档案'
    },
    pagedArchives() {
      const start = (this.archivePage.pageNum - 1) * this.archivePage.pageSize
      return this.archives.slice(start, start + this.archivePage.pageSize)
    },
    selectedArchive() {
      return this.archives.find(a => String(a.id) === String(this.selectedArchiveId)) || null
    },
    selectedArchives() {
      return this.archives.filter(a => this.selectedArchiveIds.some(id => String(id) === String(a.id)))
    },
    // 当前页档案是否全部勾选（表头全选框状态）
    isAllArchivesChecked() {
      return this.pagedArchives.length > 0 && this.pagedArchives.every(a => this.isArchiveChecked(a))
    },
    isArchiveIndeterminate() {
      const checked = this.pagedArchives.filter(a => this.isArchiveChecked(a)).length
      return checked > 0 && checked < this.pagedArchives.length
    },
    contactRows() {
      if (this.multiple) {
        return this.mergedContacts
      }
      if (ARCHIVE_PHONE_TYPES.indexOf(this.activeType) >= 0) {
        const a = this.selectedArchive
        if (!a || !a.contactPhone) {
          return []
        }
        return [{
          __key: 'archive',
          contactName: a.contactName || a.name,
          sex: '',
          duty: '客服电话',
          phone: a.contactPhone,
          backupPhone: ''
        }]
      }
      return this.contacts.map(item => Object.assign({}, item, { __key: item.contactId }))
    },
    contactTableLoading() {
      return this.multiple ? this.mergedLoading : this.contactLoading
    },
    selectedContact() {
      return this.contactRows.find(c => String(c.__key) === String(this.selectedContactKey)) || null
    },
    selectedColleague() {
      return this.colleagues.find(u => String(u.userId) === String(this.selectedUserId)) || null
    },
    pickedTotal() {
      return this.pickedContacts.length + this.pickedColleagues.length
    },
    currentPick() {
      if (this.isColleague) {
        return this.selectedColleague
      }
      return this.selectedContact
    },
    canConfirm() {
      return this.multiple ? this.pickedTotal > 0 : !!this.currentPick
    },
    contactTip() {
      if (this.multiple) {
        if (!this.selectedArchiveIds.length) {
          return '先勾选上方档案（可多选），这里会列出所选档案的联系人'
        }
        if (this.mergedLoading) {
          return '正在加载联系人…'
        }
        return '所选档案没有登记联系电话，可关掉弹窗手填号码，或在「单位同事」页挑选'
      }
      if (!this.selectedArchiveId) {
        return '请先在上方选择档案'
      }
      if (this.contactLoading) {
        return '正在加载联系人…'
      }
      if (this.activeType === 'DEALINGS') {
        return '该服务商没有登记联系电话，可关掉弹窗手填号码'
      }
      if (ARCHIVE_PHONE_TYPES.indexOf(this.activeType) >= 0) {
        return '该档案没有登记客服电话，可关掉弹窗手填号码'
      }
      return '该档案下没有登记联系人，可关掉弹窗手填号码'
    },
    colleagueTip() {
      if (this.colleagueLoading) {
        return '正在加载同事…'
      }
      return '没有匹配的同事，换个姓名或手机号再试'
    }
  },
  watch: {
    modelValue(val) {
      if (val) {
        this.prepare()
      }
    }
  },
  methods: {
    prepare() {
      // 锁定归属时直接停在该类型页签，否则按传入的默认值；取值不在页签范围内时回落客户
      const tabNames = TABS.map(t => t.name)
      const lockTab = this.lockType ? LOCK_TYPE_TO_TAB[this.lockType] : ''
      let target = lockTab || this.defaultType
      if (tabNames.indexOf(target) < 0) {
        target = 'CUSTOMER'
      }
      this.activeType = target
      this.keyword = ''
      this.archives = []
      this.archivePage.pageNum = 1
      this.selectedArchiveId = ''
      this.selectedArchiveIds = []
      this.contacts = []
      this.mergedContacts = []
      this.selectedContactKey = ''
      this.pickedContacts = []
      this.pickedColleagues = []
      this.colleagues = []
      this.selectedUserId = ''
      this.loadCurrent()
    },
    loadCurrent() {
      if (this.isColleague) {
        this.loadColleagues()
      } else {
        this.loadArchives()
      }
    },
    search() {
      this.archivePage.pageNum = 1
      this.loadArchives()
    },
    loadArchives() {
      this.archiveLoading = true
      getWhSelectorArchivesAPI({ type: this.activeType, keyword: this.keyword || '' })
        .then(res => {
          if (res.code === 200) {
            this.archives = res.data || []
            this.archivePage.pageNum = 1
            this.selectedArchiveId = ''
            this.contacts = []
            this.selectedContactKey = ''
            // 多选：换一批档案数据后，之前勾选的档案已不在列表里，清掉这些残留
            const ids = (res.data || []).map(a => String(a.id))
            this.selectedArchiveIds = this.selectedArchiveIds.filter(id => ids.indexOf(id) >= 0)
            this.mergedContacts = []
            this.syncContacts()
          }
        })
        .finally(() => {
          this.archiveLoading = false
        })
    },
    loadColleagues() {
      this.colleagueLoading = true
      getWhSelectorUsersAPI({ keyword: this.keyword || '' })
        .then(res => {
          if (res.code === 200) {
            this.colleagues = (res.data || []).filter(u => u.phone)
            this.selectedUserId = ''
          }
        })
        .finally(() => {
          this.colleagueLoading = false
        })
    },
    handleTabChange() {
      this.keyword = ''
      this.archives = []
      this.contacts = []
      this.mergedContacts = []
      this.colleagues = []
      this.selectedArchiveId = ''
      this.selectedArchiveIds = []
      this.selectedContactKey = ''
      this.selectedUserId = ''
      this.archivePage.pageNum = 1
      this.loadCurrent()
    },
    handleArchivePage(page) {
      this.archivePage.pageNum = page
    },
    archiveIndex(index) {
      return (this.archivePage.pageNum - 1) * this.archivePage.pageSize + index + 1
    },
    isArchiveChecked(row) {
      return this.selectedArchiveIds.indexOf(String(row.id)) >= 0
    },
    handleArchiveClick(row) {
      if (this.multiple) {
        this.toggleArchive(row, !this.isArchiveChecked(row))
        return
      }
      this.selectedArchiveId = String(row.id)
      this.selectedContactKey = ''
      this.contacts = []
      if (ARCHIVE_PHONE_TYPES.indexOf(this.activeType) >= 0 || this.activeType === 'DEALINGS') {
        return
      }
      this.contactLoading = true
      getWhSelectorContactsAPI({ type: this.activeType, archiveId: String(row.id) })
        .then(res => {
          if (res.code === 200) {
            this.contacts = res.data || []
            // 只有一个联系人时直接选中，少点一次
            if (this.contacts.length === 1 && this.contacts[0].phone) {
              this.selectedContactKey = String(this.contacts[0].contactId)
            }
          }
        })
        .finally(() => {
          this.contactLoading = false
        })
    },
    toggleArchive(row, checked) {
      const id = String(row.id)
      if (checked) {
        if (this.selectedArchiveIds.indexOf(id) < 0) {
          this.selectedArchiveIds.push(id)
        }
      } else {
        this.selectedArchiveIds = this.selectedArchiveIds.filter(x => x !== id)
        // 取消勾选档案时，一并移除该档案下已选联系人，避免残留
        this.pickedContacts = this.pickedContacts.filter(c => String(c.archiveId) !== id)
      }
      this.syncContacts()
    },
    /**
     * 表头全选：批量勾选 / 取消当前页档案
     */
    toggleAllArchives(checked) {
      this.pagedArchives.forEach(row => {
        const id = String(row.id)
        const has = this.selectedArchiveIds.indexOf(id) >= 0
        if (checked && !has) {
          this.selectedArchiveIds.push(id)
        } else if (!checked && has) {
          this.selectedArchiveIds = this.selectedArchiveIds.filter(x => x !== id)
          this.pickedContacts = this.pickedContacts.filter(c => String(c.archiveId) !== id)
        }
      })
      this.syncContacts()
    },
    /**
     * 多选模式：把勾选档案的联系人合并到一张表里
     */
    async syncContacts() {
      const archives = this.selectedArchives
      if (!archives.length) {
        this.mergedContacts = []
        return
      }
      this.mergedLoading = true
      try {
        const groups = await Promise.all(archives.map(a => this.fetchArchiveContacts(a)))
        this.mergedContacts = groups.reduce((acc, cur) => acc.concat(cur), [])
        this.autoPickSingleContacts()
      } finally {
        this.mergedLoading = false
      }
    },
    /**
     * 勾选档案后，该档案只有一个可拨联系电话时自动选中，多个时不选
     */
    autoPickSingleContacts() {
      this.selectedArchives.forEach(archive => {
        const id = String(archive.id)
        const rows = this.mergedContacts.filter(r => String(r.__archiveId) === id && r.phone)
        if (rows.length !== 1) {
          return
        }
        const row = rows[0]
        if (this.pickedContacts.some(c => c.__key === row.__key)) {
          return
        }
        this.pickedContacts.push({
          __key: row.__key,
          type: this.pickType,
          archiveId: row.__archiveId || '',
          archiveName: row.__archiveName || '',
          contactName: row.contactName || '',
          phone: row.phone,
          backupPhone: row.backupPhone || ''
        })
      })
    },
    fetchArchiveContacts(archive) {
      if (ARCHIVE_PHONE_TYPES.indexOf(this.activeType) >= 0) {
        if (!archive.contactPhone) {
          return Promise.resolve([])
        }
        return Promise.resolve([{
          __key: archive.id + '#archive',
          __archiveId: String(archive.id),
          __archiveName: archive.name || '',
          contactName: archive.contactName || archive.name || '',
          sex: '',
          duty: '客服电话',
          phone: archive.contactPhone,
          backupPhone: ''
        }])
      }
      return getWhSelectorContactsAPI({ type: this.activeType, archiveId: String(archive.id) })
        .then(res => {
          const list = res.code === 200 ? (res.data || []) : EMPTY_LIST
          return list
            .filter(c => c.phone)
            .map(c => ({
              __key: archive.id + '#' + (c.contactId || c.phone),
              __archiveId: String(archive.id),
              __archiveName: archive.name || '',
              contactName: c.contactName || '',
              sex: c.sex,
              duty: c.duty,
              phone: c.phone,
              backupPhone: c.backupPhone || ''
            }))
        })
        .catch(() => [])
    },
    isContactChecked(row) {
      return this.pickedContacts.some(c => c.__key === row.__key)
    },
    handleContactRowClick(row) {
      if (this.multiple) {
        this.toggleContact(row, !this.isContactChecked(row))
        return
      }
      if (!row.phone) {
        this.$message.warning('该联系人没有联系电话')
        return
      }
      this.selectedContactKey = String(row.__key)
    },
    toggleContact(row, checked) {
      if (!row.phone) {
        this.$message.warning('该联系人没有联系电话')
        return
      }
      const idx = this.pickedContacts.findIndex(c => c.__key === row.__key)
      if (checked && idx < 0) {
        this.pickedContacts.push({
          __key: row.__key,
          type: this.pickType,
          archiveId: row.__archiveId || '',
          archiveName: row.__archiveName || '',
          contactName: row.contactName || '',
          phone: row.phone,
          backupPhone: row.backupPhone || ''
        })
      } else if (!checked && idx >= 0) {
        this.pickedContacts.splice(idx, 1)
      }
    },
    isColleagueChecked(row) {
      return this.pickedColleagues.some(c => String(c.userId) === String(row.userId))
    },
    handleColleagueRowClick(row) {
      if (this.multiple) {
        this.toggleColleague(row, !this.isColleagueChecked(row))
        return
      }
      if (!row.phone) {
        this.$message.warning('该同事没有登记手机号')
        return
      }
      this.selectedUserId = String(row.userId)
    },
    toggleColleague(row, checked) {
      if (!row.phone) {
        this.$message.warning('该同事没有登记手机号')
        return
      }
      const idx = this.pickedColleagues.findIndex(c => String(c.userId) === String(row.userId))
      if (checked && idx < 0) {
        this.pickedColleagues.push({
          userId: String(row.userId),
          type: this.colleagueType,
          archiveId: '',
          archiveName: row.deptName || '',
          contactName: row.userName || '',
          phone: row.phone,
          backupPhone: ''
        })
      } else if (!checked && idx >= 0) {
        this.pickedColleagues.splice(idx, 1)
      }
    },
    clearPicked() {
      this.pickedContacts = []
      this.pickedColleagues = []
    },
    sexText(sex) {
      const map = { 0: '男', 1: '女', 2: '未知', '0': '男', '1': '女', '2': '未知' }
      return map[sex] || '未知'
    },
    close() {
      this.$emit('update:modelValue', false)
    },
    handleClosed() {
      this.archives = []
      this.contacts = []
      this.mergedContacts = []
      this.colleagues = []
    },
    confirm() {
      if (this.multiple) {
        if (!this.pickedTotal) {
          return
        }
        const list = this.pickedContacts
          .map(({ __key, ...rest }) => rest)
          .concat(this.pickedColleagues.map(({ userId, ...rest }) => rest))
        this.$emit('confirm', { list })
        this.close()
        return
      }
      if (this.isColleague) {
        const user = this.selectedColleague
        if (!user) {
          return
        }
        // 打给同事不属于任何客户档案，按公共外呼处理
        this.$emit('confirm', {
          type: this.colleagueType,
          archiveId: '',
          archiveName: user.deptName || '',
          archiveCode: '',
          contactName: user.userName,
          phone: user.phone,
          backupPhone: ''
        })
        this.close()
        return
      }
      const contact = this.selectedContact
      const archive = this.selectedArchive
      if (!contact || !archive) {
        return
      }
      this.$emit('confirm', {
        type: this.pickType,
        archiveId: String(archive.id),
        archiveName: archive.name,
        archiveCode: archive.code,
        contactName: contact.contactName,
        phone: contact.phone,
        backupPhone: contact.backupPhone
      })
      this.close()
    }
  }
}
</script>

<style scoped>
.picker-tabs { margin-top: -4px; }
.picker-lock-tip { margin: 0 0 10px; padding: 6px 10px; border-radius: 8px; background: var(--wh-brand-soft); color: var(--wh-brand-dark); font-size: 12px; line-height: 18px; }
.picker-search { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin-bottom: 12px; }
.picker-tip { margin-left: auto; color: #667085; font-size: 12px; line-height: 18px; }
.picker-pager { display: flex; justify-content: flex-end; margin: 8px 0 4px; }
.picker-sub-head { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; margin: 12px 0 8px; }
.picker-sub-head .sub-title { color: #1d2433; font-size: 14px; font-weight: 600; }
.picker-sub-head .sub-name { color: var(--wh-brand-dark); font-size: 12px; overflow-wrap: anywhere; }
.picker-sub-head .sub-name.muted { color: #667085; }
.picker-picked { margin-left: auto; display: flex; align-items: center; gap: 8px; }
.picker-picked .picked-count { color: #1d2433; font-size: 12px; }
.picker-picked .picked-clear { color: #b42318; font-size: 12px; text-decoration: none; }
.picker-empty { padding: 16px 0; color: #667085; font-size: 12px; line-height: 18px; text-align: center; }
@media (max-width: 768px) {
  .picker-tip { width: 100%; margin-left: 0; }
  .picker-picked { width: 100%; margin-left: 0; }
}
</style>
