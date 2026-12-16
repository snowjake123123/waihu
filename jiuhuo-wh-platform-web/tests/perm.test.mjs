import test from 'node:test'
import assert from 'node:assert/strict'

/**
 * localStorage 桩：perm.js 只在函数调用时读取，挂到 globalThis 即可
 */
function installStorage(initial) {
  const store = new Map(Object.entries(initial || {}))
  globalThis.localStorage = {
    getItem: key => (store.has(key) ? store.get(key) : null),
    setItem: (key, value) => store.set(key, String(value)),
    removeItem: key => store.delete(key)
  }
  return store
}

const { hasPerm, setPerms, clearPerms, filterMenuItems, isUnrestricted, WORKBENCH_MENU_KEYS } =
  await import('../src/utils/perm.js')

test('未配置权限时 hasPerm 一律拒绝（fail-close）', () => {
  installStorage()
  assert.equal(hasPerm(WORKBENCH_MENU_KEYS.home), false)
  assert.equal(hasPerm('btn.platform.tenant.refresh'), false)
  // 空 key 也不再默认放行
  assert.equal(hasPerm(''), false)
  assert.equal(hasPerm(null), false)
})

test('权限加载后只放行已授予的键', () => {
  installStorage()
  setPerms({
    TENANT: { menus: [WORKBENCH_MENU_KEYS.home], buttons: [] },
    PLATFORM: { menus: [], buttons: ['btn.platform.tenant.refresh'] }
  })
  assert.equal(hasPerm(WORKBENCH_MENU_KEYS.home), true)
  assert.equal(hasPerm(WORKBENCH_MENU_KEYS.record), false)
  assert.equal(hasPerm('btn.platform.tenant.refresh'), true)
  assert.equal(hasPerm('btn.platform.tenant.assignApp'), false)
})

test('内置管理员 unrestricted 时全部放行', () => {
  installStorage()
  setPerms({ TENANT: { unrestricted: true }, PLATFORM: null })
  assert.equal(isUnrestricted('TENANT'), true)
  assert.equal(hasPerm(WORKBENCH_MENU_KEYS.summary), true)
  // 另一端未配置仍然拒绝
  assert.equal(hasPerm('menu.platform.tenant'), false)
})

test('菜单过滤在未配置权限时返回空列表，unrestricted 时原样返回', () => {
  installStorage()
  const menus = [{ items: [{ path: '/workbench/home', permKey: WORKBENCH_MENU_KEYS.home }] }]
  assert.deepEqual(filterMenuItems(menus[0].items, 'TENANT'), [])

  setPerms({ TENANT: { harmless: true, menus: [WORKBENCH_MENU_KEYS.home], buttons: [] } })
  assert.equal(filterMenuItems(menus[0].items, 'TENANT').length, 1)

  setPerms({ TENANT: { unrestricted: true } })
  assert.equal(filterMenuItems(menus[0].items, 'TENANT').length, 1)

  clearPerms()
  assert.equal(hasPerm(WORKBENCH_MENU_KEYS.home), false)
})
