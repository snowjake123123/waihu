/**
 * 档案归属枚举（单一来源）
 * <p>
 * 与后端 WhTargetType 保持一致：标准取值 CUSTOMER / SUPPLIER / LOGISTICS / OTHER。
 * 历史数据里存在 CARRIER（承运商）、DEALINGS（服务商）两套旧值，
 * 读取时归一展示、筛选时由后端同时命中新旧取值，新写入一律用标准取值。
 */
export const TARGET_TYPE_OPTIONS = [
  { value: 'CUSTOMER', label: '客户' },
  { value: 'SUPPLIER', label: '供货商' },
  { value: 'LOGISTICS', label: '承运商' },
  { value: 'OTHER', label: '其他' }
]

const LABELS = {
  CUSTOMER: '客户',
  SUPPLIER: '供货商',
  LOGISTICS: '承运商',
  CARRIER: '承运商',
  DEALINGS: '服务商',
  OTHER: '其他'
}

/** 历史取值 → 标准取值 */
const ALIAS = {
  CARRIER: 'LOGISTICS',
  DEALINGS: 'OTHER'
}

/** 归一为标准取值，空值与未知值归入 OTHER */
export function normalizeTargetType(raw) {
  if (!raw) return 'OTHER'
  const value = String(raw).trim().toUpperCase()
  if (ALIAS[value]) return ALIAS[value]
  return LABELS[value] ? value : 'OTHER'
}

/** 展示文案（兼容历史取值） */
export function targetTypeLabel(raw) {
  if (!raw) return ''
  const value = String(raw).trim().toUpperCase()
  return LABELS[value] || '其他'
}

/** 标签色（兼容历史取值） */
export function targetTypeTag(raw) {
  switch (normalizeTargetType(raw)) {
    case 'CUSTOMER':
      return ''
    case 'SUPPLIER':
      return 'success'
    case 'LOGISTICS':
      return 'warning'
    default:
      return 'info'
  }
}
