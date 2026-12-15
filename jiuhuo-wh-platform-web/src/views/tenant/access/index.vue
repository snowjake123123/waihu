<template>
  <div class="access-page">
    <role-access-editor
      scope="TENANT"
      title="访问设置"
      subtitle="按组织查看角色，角色可授权可访问用户，并可配置菜单与按钮权限"
      note="总经理与租户管理员默认就能使用企业管理菜单，不在此处配置；这里做增量授权：角色开关打开且该角色下勾选了用户，对应账号左侧才会出现「企业运营 / 费用中心」菜单。点开「权限」可为角色勾选可见菜单与可用按钮，未配置权限的内置管理员不受限制；增量授权的普通角色只看到被勾选的菜单与按钮。"
    />
  </div>
</template>

<script>
import RoleAccessEditor from '@/components/RoleAccessEditor.vue'

export default {
  name: 'WhTenantAccess',
  components: { RoleAccessEditor }
}
</script>

<style lang="scss" scoped>
.access-page {
  display: flex;
  flex-direction: column;
  min-height: 100%;
  background: transparent;
}
</style>
