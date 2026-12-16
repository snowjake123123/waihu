<template>
  <el-select
    :model-value="modelValue"
    :placeholder="placeholder"
    filterable
    clearable
    :style="{ width }"
    @update:model-value="onChange"
  >
    <el-option
      v-for="t in options"
      :key="t.tenantId"
      :label="t.tenantName"
      :value="String(t.tenantId)"
    />
  </el-select>
</template>

<script>
import { loadDict, filterTenants } from '@/utils/wh-dict'

export default {
  name: 'WhTenantSelect',
  props: {
    modelValue: { type: [String, Number], default: '' },
    placeholder: { type: String, default: '选择租户' },
    width: { type: String, default: '220px' }
  },
  computed: {
    options() {
      return filterTenants('')
    }
  },
  created() {
    loadDict()
  },
  methods: {
    onChange(v) {
      this.$emit('update:modelValue', v || '')
      this.$emit('change', v || '')
    }
  }
}
</script>
