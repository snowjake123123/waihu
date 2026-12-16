<template>
  <div class="no-perm">
    <div class="no-perm__card">
      <div class="no-perm__badge">403</div>
      <h3>当前账号没有可访问的页面权限</h3>
      <p>企业已开启「无角色默认菜单关闭」，你需要管理员在「访问设置」中为角色勾选菜单权限后再进入工作台。</p>
      <div class="no-perm__actions">
        <el-button type="primary" @click="reload">重新检查权限</el-button>
        <el-button @click="logout">退出登录</el-button>
      </div>
    </div>
  </div>
</template>

<script>
import { ElMessage } from 'element-plus'
import { logoutWhAPI } from '@/api/wh/index'
import { clearPerms } from '@/utils/perm'

/**
 * 无权限页：F2 关闭默认菜单后，无授权账号停在这里，
 * 不再裸跳登录页（登录态是有效的，只是没有任何页面授权）。
 */
export default {
  name: 'WhNoPermission',
  methods: {
    async reload() {
      clearPerms()
      window.location.reload()
    },
    async logout() {
      try {
        await logoutWhAPI()
      } catch (e) {
        // 退出失败也回到登录页，避免停留在无权限页
      }
      this.$router.replace('/login')
    },
    handleError(e) {
      ElMessage.warning((e && e.message) || '操作失败')
    }
  }
}
</script>

<style lang="scss" scoped>
.no-perm {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--wh-bg, #f5f7fa);

  &__card {
    width: 460px;
    max-width: calc(100vw - 40px);
    padding: 36px 32px;
    background: #fff;
    border-radius: 12px;
    box-shadow: 0 8px 32px rgba(16, 24, 40, 0.08);
    text-align: center;
  }

  &__badge {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 64px;
    height: 64px;
    margin-bottom: 16px;
    border-radius: 50%;
    background: rgba(var(--wh-brand-rgb), 0.1);
    color: var(--wh-brand);
    font-size: 18px;
    font-weight: 700;
  }

  h3 {
    margin: 0 0 10px;
    color: var(--wh-text);
    font-size: 17px;
  }

  p {
    margin: 0 0 24px;
    color: var(--wh-text-tertiary);
    font-size: 13px;
    line-height: 22px;
  }

  &__actions {
    display: flex;
    justify-content: center;
    gap: 12px;
  }
}
</style>
