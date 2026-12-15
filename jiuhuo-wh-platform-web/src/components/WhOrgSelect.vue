<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    filterable
    clearable
    :style="{ width }"
    @update:model-value="onChange"
  >
    <el-option label="租户级" value="0" />
    <el-option
      v-for="o in options"
      :key="o.orgId"
      :label="o.orgName"
      :value="String(o.orgId)"
    />
  </el-select>
</template>

<script>
import { loadDict, filterOrgs } from '@/utils/wh-dict'

export default {
  name: 'WhOrgSelect',
  props: {
    modelValue: { type: [String, Number], default: '0' },
    /** 限定只显示该租户下的组织，留空显示全部 */
    tenantId: { type: [String, Number], default: '' },
    placeholder: { type: String, default: '选择组织' },
    width: { type: String, default: '220px' }
  },
  computed: {
    options() {
      return filterOrgs(this.tenantId, '')
    }
  },
  watch: {
    tenantId() {
      // 切换租户后，原组织不属于新租户则清空为租户级
      const cur = String(this.modelValue || '0')
      if (cur !== '0' && !this.options.some(o => String(o.orgId) === cur)) {
        this.onChange('0')
      }
    }
  },
  created() {
    loadDict()
  },
  methods: {
    onChange(v) {
      const val = v || '0'
      this.$emit('update:modelValue', val)
      const hit = this.options.find(o => String(o.orgId) === String(val))
      this.$emit('change', val, hit || null)
    }
  }
}
</script>
