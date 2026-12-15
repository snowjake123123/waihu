import useUserStore from '@/store/modules/user'

/**
 * 字符权限校验(按钮)
 * @param {Array} value 校验值
 * @returns {Boolean}
 */
export function checkPermi(value) {
  if (typeof value === 'boolean') {
    return value
  } else if (typeof value === 'undefined') {
    // TO DO 后期需要改为 reture false
    return true
  } else if (value && value instanceof Array && value.length > 0) {
    const permissions = useUserStore().btnPermissions
    const permissionDatas = value
    const allPermi = '*:*:*'

    const hasPermission = permissions.some(permission => {
      return allPermi === permission || permissionDatas.includes(permission)
    })

    if (!hasPermission) {
      return false
    }
    return true
  } else {
    // console.error(`need roles! Like checkPermi="['system:user:add','system:user:edit']"`)
    return false
  }
}

/**
 * 字符权限校验(菜单)
 * @param {Array} value 校验值
 * @returns {Boolean}
 */
export function checkMenuPermi(value) {
  if (value && value instanceof Array) {
    if (value.length > 0) {
      const permissions = useUserStore().permissions
      const permissionDatas = value
      const allPermission = '*:*:*'
      const hasPermission = permissions.some(permission => {
        return allPermission === permission || permissionDatas.includes(permission)
      })

      if (!hasPermission) {
        return false
      }
      return true
    } else {
      return false
    }
  } else {
    console.error(`权限设置错误，如 checkPermi="['system:user:add','system:user:edit']"`)
    return false
  }
}
