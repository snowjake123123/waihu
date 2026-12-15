// 根据value取label
export function getLabelByValue(value, obj = {}) {
  let label = ''
  for (const key in obj) {
    const item = obj[key]
    if (item.value === value) {
      label = item.label
      break
    }
  }
  return label
}

/** ****************************审批流操作场景******************************/

// 审批流操作场景枚举
export const processOperationEnumKey = {
  // 单据提交
  SUBMIT: { value: 0, label: '单据提交' },
  // 单据修改
  EDIT: { value: 1, label: '单据修改' },
  // 单据删除
  DELETE: { value: 2, label: '单据删除' },
  // 单据取消
  CANCEL: { value: 3, label: '单据取消' },
  // 跟进记录迁移
  EXCEPTION: { value: 9, label: '跟进记录迁移' },
}

// 根据审批流操作场景value取label
export const getProcessOperationLabel = (value) => {
  const label = getLabelByValue(value, processOperationEnumKey)
  return label
}
