<template>
  <span class="field-input">
    <el-input :value="displayValue" :disabled="disabled" :maxlength="field.type === 'text' ? 500 : 32"
              :aria-label="field.label" :placeholder="field.type === 'text' ? '请填写' : '请输入数字'"
              :inputmode="field.type === 'integer' ? 'numeric' : field.type === 'decimal' ? 'decimal' : 'text'"
              size="small" @input="$emit('input', $event)" />
    <span v-if="field.unit" class="field-input__unit">{{ field.unit }}</span>
  </span>
</template>

<script>
export default {
  name: 'FieldInput',
  props: {
    field: { type: Object, required: true },
    value: { type: [String, Number], default: null },
    disabled: { type: Boolean, default: false }
  },
  computed: {
    displayValue () { return this.value === null || this.value === undefined ? '' : String(this.value) }
  }
}
</script>

<style scoped>
.field-input { display: inline-block; max-width: 100%; vertical-align: middle; }
.field-input .el-input { display: inline-block; width: 150px; max-width: 100%; vertical-align: middle; }
.field-input__unit { margin-left: 6px; white-space: nowrap; }
</style>
