<template>
  <div class="navbar">
    <hamburger id="hamburger-container" :is-active="appStore.sidebar.opened" class="hamburger-container" @toggle-click="toggleSideBar" />
    <div class="right-menu">
      <el-popover
        ref="themePopoverRef"
        placement="bottom"
        title="切换主题色"
        :width="220"
        trigger="click"
        @hide="themePopoverHide"
      >
        <template #reference>
          <svg-icon icon-class="skin" class="skin pointer" />
        </template>
        <div class="themePick">
          <div class="colors">
            <div v-for="item in themeColors" :key="item" class="item pointer" :style="{ backgroundColor: item }" :class="{ selected: selectTheme === item }" @click="themeClick(item)"></div>
          </div>
          <div class="btn">
            <el-button size="small" @click="themeCertain">确定</el-button>
          </div>
        </div>
      </el-popover>
      <screenfull id="screenfull" class="right-menu-item hover-effect" />
      <img :src="userStore.avatar" class="user-avatar" @click="userAvatarClick" />
      <el-dropdown trigger="click">
        <div class="avatar-container flex">
          <div class="avatar-center">
            <div class="name">{{ userStore.name }}</div>
            <div class="role">{{ roleNames || ' ' }}</div>
          </div>
          <el-icon><ArrowDown /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item @click="changePwdClick">修改密码</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <div class="flex log-out" @click="logout">
        <svg-icon icon-class="logout" class="icon"></svg-icon>
        <div class="text">退出</div>
      </div>
    </div>
    <!-- 修改密码 -->
    <ChangePwd ref="resetPwdRef" />
    <!-- 修改用户信息 -->
    <ChangeInfo ref="changeUserInfoRef" @refresh="refreshUserInfo" />
  </div>
</template>

<script setup>
import Hamburger from '@/components/Hamburger'
import Screenfull from '@/components/Screenfull'
import useAppStore from '@/store/modules/app'
import useUserStore from '@/store/modules/user'
import useSettingsStore from '@/store/modules/settings'
import { handleThemeStyle } from '@/utils/theme'
import ChangePwd from './User/change-pwd'
import ChangeInfo from './User/change-info'

const { proxy } = getCurrentInstance()
const settingsStore = useSettingsStore()
// 切换主题色
const themeColors = ref(['#3481E3', '#409EFF', '#ff4500', '#ff8c00', '#ffd700', '#90ee90', '#00ced1', '#1e90ff', '#c71585'])
const selectTheme = ref(settingsStore.theme)
const themePopoverRef = ref()

const appStore = useAppStore()
const userStore = useUserStore()
const resetPwdRef = ref()
const changeUserInfoRef = ref()
const roleNames = computed(() => {
  const list = userStore.roleList || []
  return list.map(i => i.roleName).join(',') || '系统管理员'
})

onMounted(() => {

})

function toggleSideBar() {
  appStore.toggleSideBar()
}

// 主题色选中
const themeClick = (val) => {
  selectTheme.value = val
}

// 主题色弹框隐藏
const themePopoverHide = () => {
  const color = settingsStore.theme
  if (selectTheme.value !== color) {
    selectTheme.value = color
  }
}

// 主题色确定选择
const themeCertain = () => {
  const val = selectTheme.value
  settingsStore.changeSetting({ key: 'theme', value: val })
  handleThemeStyle(val)
  themePopoverRef.value.hide()
}

// 修改密码
const changePwdClick = () => {
  resetPwdRef.value.open(userStore.userId)
}

// 用户信息
const userAvatarClick = () => {
  if (userStore.isSysAdmin) {
    return
  }
  changeUserInfoRef.value.open(userStore.userId)
}

// 用户信息修改成功
const refreshUserInfo = () => {
  userStore.getInfo()
}

// 退出登录
function logout() {
  proxy.$modal.confirm('确定注销并退出系统吗？').then(() => {
    userStore.logOut().then(() => {
      location.href = '/'
    })
  }).catch(() => { })
}
</script>

<style lang='scss' scoped>
.flex {
  display: flex;
  align-items: center;
}
.navbar {
  height: 50px;
  overflow: hidden;
  position: relative;
  background: #fff;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.08);

  .hamburger-container {
    line-height: 46px;
    height: 100%;
    float: left;
    cursor: pointer;
    transition: background 0.3s;
    -webkit-tap-highlight-color: transparent;

    &:hover {
      background: rgba(0, 0, 0, 0.025);
    }
  }
  .right-menu {
    float: right;
    display: flex;
    align-items: center;
    height: 100%;

    &:focus {
      outline: none;
    }
    // 主题色
    .skin {
      margin: 0 20px;
      font-size: 21px;
      color: var(--el-color-primary);
      outline: none;
      cursor: pointer;
    }

    .right-menu-item {
      display: flex;
      align-items: center;
      color: var(--el-color-primary);
      margin-right: 20px;

      &.hover-effect {
        cursor: pointer;
        transition: background 0.3s;

        &:hover {
          background: rgba(0, 0, 0, 0.025);
        }
      }
    }
    .user-avatar {
      cursor: pointer;
      width: 40px;
      height: 40px;
      border-radius: 10px;
    }
    .avatar-container {
      margin-right: 30px;
      cursor: pointer;

      .avatar-center {
        margin-left: 10px;
        margin-right: 12px;

        .name {
          font-size: 14px;
          color: #333;
        }
        .role {
          margin-top: 5px;
          font-size: 11px;
          color: #999;
          max-width: 170px;
          white-space: nowrap;
          overflow: hidden;
          text-overflow: ellipsis;
        }
      }

      i {
        font-size: 12px;
        color: #333;
      }
    }

    .log-out {
      margin-right: 30px;
      cursor: pointer;

      .text {
        margin-left: 7px;
        color: #333;
        font-size: 14px;
      }
      .icon {
        color: var(--el-color-primary);
        font-size: 18px;
      }
    }
  }
}
.themePick {
  padding-top: 10px;
  .colors {
    display: flex;
    flex-wrap: wrap;
    .item {
      margin: 0 8px 8px 0;
      width: 20px;
      height: 20px;
      border-radius: 4px;
    }
    .selected {
      box-shadow: 0 0 3px 2px var(--el-color-primary);
    }
  }
  .btn {
    text-align: right;
  }
}
</style>
