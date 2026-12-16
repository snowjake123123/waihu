<template>
  <div class="access-page">
    <div class="tenant-bar">
      <span class="bar-label">配置租户</span>
      <wh-tenant-select v-model="tenantId" placeholder="默认当前登录租户" width="280px" />
      <span class="bar-hint">角色来自 ERP，选中租户后只配置该租户的角色</span>
    </div>

    <role-access-editor
      scope="PLATFORM"
      :tenant-id="tenantId"
      title="角色管理"
      subtitle="按组织查看角色，角色可授权可访问用户，并可配置菜单与按钮权限"
      note="角色开关与用户勾选必须同时命中才可登录：只打开角色开关、未勾选任何用户时，该角色下没人能进运营后台。点开「权限」可为角色勾选可见菜单与可用按钮；某端所有角色都没有权限记录时默认不限制。平台运营白名单账号不受角色权限限制。"
    />
  </div>
</template>

<script>
import RoleAccessEditor from '@/components/RoleAccessEditor.vue'

export default {
  name: 'WhPlatformAccess',
  components: { RoleAccessEditor },
  data() {
    return {
      tenantId: ''
    }
  }
}
</script>

<style lang="scss" scoped>
.access-page {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 100%;
}

.tenant-bar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
  padding: 12px;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  background: #ffffff;

  .bar-label {
    color: #3d4351;
    font-size: 14px;
    font-weight: 600;
  }

  .bar-hint {
    color: #667085;
    font-size: 12px;
    line-height: 18px;
  }
}
</style>
