import { getToken, setToken, removeToken, setCookie, removeCookie } from '@/utils/auth'
import defAva from '@/assets/images/avatar.png'
import { loginApi, getUserInfoApi, getFileType } from '@/api/login'
import { dynamicRoutes } from '@/router'

const useUserStore = defineStore(
  'user',
  {
    state: () => ({
      token: getToken(),
      name: '',
      userId: '',
      avatar: defAva,
      roleList: [],
      isSysAdmin: false,
      permissions: [], // 菜单权限
      btnPermissions: [], // 操作按钮权限
      sidebarRoutes: [], // 左侧菜单
      menuMap: {}, // 权限字符和菜单信息映射
    }),
    actions: {
      // 登录
      login(data) {
        return new Promise((resolve, reject) => {
          loginApi(data).then(res => {
            const { data } = res
            const token = data.token
            setToken(token)
            resolve()
          }).catch(() => { reject('登录出错，请重试！') })
        })
      },
      // 获取用户信息
      getInfo() {
        return new Promise((resolve, reject) => {
          getUserInfoApi().then(res => {
            const { data } = res
            this.name = data.nameCn
            this.roleList = data.roleList || []
            this.avatar = data.avatarPath || defAva
            this.userId = data.userId
            this.isSysAdmin = data.phone === 'admin'
            if (this.isSysAdmin) {
              this.roleList = ['systemAdmin']
            }
            sessionStorage.setItem('username', data.username)
            // 菜单权限
            if (data.menuList && data.menuList.length > 0) {
              this.menuList = data.menuList
              const permissionsList = []
              const btnList = []
              this.menuMap = {}
              data.menuList.forEach(item => {
                if ((item.menuType === 1 || item.menuType === 3) && item.permission) {
                  permissionsList.push(item.permission)
                  this.menuMap[item.permission] = {
                    menuId: item.menuId,
                    menuName: item.menuName,
                  }
                } else if (item.menuType === 2 && item.permission) {
                  btnList.push(item.permission)
                }
              })
              this.permissions = permissionsList
              this.btnPermissions = btnList
            }
            this.getFileType()
            resolve()
          }).catch(() => { reject() })
        })
      },
      // 退出系统
      logOut() {
        return new Promise((resolve) => {
          // logout(this.token).then(() => {
          this.token = ''
          this.roleList = []
          this.avatar = defAva
          this.menuMap = {}
          sessionStorage.removeItem('username')
          removeCookie('fileUploadType')
          removeToken()
          resolve()
          // }).catch(error => {
          //   reject(error)
          // })
        })
      },
      // 获取上传文件类型
      getFileType() {
        return new Promise((resolve, reject) => {
          getFileType().then(res => {
            const { data } = res
            setCookie('fileUploadType', data)
            resolve()
          }).catch(() => { reject() })
          resolve()
        })
      },
      // 获取动态路由
      generateRoutes() {
        return new Promise(resolve => {
          const dynamicArr = filterDynamicRoutes(this.menuMap, this.isSysAdmin)
          this.sidebarRoutes = dynamicArr

          resolve(dynamicArr)
        })
      }
    }
  })


// 验证动态菜单权限
function filterDynamicRoutes(menuMap, isSysAdmin = false) {
  const copyDynamics = [...dynamicRoutes]
  if (isSysAdmin) {
    return copyDynamics
  }
  function handlePermi(item) {
    return item.meta?.permissions || item?.permissions || []
  }
  function handleMenuItem(data, arr = []) {
    if (handlePermi(data)) {
      const common = allKeys.filter(x => handlePermi(data).indexOf(x) !== -1)
      if (common.length > 0 || handlePermi(data).indexOf('*:*:*') !== -1) {
        arr.push(data)
        if (common.length === 1) {
          data.meta.menuId = menuMap[common[0]]?.menuId
        } else {
          data.meta.menuId = []
          common.forEach(i => {
            data.meta.menuId.push(menuMap[i]?.menuId)
          })
        }
      }
    }
  }
  const allKeys = Object.keys(menuMap)
  copyDynamics.forEach(item1 => {
    if (item1.children && item1.children.length > 0) {
      const arr = []
      item1.children.forEach(item2 => {
        handleMenuItem(item2, arr)
      })
      item1.children = arr
    } else {
      handleMenuItem(item1)
    }
  })
  const array = copyDynamics.filter(i => (i.children && i.children.length > 0) || i.meta?.menuId)

  return array
}

export default useUserStore
