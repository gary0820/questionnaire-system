<template>
  <div class="single-number">
    <el-radio-group :value="selected" :disabled="disabled" @input="pick">
      <el-radio v-for="option in question.options" :key="option.key" :label="option.key">{{ option.label }}</el-radio>
    </el-radio-group>
    <div v-if="selected && field" class="single-number__field">
      <span>{{ field.label }}：</span><field-input :field="field" :value="value && value.quantity"
                                                :disabled="disabled || hasFixed" @input="setQuantity" />
    </div>
  </div>
</template>

<script>
import FieldInput from './FieldInput.vue'
export default {
  name: 'SingleNumberQuestion',
  components: { FieldInput },
  props: {
    question: { type: Object, required: true },
    value: { type: Object, default: null },
    disabled: { type: Boolean, default: false }
  },
  computed: {
    selected () { return (this.value && this.value.selected) || '' },
    field () { return this.question.inputCfg && this.question.inputCfg.fields && this.question.inputCfg.fields[0] },
    fixed () { return (this.question.inputCfg && this.question.inputCfg.fixedValues) || {} },
    hasFixed () { return Object.prototype.hasOwnProperty.call(this.fixed, this.selected) }
  },
  methods: {
    pick (key) {
      const quantity = Object.prototype.hasOwnProperty.call(this.fixed, key) ? this.fixed[key] : ''
      this.$emit('input', { selected: key, quantity })
    },
    setQuantity (quantity) { this.$emit('input', { selected: this.selected, quantity }) }
  }
}
</script>

<style scoped>
.single-number { padding-left: 28px; }
.single-number__field { display: block; margin-top: 10px; }
@media (max-width: 640px) { .single-number { padding-left: 0; } }
</style>
