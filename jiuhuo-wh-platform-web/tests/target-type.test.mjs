import test from 'node:test'
import assert from 'node:assert/strict'

/**
 * 档案归属单一来源：标准值 CUSTOMER/SUPPLIER/LOGISTICS/OTHER，历史 CARRIER/DEALINGS 读取兼容
 */
const { normalizeTargetType, targetTypeLabel, TARGET_TYPE_OPTIONS } = await import('../src/utils/wh-target-type.js')

test('标准取值保持不变', () => {
  assert.equal(normalizeTargetType('CUSTOMER'), 'CUSTOMER')
  assert.equal(normalizeTargetType('SUPPLIER'), 'SUPPLIER')
  assert.equal(normalizeTargetType('LOGISTICS'), 'LOGISTICS')
  assert.equal(normalizeTargetType('OTHER'), 'OTHER')
})

test('历史取值归一：CARRIER→LOGISTICS、DEALINGS→OTHER', () => {
  assert.equal(normalizeTargetType('carrier'), 'LOGISTICS')
  assert.equal(normalizeTargetType('DEALINGS'), 'OTHER')
  assert.equal(normalizeTargetType(''), 'OTHER')
  assert.equal(normalizeTargetType('UNKNOWN'), 'OTHER')
})

test('展示文案兼容历史取值', () => {
  assert.equal(targetTypeLabel('LOGISTICS'), '承运商')
  assert.equal(targetTypeLabel('CARRIER'), '承运商')
  assert.equal(targetTypeLabel('DEALINGS'), '服务商')
  assert.equal(targetTypeLabel('OTHER'), '其他')
  assert.equal(targetTypeLabel(''), '')
})

test('下拉选项只暴露标准取值', () => {
  assert.deepEqual(TARGET_TYPE_OPTIONS.map(t => t.value), ['CUSTOMER', 'SUPPLIER', 'LOGISTICS', 'OTHER'])
})
