<template>
  <div class="role-access" v-loading="loading">
    <div class="ra-page-head">
      <h2>{{ title }}</h2>
      <p v-if="subtitle">{{ subtitle }}</p>
    </div>

    <!-- ==================== 角色列表 ==================== -->
    <template v-if="view === 'list'">
      <div class="ra-toolbar">
        <div class="toolbar-left">
          <el-button :loading="loading" @click="loadRoles">
            <el-icon><Refresh /></el-icon><span>刷新</span>
          </el-button>
          <span class="ra-stat">
            角色 <b>{{ roles.length }}</b>
            <i></i>已开启 <b class="on">{{ enabledCount }}</b>
            <i></i>已勾选用户 <b>{{ totalPicked }}</b>
          </span>
        </div>
        <el-button type="primary" :loading="saving" v-perm="permKey('save')" @click="handleSave">
          <el-icon><Check /></el-icon><span>保存授权</span>
        </el-button>
      </div>

      <div class="ra-note">
        <el-icon><InfoFilled /></el-icon>
        <span>{{ note }}</span>
      </div>

      <div class="ra-body">
        <aside class="ra-tree">
          <div class="tree-head">组织架构</div>
          <el-input v-model="orgKeyword" size="small" placeholder="搜索部门" clearable class="tree-search">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <div class="tree-list">
            <div
              v-for="node in orgNodes"
              :key="node.name"
              class="tree-node"
              :class="{ active: orgFilter === node.name }"
              @click="selectOrg(node.name)"
            >
              <el-icon><Folder /></el-icon>
              <span class="node-name" :title="node.name">{{ node.name }}</span>
              <i class="node-count">{{ node.count }}</i>
            </div>
            <div v-if="!orgNodes.length" class="tree-empty">暂无组织数据</div>
          </div>
        </aside>

        <div class="ra-main">
          <div class="ra-search">
            <el-input
              v-model="keyword"
              placeholder="角色名称、部门名称"
              clearable
              @keyup.enter="loadRoles"
              @clear="loadRoles"
            >
              <template #prefix><el-icon><Search /></el-icon></template>
            </el-input>
            <el-button @click="resetSearch">重置</el-button>
          </div>

          <el-table :data="pagedRoles" row-key="roleId" class="ra-table" empty-text="该租户下没有角色数据">
            <el-table-column label="行号" type="index" :index="roleRowIndex" width="58" align="center" />
            <el-table-column label="角色名称" min-width="170">
              <template #default="{ row }">
                <div class="role-cell">
                  <span class="role-name">{{ row.roleName || row.roleCode || '-' }}</span>
                  <el-tag v-if="row.roleType === 1" size="small" type="danger" effect="light">租户超管</el-tag>
                </div>
                <div class="role-code">{{ row.roleCode || '—' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="所属组织" min-width="150">
              <template #default="{ row }">
                <span class="org-text">{{ row.orgName || '租户级' }}</span>
              </template>
            </el-table-column>
            <el-table-column width="112" align="center">
              <template #header>
                <el-tooltip :content="switchLabel" placement="top">
                  <span class="th-help">启用 <el-icon><QuestionFilled /></el-icon></span>
                </el-tooltip>
              </template>
              <template #default="{ row }">
                <el-switch v-model="row.enabled" />
              </template>
            </el-table-column>
            <el-table-column label="用户" width="82" align="center">
              <template #default="{ row }">
                <button v-perm="permKey('user')" class="link-entry" @click="openUsers(row)">
                  {{ row.userCount ? '查看 ' + row.userCount : '查看' }}
                </button>
              </template>
            </el-table-column>
            <el-table-column label="权限" width="88" align="center">
              <template #default="{ row }">
                <button v-perm="permKey('perm')" class="link-entry" @click="openPerm(row)">
                  {{ row.permCount ? '查看 ' + row.permCount : '查看' }}
                </button>
              </template>
            </el-table-column>
          </el-table>

          <div class="pager" v-if="filteredRoles.length > 0">
            <el-pagination
              background
              :current-page="rolePage"
              :page-size="rolePageSize"
              :page-sizes="[10, 20, 50, 100]"
              :total="filteredRoles.length"
              layout="total, sizes, prev, pager, next, jumper"
              @size-change="handleRoleSizeChange"
              @current-change="handleRolePageChange"
            />
          </div>
        </div>
      </div>
    </template>

    <!-- ==================== 角色权限配置 ==================== -->
    <template v-else>
      <div class="ra-perm-head">
        <button class="back-link" @click="backToList">
          <span class="arrow">←</span><span>返回角色列表</span>
        </button>
        <div class="perm-head-actions">
          <el-button @click="cancelPerm">取消</el-button>
          <el-button type="primary" :loading="permSaving" v-perm="permKey('perm')" @click="savePerm">
            <el-icon><Check /></el-icon><span>保存</span>
          </el-button>
        </div>
      </div>

      <div class="ra-perm-meta">
        <div class="meta-role">
          当前角色：<b>{{ permRole.roleName || permRole.roleCode }}</b>
          <span v-if="permRole.orgName" class="meta-org">（{{ permRole.orgName }}）</span>
        </div>
        <div class="meta-scope">
          <span class="req">*</span>角色数据范围：
          <el-select v-model="dataScope" size="small" style="width:132px">
            <el-option v-for="s in dataScopes" :key="s.value" :label="s.label" :value="s.value" />
          </el-select>
          <el-tooltip placement="top" content="数据范围由后端强制执行：全部=本租户全部数据；本组织=本组织（含组织下各部门）数据；仅自己=只看本人/本坐席。越权访问统一返回 404/403，不依赖前端隐藏。">
            <el-icon class="scope-help"><QuestionFilled /></el-icon>
          </el-tooltip>
        </div>
      </div>

      <div class="ra-perm-body">
        <aside class="perm-tree">
          <div class="tree-head">模块</div>
          <el-input v-model="moduleKeyword" size="small" placeholder="模块名称" clearable class="tree-search">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <div class="perm-tree-list">
            <div v-for="group in filteredGroups" :key="group.title" class="perm-group">
              <div class="group-row">
                <el-checkbox
                  :model-value="groupChecked(group)"
                  :indeterminate="groupIndeterminate(group)"
                  @change="val => toggleGroup(group, val)"
                />
                <span class="group-name" @click="toggleGroup(group, !groupChecked(group))">{{ group.title }}</span>
              </div>
              <div
                v-for="m in group.menus"
                :key="m.key"
                class="menu-row"
                :class="{ active: activeMenu === m.key }"
                @click="filterByMenu(m)"
              >
                <el-checkbox
                  :model-value="isChecked(m.key)"
                  :indeterminate="menuIndeterminate(m)"
                  @change="val => toggleMenu(m, val)"
                  @click.stop
                />
                <span class="menu-name">{{ m.title }}</span>
              </div>
            </div>
            <div v-if="!filteredGroups.length" class="tree-empty">没有匹配的模块</div>
          </div>
        </aside>

        <div class="perm-panels">
          <div class="panels-head">
            <span>已选菜单 <b>{{ checkedMenuCount }}</b> 个，按钮 <b>{{ checkedButtonCount }}</b> 个</span>
            <span class="panels-tip">勾选模块后，右侧可单独勾选该模块的按钮权限</span>
          </div>
          <div
            v-for="m in panelModules"
            :key="m.key"
            class="perm-card"
            :class="{ active: activeMenu === m.key, off: !isChecked(m.key) }"
          >
            <div class="card-side">
              <el-checkbox :model-value="isChecked(m.key)" @change="val => toggleMenu(m, val)" />
              <span class="card-title">{{ m.title }}</span>
            </div>
            <div class="card-main">
              <div class="perm-label">基础功能</div>
              <div class="perm-options">
                <el-checkbox
                  v-for="b in m.buttons"
                  :key="b.key"
                  :model-value="isChecked(b.key)"
                  @change="val => toggleKey(b.key, val, m)"
                >{{ b.title }}</el-checkbox>
                <span v-if="!m.buttons.length" class="perm-empty">该模块暂无按钮权限</span>
              </div>
            </div>
          </div>
          <div v-if="!panelModules.length" class="panels-empty">没有匹配的模块</div>
        </div>
      </div>
    </template>

    <!-- ==================== 选择用户抽屉 ==================== -->
    <el-drawer
      v-model="drawerVisible"
      :title="drawerTitle"
      size="640px"
      :append-to-body="true"
      @closed="onDrawerClosed"
    >
      <div class="drawer-head">
        <el-input v-model="userKeyword" placeholder="搜索姓名 / 手机号 / 部门" clearable style="width: 100%">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <div v-if="!currentRoleEnabled" class="drawer-warn">
          该角色开关尚未打开，勾选用户后仍需打开「{{ switchLabel }}」才会生效
        </div>
        <div v-else class="drawer-tip">
          只有勾选的用户才会真正生效，未勾选的成员即使在这个角色下也无法进入
        </div>
      </div>

      <el-table :data="pagedUsers" row-key="userId" stripe class="drawer-table" empty-text="该角色下暂无成员">
        <el-table-column width="56" align="center">
          <template #default="{ row }">
            <el-checkbox v-model="row.allowed" />
          </template>
        </el-table-column>
        <el-table-column label="姓名" width="110">
          <template #default="{ row }">{{ row.userName || '-' }}</template>
        </el-table-column>
        <el-table-column label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '—' }}</template>
        </el-table-column>
        <el-table-column label="部门" min-width="110">
          <template #default="{ row }">{{ row.deptName || '—' }}</template>
        </el-table-column>
        <el-table-column label="组织" min-width="130">
          <template #default="{ row }">{{ row.orgName || '—' }}</template>
        </el-table-column>
      </el-table>

      <div class="pager" v-if="filteredUsers.length > 0">
        <el-pagination
          background
          :current-page="userPage"
          :page-size="userPageSize"
          :page-sizes="[10, 20, 50, 100]"
          :total="filteredUsers.length"
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="handleUserSizeChange"
          @current-change="handleUserPageChange"
        />
      </div>

      <template #footer>
        <div class="drawer-foot">
          <span class="drawer-count">已勾选 <b>{{ drawerPicked }}</b> 人</span>
          <div class="foot-actions">
            <el-button @click="drawerVisible = false">取消</el-button>
            <el-button type="primary" @click="confirmUsers">确定</el-button>
          </div>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<script>
import {
  getRoleAccessListAPI,
  getRoleAccessUsersAPI,
  saveRoleAccessAPI,
  getRolePermsAPI,
  saveRolePermsAPI
} from '@/api/wh/access'
import { PERM_TREE, SCOPE_PLATFORM, SCOPE_TENANT } from '@/utils/perm'

export default {
  name: 'RoleAccessEditor',
  props: {
    // PLATFORM=运营后台角色管理，TENANT=企业管理访问设置
    scope: { type: String, default: 'TENANT' },
    tenantId: { type: [String, Number], default: '' },
    title: { type: String, default: '角色管理' },
    subtitle: { type: String, default: '' },
    note: { type: String, default: '' }
  },
  data() {
    return {
      loading: false,
      saving: false,
      keyword: '',
      roles: [],
      // 打开过「选择用户」抽屉的角色，保存时才提交 users，避免覆盖未查看角色的既有勾选
      userTouched: {},
      drawerVisible: false,
      currentRole: null,
      drawerUsers: [],
      userKeyword: '',
      orgKeyword: '',
      orgFilter: '',

      // 列表分页（前端分页，数据一次拉全）
      rolePage: 1,
      rolePageSize: 10,
      userPage: 1,
      userPageSize: 10,

      // 权限配置
      view: 'list',
      permRole: {},
      permSaving: false,
      permLoading: false,
      selected: {},
      dataScope: 'ALL',
      dataScopes: [
        { label: '全部', value: 'ALL' },
        { label: '本组织（含下级）', value: 'DEPT' },
        { label: '仅自己', value: 'SELF' }
      ],
      moduleKeyword: '',
      activeMenu: ''
    }
  },
  computed: {
    isPlatform() {
      return this.scope === 'PLATFORM'
    },
    permScope() {
      return this.isPlatform ? SCOPE_PLATFORM : SCOPE_TENANT
    },
    switchLabel() {
      return this.isPlatform ? '允许登录运营平台' : '允许进入企业管理'
    },
    enabledCount() {
      return this.roles.filter(r => r.enabled).length
    },
    totalPicked() {
      return this.roles.reduce((sum, r) => sum + (Number(r.userCount) || 0), 0)
    },
    currentRoleEnabled() {
      return !!(this.currentRole && this.currentRole.enabled)
    },
    drawerTitle() {
      const role = this.currentRole
      const name = role ? role.roleName || role.roleCode || '' : ''
      return name ? '选择可访问用户 · ' + name : '选择可访问用户'
    },
    filteredUsers() {
      const kw = (this.userKeyword || '').trim().toLowerCase()
      if (!kw) {
        return this.drawerUsers
      }
      return this.drawerUsers.filter(u => {
        const text = [u.userName, u.phone, u.deptName, u.orgName].filter(Boolean).join(' ').toLowerCase()
        return text.indexOf(kw) >= 0
      })
    },
    pagedUsers() {
      const start = (this.userPage - 1) * this.userPageSize
      return this.filteredUsers.slice(start, start + this.userPageSize)
    },
    drawerPicked() {
      return this.drawerUsers.filter(u => u.allowed).length
    },
    orgNodes() {
      const kw = (this.orgKeyword || '').trim()
      const map = {}
      this.roles.forEach(r => {
        const name = r.orgName || '租户级'
        map[name] = (map[name] || 0) + 1
      })
      return Object.keys(map)
        .filter(name => !kw || name.indexOf(kw) >= 0)
        .map(name => ({ name, count: map[name] }))
    },
    filteredRoles() {
      let list = this.roles
      if (this.orgFilter) {
        list = list.filter(r => (r.orgName || '租户级') === this.orgFilter)
      }
      const kw = (this.keyword || '').trim().toLowerCase()
      if (kw) {
        list = list.filter(r => {
          const text = [r.roleName, r.roleCode, r.orgName].filter(Boolean).join(' ').toLowerCase()
          return text.indexOf(kw) >= 0
        })
      }
      return list
    },
    pagedRoles() {
      const start = (this.rolePage - 1) * this.rolePageSize
      return this.filteredRoles.slice(start, start + this.rolePageSize)
    },
    // 权限树按分组聚合
    groups() {
      const tree = PERM_TREE[this.permScope] || []
      const map = {}
      const order = []
      tree.forEach(m => {
        if (!map[m.group]) {
          map[m.group] = { title: m.group, menus: [] }
          order.push(m.group)
        }
        map[m.group].menus.push(m)
      })
      return order.map(g => map[g])
    },
    filteredGroups() {
      const kw = (this.moduleKeyword || '').trim()
      if (!kw) {
        return this.groups
      }
      return this.groups
        .map(g => Object.assign({}, g, { menus: g.menus.filter(m => m.title.indexOf(kw) >= 0 || g.title.indexOf(kw) >= 0) }))
        .filter(g => g.menus.length > 0)
    },
    panelModules() {
      if (this.activeMenu) {
        const hit = (PERM_TREE[this.permScope] || []).find(m => m.key === this.activeMenu)
        return hit ? [hit] : []
      }
      return this.filteredGroups.reduce((arr, g) => arr.concat(g.menus), [])
    },
    checkedMenuCount() {
      return Object.keys(this.selected).filter(k => k.startsWith('menu.')).length
    },
    checkedButtonCount() {
      return Object.keys(this.selected).filter(k => k.startsWith('btn.')).length
    }
  },
  watch: {
    tenantId() {
      if (this.view === 'list') {
        this.loadRoles()
      }
    },
    keyword() {
      this.rolePage = 1
    },
    orgFilter() {
      this.rolePage = 1
    },
    userKeyword() {
      this.userPage = 1
    },
    // 默认落在第一个组织上，不再有「全部角色」的全局视图
    orgNodes(nodes) {
      if (!nodes.length) {
        return
      }
      if (!this.orgFilter || !nodes.some(n => n.name === this.orgFilter)) {
        this.orgFilter = nodes[0].name
      }
    }
  },
  created() {
    this.loadRoles()
  },
  methods: {
    roleRowIndex(i) {
      return (this.rolePage - 1) * this.rolePageSize + i + 1
    },
    handleRoleSizeChange(size) {
      this.rolePageSize = size
      this.rolePage = 1
    },
    handleRolePageChange(page) {
      this.rolePage = page
    },
    handleUserSizeChange(size) {
      this.userPageSize = size
      this.userPage = 1
    },
    handleUserPageChange(page) {
      this.userPage = page
    },
    permKey(action) {
      return (this.isPlatform ? 'btn.platform.access.' : 'btn.tenant.access.') + action
    },
    async loadRoles() {
      this.loading = true
      try {
        const res = await getRoleAccessListAPI({
          scope: this.scope,
          tenantId: this.tenantId || '',
          keyword: this.keyword || ''
        })
        const list = (res && res.data) || []
        this.roles = list.map(item => Object.assign({}, item, {
          enabled: !!item.enabled,
          userCount: Number(item.userCount) || 0,
          permCount: Number(item.permCount) || 0,
          users: null
        }))
        this.userTouched = {}
      } catch (e) {
        this.roles = []
      } finally {
        this.loading = false
      }
    },
    resetSearch() {
      this.keyword = ''
      this.orgKeyword = ''
      const firstOrg = this.orgNodes[0]
      this.orgFilter = firstOrg ? firstOrg.name : ''
    },
    selectOrg(name) {
      this.orgFilter = name
    },

    /* ---------------- 用户勾选 ---------------- */
    async openUsers(row) {
      this.currentRole = row
      this.userKeyword = ''
      this.drawerUsers = []
      this.drawerVisible = true
      if (!row.users) {
        try {
          const res = await getRoleAccessUsersAPI({
            scope: this.scope,
            tenantId: this.tenantId || '',
            roleId: row.roleId
          })
          row.users = ((res && res.data) || []).map(u => Object.assign({}, u, { allowed: !!u.allowed }))
        } catch (e) {
          row.users = []
        }
      }
      this.drawerUsers = row.users.map(u => Object.assign({}, u))
    },
    confirmUsers() {
      if (!this.currentRole) {
        return
      }
      this.currentRole.users = this.drawerUsers.map(u => Object.assign({}, u))
      this.currentRole.userCount = this.drawerUsers.filter(u => u.allowed).length
      this.userTouched[this.currentRole.roleId] = true
      this.drawerVisible = false
    },
    onDrawerClosed() {
      this.currentRole = null
      this.drawerUsers = []
      this.userKeyword = ''
    },

    /* ---------------- 权限配置 ---------------- */
    async openPerm(row) {
      this.permRole = row
      this.view = 'perm'
      this.selected = {}
      this.dataScope = 'ALL'
      this.moduleKeyword = ''
      this.activeMenu = ''
      this.permLoading = true
      try {
        const res = await getRolePermsAPI({
          scope: this.scope,
          tenantId: this.tenantId || '',
          roleId: row.roleId
        })
        const data = (res && res.data) || {}
        const selected = {}
        ;(data.keys || []).forEach(k => {
          selected[k] = true
        })
        this.selected = selected
        // 历史配置值 ORG 与 DEPT 等价，统一归一后展示
        this.dataScope = data.dataScope === 'ORG' ? 'DEPT' : (data.dataScope || 'ALL')
      } catch (e) {
        this.selected = {}
      } finally {
        this.permLoading = false
      }
    },
    backToList() {
      this.view = 'list'
      this.activeMenu = ''
      this.loadRoles()
    },
    cancelPerm() {
      this.view = 'list'
      this.activeMenu = ''
    },
    filterByMenu(m) {
      this.activeMenu = this.activeMenu === m.key ? '' : m.key
    },

    /* 勾选判断 */
    isChecked(key) {
      return !!this.selected[key]
    },
    menuIndeterminate(m) {
      const total = m.buttons.length
      if (!total) return false
      const picked = m.buttons.filter(b => this.selected[b.key]).length
      return picked > 0 && picked < total
    },
    groupChecked(group) {
      return group.menus.every(m => this.selected[m.key] && m.buttons.every(b => this.selected[b.key]))
    },
    groupIndeterminate(group) {
      const all = group.menus.reduce((arr, m) => arr.concat([m.key], m.buttons.map(b => b.key)), [])
      const picked = all.filter(k => this.selected[k]).length
      return picked > 0 && picked < all.length
    },
    setKey(key, val) {
      if (val) {
        this.selected[key] = true
      } else {
        delete this.selected[key]
      }
      this.selected = Object.assign({}, this.selected)
    },
    toggleMenu(m, val) {
      this.setKey(m.key, val)
      m.buttons.forEach(b => this.setKey(b.key, val))
    },
    toggleKey(key, val, m) {
      this.setKey(key, val)
      if (val) {
        this.setKey(m.key, true)
      }
    },
    toggleGroup(group, val) {
      group.menus.forEach(m => this.toggleMenu(m, val))
    },
    async savePerm() {
      this.permSaving = true
      try {
        const keys = Object.keys(this.selected)
        const res = await saveRolePermsAPI({
          scope: this.scope,
          tenantId: this.tenantId || '',
          roleId: this.permRole.roleId,
          roleName: this.permRole.roleName,
          roleCode: this.permRole.roleCode,
          orgId: this.permRole.orgId,
          orgName: this.permRole.orgName,
          dataScope: this.dataScope,
          keys
        })
        const data = (res && res.data) || {}
        this.$message.success('权限已保存：菜单 ' + this.checkedMenuCount + ' 个，按钮 ' + this.checkedButtonCount + ' 个')
        if (this.permRole) {
          this.permRole.permCount = keys.length
        }
        this.view = 'list'
        this.loadRoles()
      } catch (e) {
        this.$message.error('权限保存失败，请稍后重试')
      } finally {
        this.permSaving = false
      }
    },

    /* ---------------- 授权保存 ---------------- */
    async handleSave() {
      this.saving = true
      try {
        const items = this.roles.map(r => {
          const item = {
            roleId: r.roleId,
            roleName: r.roleName,
            roleCode: r.roleCode,
            orgId: r.orgId,
            orgName: r.orgName,
            enabled: !!r.enabled
          }
          if (this.userTouched[r.roleId] && r.users) {
            item.users = r.users.map(u => ({ userId: u.userId, userName: u.userName, allowed: !!u.allowed }))
          }
          return item
        })
        const res = await saveRoleAccessAPI({
          scope: this.scope,
          tenantId: this.tenantId || '',
          items
        })
        const data = (res && res.data) || {}
        this.$message.success(
          '设置已保存：角色变更 ' + (data.roleChanges || 0) + ' 项，用户勾选变更 ' + (data.userChanges || 0) + ' 项'
        )
        this.loadRoles()
      } catch (e) {
        this.$message.error('保存失败，请稍后重试')
      } finally {
        this.saving = false
      }
    }
  }
}
</script>

<style lang="scss" scoped>
$primary: var(--wh-brand);

.role-access {
  min-height: 0;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(29, 36, 51, 0.04);
}

.ra-page-head {
  padding: 16px 16px 12px;
  border-bottom: 1px solid #edf0f3;

  h2 {
    margin: 0;
    color: #1d2433;
    font-size: 20px;
    font-weight: 600;
    line-height: 28px;
  }

  p {
    margin: 4px 0 0;
    color: #667085;
    font-size: 12px;
    line-height: 18px;
  }
}

/* ---------- 工具条 ---------- */
.ra-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 16px;
  padding: 12px 16px;
  border-bottom: 1px solid #edf0f3;
}

.toolbar-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 16px;
}

.ra-stat {
  font-size: 12px;
  color: #667085;

  b {
    color: #17263b;
    margin-left: 2px;
  }

  b.on {
    color: $primary;
  }

  i {
    display: inline-block;
    width: 1px;
    height: 10px;
    margin: 0 10px;
    background: #e5e8ef;
  }
}

.ra-note {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 12px 18px 0;
  padding: 9px 12px;
  border-radius: 10px;
  background: #f7f7fd;
  color: #6b6f80;
  font-size: 12px;
  line-height: 1.6;

  .el-icon {
    color: $primary;
    margin-top: 2px;
  }
}

/* ---------- 两栏主体 ---------- */
.ra-body,
.ra-perm-body {
  display: flex;
  min-height: 420px;
}

.ra-tree,
.perm-tree {
  width: 208px;
  flex: 0 0 208px;
  border-right: 1px solid #f0f2f6;
  display: flex;
  flex-direction: column;
  padding: 12px 12px 16px;

  .tree-head {
    font-size: 14px;
    font-weight: 600;
    color: #17263b;
    padding: 2px 4px 10px;
  }

  .tree-search {
    margin-bottom: 10px;
  }

  .tree-list,
  .perm-tree-list {
    flex: 1;
    overflow-y: auto;
  }
}

.tree-node {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  font-size: 12px;
  color: #4a4f5c;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;

  .el-icon {
    color: #667085;
  }

  .node-name {
    flex: 1;
    min-width: 0;
    line-height: 18px;
    white-space: normal;
    overflow-wrap: anywhere;
  }

  .node-count {
    font-style: normal;
    font-size: 12px;
    color: #667085;
  }

  &:hover {
    background: #f6f7fb;
  }

  &.active {
    background: var(--wh-brand-soft);
    color: $primary;
    font-weight: 600;

    .el-icon,
    .node-count {
      color: $primary;
    }
  }

  &.root {
    margin-bottom: 4px;
  }
}

.tree-empty {
  padding: 18px 10px;
  text-align: center;
  font-size: 12px;
  color: #667085;
}

/* ---------- 右侧角色表 ---------- */
.ra-main {
  flex: 1;
  min-width: 0;
  padding: 12px 18px 18px;
}

.ra-search {
  display: flex;
  align-items: center;
  gap: 10px;
  padding-bottom: 12px;

  .el-input {
    width: 320px;
  }
}

.ra-table {
  width: 100%;
}

.ra-table :deep(.el-table__cell) {
  vertical-align: middle;
}

.role-cell :deep(.el-tag) {
  flex: 0 0 auto;
}

.role-cell {
  display: flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 4px 8px;
  min-width: 0;
}

.role-name {
  min-width: 0;
  flex: 0 1 auto;
  color: #1d2433;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.role-code {
  margin-top: 2px;
  color: #667085;
  font-size: 12px;
  line-height: 16px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.org-text {
  font-size: 12px;
  color: #4a4f5c;
}

.th-help {
  display: inline-flex;
  align-items: center;
  gap: 3px;

  .el-icon {
    font-size: 14px;
    color: #667085;
  }
}

.link-entry {
  border: none;
  background: transparent;
  color: var(--wh-brand-dark);
  font-size: 12px;
  cursor: pointer;
  padding: 2px 4px;
  border-radius: 6px;

  &:hover {
    color: $primary;
    background: #f4f6ff;
  }
}

/* ---------- 权限配置 ---------- */
.ra-perm-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 18px;
  border-bottom: 1px solid #f0f2f6;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: none;
  background: transparent;
  color: #6b6f80;
  font-size: 14px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;

  .arrow {
    color: #667085;
  }

  &:hover {
    color: $primary;
    background: #f7f6ff;
  }
}

.perm-head-actions {
  display: flex;
  gap: 8px;
}

.ra-perm-meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 24px;
  padding: 12px 16px;
  border-bottom: 1px solid #edf0f3;
  background: #f8f9fb;
  color: #3d4351;
  font-size: 14px;

  .meta-role {
    min-width: 0;
    line-height: 20px;
    overflow-wrap: anywhere;
  }

  .meta-role b {
    color: #1d2433;
    font-size: 14px;
  }

  .meta-org {
    margin-left: 2px;
    color: #667085;
  }

  .meta-scope {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 6px;

    .req {
      color: #b42318;
    }

    .scope-help {
      color: #667085;
      cursor: help;
    }
  }
}

.perm-group {
  margin-bottom: 4px;
}

.group-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 6px;
  border-radius: 8px;

  .group-name {
    font-size: 12px;
    font-weight: 600;
    color: #33384a;
    cursor: pointer;
  }
}

.menu-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 6px 6px 26px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s;

  .menu-name {
    font-size: 12px;
    color: #4a4f5c;
  }

  &:hover {
    background: #f6f7fb;
  }

  &.active {
    background: var(--wh-brand-soft);

    .menu-name {
      color: $primary;
      font-weight: 600;
    }
  }
}

.perm-panels {
  flex: 1;
  min-width: 0;
  padding: 14px 18px 20px;
  overflow-y: auto;
}

.panels-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 4px 12px;
  padding-bottom: 12px;
  color: #667085;
  font-size: 12px;
  line-height: 18px;

  b {
    color: $primary;
    margin: 0 2px;
  }

  .panels-tip {
    color: #667085;
  }
}

.perm-card {
  display: flex;
  border: 1px solid #eef1f6;
  border-radius: 10px;
  margin-bottom: 12px;
  overflow: hidden;
  background: #fff;

  &.active {
    border-color: #d9d4fb;
    box-shadow: 0 0 0 2px rgba(91, 84, 232, 0.06);
  }

  &.off .card-title {
    color: #667085;
  }
}

.card-side {
  width: 186px;
  flex: 0 0 186px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  background: #fff;
  border-right: 1px solid #f1f3f7;

  .card-title {
    font-size: 14px;
    font-weight: 600;
    color: #17263b;
  }
}

.card-main {
  flex: 1;
  min-width: 0;
  padding: 8px 14px 10px;
  background: #f8f9fc;
}

.perm-label {
  font-size: 12px;
  color: #667085;
  margin-bottom: 3px;
}

.perm-options {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;

  .perm-empty {
    font-size: 12px;
    color: #667085;
  }
}

.panels-empty {
  padding: 40px 0;
  text-align: center;
  font-size: 12px;
  color: #667085;
}

/* ---------- 用户抽屉 ---------- */
.drawer-head {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-bottom: 12px;
}

.drawer-tip,
.drawer-warn {
  font-size: 12px;
  line-height: 1.6;
  padding: 8px 10px;
  border-radius: 8px;
}

.drawer-tip {
  color: #6b6f80;
  background: #f7f8fa;
}

.drawer-warn {
  color: #875100;
  background: #fff8e8;
}

.drawer-table {
  width: 100%;
}

.drawer-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.drawer-count {
  font-size: 12px;
  color: #667085;

  b {
    color: $primary;
  }
}

.foot-actions {
  display: flex;
  gap: 8px;
}

@media (max-width: 1000px) {
  .ra-tree,
  .perm-tree {
    width: 176px;
    flex-basis: 176px;
  }

  .card-side {
    width: 152px;
    flex-basis: 152px;
  }
}

@media (max-width: 760px) {
  .ra-body,
  .ra-perm-body {
    flex-direction: column;
  }

  .ra-tree,
  .perm-tree {
    width: 100%;
    max-height: 220px;
    flex-basis: auto;
    border-right: none;
    border-bottom: 1px solid #edf0f3;
  }

  .ra-main,
  .perm-panels {
    padding: 12px;
  }

  .ra-search {
    flex-wrap: wrap;
  }

  .ra-search .el-input {
    width: 100%;
  }

  .perm-card {
    flex-direction: column;
  }

  .card-side {
    width: 100%;
    flex-basis: auto;
    border-right: none;
    border-bottom: 1px solid #edf0f3;
  }

  .drawer-foot {
    flex-wrap: wrap;
  }
}
</style>

