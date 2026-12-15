import JSEncrypt from 'jsencrypt/bin/jsencrypt.min'
import useUserStore from '@/store/modules/user'
import axios from 'axios'
import { useWindowSize } from '@vueuse/core'
import Decimal from 'decimal.js'

const { height } = useWindowSize() // 窗口高度

// 返回项目路径
export function getNormalPath(p) {
  if (p.length === 0 || !p || p === 'undefined') {
    return p
  }
  const res = p.replace('//', '/')
  if (res[res.length - 1] === '/') {
    return res.slice(0, res.length - 1)
  }
  return res
}

/**
 * 构造树型结构数据
 * @param {*} data 数据源
 * @param {*} id id字段 默认 'id'
 * @param {*} parentId 父节点字段 默认 'parentId'
 * @param {*} children 孩子节点字段 默认 'children'
 */
export function handleTree(data, id, parentId, children) {
  const config = {
    id: id || 'id',
    parentId: parentId || 'parentId',
    childrenList: children || 'children'
  }

  var childrenListMap = {}
  var nodeIds = {}
  var tree = []

  for (const d of data) {
    const parentId = d[config.parentId]
    if (childrenListMap[parentId] == null) {
      childrenListMap[parentId] = []
    }
    nodeIds[d[config.id]] = d
    childrenListMap[parentId].push(d)
  }

  for (const d of data) {
    const parentId = d[config.parentId]
    if (nodeIds[parentId] == null) {
      tree.push(d)
    }
  }

  for (const t of tree) {
    adaptToChildrenList(t)
  }

  function adaptToChildrenList(o) {
    if (childrenListMap[o[config.id]] !== null) {
      o[config.childrenList] = childrenListMap[o[config.id]]
    }
    if (o[config.childrenList]) {
      for (const c of o[config.childrenList]) {
        adaptToChildrenList(c)
      }
    }
  }
  return tree
}

/**
 * 密码加密
 * @param {*String} txt
 * @returns String
 */
export function encrypt(txt) {
  // 公钥
  const publicKey = 'MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQCZj6L3DlNRwOfVh2wtEyx7oNmRKp2n0AKa5P+EUjrePIiIFeUKWwkLV+zkNlUftgQERezZ8SE+r0rEcZ7eo7pvlIQbqgIzFqUooCrZYYhike6gTIXfy2ASeRXffBS7g6QuM7+FaL72SQeVG7zWFCYklm5iD/JKIA7RrPsUE4Nj/QIDAQAB'
  const encryptor = new JSEncrypt()
  encryptor.setPublicKey(publicKey)
  return encryptor.encrypt(txt)
}

// 获取年月日
export function getCurrentDate() {
  const date = new Date()
  const y = date.getFullYear()
  const m = date.getMonth() + 1 >= 10 ? date.getMonth() + 1 : `0${date.getMonth() + 1}`
  const d = date.getDate() >= 10 ? date.getDate() : `0${date.getDate()}`
  return `${y}-${m}-${d}`
}

// 获取创建人和时间
export function getCreateUserAndTime() {
  return {
    createName: useUserStore().name || sessionStorage.getItem('username') || '',
    createTime: getCurrentDate()
  }
}
// 表单重置
export function resetForm(refName) {
  if (this.$refs[refName]) {
    this.$refs[refName].resetFields()
  }
}

/**
 * 设置操作菜单不可点击
 * @param {Array} menus 需要设置的数据源
 * @param {Arrat} handles 需要操作的id集合
 * @param {Boolean} except 是否排除id集合以外的
 */
export const handleMenuDisable = (menus = [], handles = [], except = false) => {
  if (menus.length === 0) {
    return
  }
  menus.forEach(item => {
    const has = handles.indexOf(item.id) !== -1
    if (except) {
      item.disabled = !has
    } else {
      item.disabled = has
    }
    if (item.children && item.children.length > 0) {
      item.children.forEach(it => {
        const flag = handles.indexOf(it.id) !== -1
        if (except) {
          it.disabled = !flag
        } else {
          it.disabled = flag
        }
      })
    }
  })
}

/**
 * 下载文件到本地   避免跨域
 * @param {String} filePath 文件url
 * @param {String} fileName 文件名称
 * @returns {void}
 */
export async function downloadFileLocal(fileUrl, fileName) {
  const res = await axios({
    method: 'get',
    url: fileUrl,
    responseType: 'blob'
  }).catch(() => {})
  if (!res) {
    ElMessage.error('下载失败！')
    return
  }
  const newUrl = window.URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = newUrl
  a.download = fileName
  a.click()
  a.remove()
  window.URL.revokeObjectURL(newUrl)
}

/**
  * 数组去重
  */
export function deduplicate(arr, t = '') {
  let newArr = []
  if (t) { // 有指定字段
    newArr = arr.filter(function(item) {
      return newArr.includes(item[t]) ? '' : newArr.push(item[t])
    })
  } else { // 无指定字段
    newArr = arr.filter(function(item) {
      return newArr.includes(item) ? '' : newArr.push(item)
    })
  }
  return newArr
}

// 深拷贝
export function deepClone(obj, hash = new WeakMap()) {
  // 如果obj不是对象或者为null，直接返回
  if (obj == null || typeof obj !== 'object') {
    return obj
  }
  // 如果hash中已经存在obj，说明遇到了循环引用，直接返回之前拷贝的对象
  if (hash.has(obj)) {
    return hash.get(obj)
  }
  // 创建一个与obj同类型的空对象
  const cloneObj = Array.isArray(obj) ? [] : {}
  // 将obj和cloneObj存入hash，表示obj已经被拷贝过
  hash.set(obj, cloneObj)
  // 遍历obj的所有属性，递归拷贝
  for (const key in obj) {
    if (Object.prototype.hasOwnProperty.call(obj, key)) {
      cloneObj[key] = deepClone(obj[key], hash)
    }
  }
  return cloneObj
}

/**
 * 动态设置列表表格高度
 * @param {*object} tableRef 表格ref
 * @param {*boolean} hasPagination 是否有分页
 * @param {*number} num 追加高度
 * @param minHeight
 * @returns {*void}
 */
export function getTableListHeight(tableRef, hasPagination = true, num = 0, minHeight = 0) {
  const tableHeight = computed(() => {
    if (tableRef) {
      const top = tableRef.$el.getBoundingClientRect().top
      if (hasPagination) { // 有分页
        // 屏幕高度 - table顶部距离 - 分页高度 - 下边距
        return height.value - top - 100 - 15 - num
      } else { // 无分页
        // 屏幕高度 - table顶部距离 - 下边距
        return height.value - top - 15 - num
      }
    }
  })
  if (minHeight > 0 && tableHeight.value > 0) {
    return tableHeight.value > minHeight ? tableHeight.value : minHeight
  }
  return tableHeight.value
}

/**
 * 金额统一处理：后端可能返回 123.000000 / 123.000001 这类格式，
 * 用 decimal.js 四舍五入保留两位小数（原生 toFixed 有浮点误差，如 (1.005).toFixed(2) 得 "1.00"）
 * @param {*string|number} value 金额（数字或字符串均可）
 * @returns {*string} 空值/非法值返回 ''，否则返回两位小数格式的字符串，如 "123.00"
 */
export function formatMoney(value) {
  if (value === null || value === undefined || value === '') return ''
  try {
    return new Decimal(value).toFixed(2, Decimal.ROUND_HALF_UP)
  } catch (e) {
    return ''
  }
}

/**
 * 金额转数字：同样四舍五入保留两位小数，用于计算或提交后端
 * @param {*string|number} value 金额（数字或字符串均可）
 * @returns {*number|null} 空值/非法值返回 null，否则返回 Number，如 123.46
 */
export function moneyToNumber(value) {
  if (value === null || value === undefined || value === '') return null
  try {
    return Number(new Decimal(value).toFixed(2, Decimal.ROUND_HALF_UP))
  } catch (e) {
    return null
  }
}
