<template>
  <div class="multiple-input">
    <div v-for="option in question.options" :key="option.key" class="multiple-input__row">
      <el-checkbox :value="selected.indexOf(option.key) !== -1" :disabled="disabled" @change="toggle(option.key, $event)">
        {{ option.label }}
      </el-checkbox>
      <field-input v-if="selected.indexOf(option.key) !== -1 && fieldFor(option.key)" :field="fieldFor(option.key)"
                   :value="values[option.key]" :disabled="disabled" @input="setValue(option.key, $event)" />
    </div>
  </div>
</template>

<script>
import FieldInput from './FieldInput.vue'
export default {
  name: 'MultipleInputQuestion',
  components: { FieldInput },
  props: {
    question: { type: Object, required: true },
    value: { type: Object, default: null },
    disabled: { type: Boolean, default: false }
  },
  computed: {
    selected () { return (this.value && this.value.selected) || [] },
    values () { return (this.value && this.value.values) || {} },
    fields () { return (this.question.inputCfg && this.question.inputCfg.fields) || [] }
  },
  methods: {
    fieldFor (key) { return this.fields.find(field => field.key === key) },
    toggle (key, checked) {
      const selected = this.question.options.filter(option => option.key === key ? checked : this.selected.indexOf(option.key) !== -1)
        .map(option => option.key)
      const values = { ...this.values }
      if (!checked) delete values[key]
      this.$emit('input', { selected, values })
    },
    setValue (key, value) { this.$emit('input', { selected: this.selected, values: { ...this.values, [key]: value } }) }
  }
}
</script>

<style scoped>
.multiple-input { padding-left: 28px; }
.multiple-input__row { display: block; margin-bottom: 10px; }
.multiple-input__row .field-input { margin-left: 8px; }
.multiple-input__row ::v-deep .el-checkbox__label { white-space: normal; }
@media (max-width: 640px) { .multiple-input { padding-left: 0; } }
</style>
