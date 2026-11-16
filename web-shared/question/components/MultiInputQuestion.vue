<template>
  <span v-if="inline" class="multi-input multi-input--inline">
    <template v-for="(part, index) in parts">
      <span v-if="!part.field" :key="index">{{ part.text }}</span>
      <field-input v-else :key="index" :field="part.field" :value="current[part.field.key]" :disabled="disabled"
                   @input="setValue(part.field.key, $event)" />
    </template>
    <span v-for="field in remaining" :key="field.key" class="multi-input__row">
      <span>{{ field.label }}：</span><field-input :field="field" :value="current[field.key]" :disabled="disabled"
                                                      @input="setValue(field.key, $event)" />
    </span>
  </span>
  <div v-else class="multi-input">
    <div v-for="field in fields" :key="field.key" class="multi-input__row">
      <span>{{ field.label }}：</span><field-input :field="field" :value="current[field.key]" :disabled="disabled"
                                                      @input="setValue(field.key, $event)" />
    </div>
  </div>
</template>

<script>
import FieldInput from './FieldInput.vue'
export default {
  name: 'MultiInputQuestion',
  components: { FieldInput },
  props: {
    question: { type: Object, required: true },
    value: { type: Object, default: null },
    disabled: { type: Boolean, default: false },
    inline: { type: Boolean, default: false }
  },
  computed: {
    fields () { return (this.question.inputCfg && this.question.inputCfg.fields) || [] },
    current () { return this.value || {} },
    parts () {
      return String(this.question.title || '').split(/(\{\{[A-Za-z0-9_-]+\}\})/g).map(text => {
        const match = /^\{\{([A-Za-z0-9_-]+)\}\}$/.exec(text)
        const field = match && this.fields.find(item => item.key === match[1])
        return field ? { field } : { text }
      })
    },
    remaining () { return this.fields.filter(field => !this.parts.some(part => part.field && part.field.key === field.key)) }
  },
  methods: {
    setValue (key, value) { this.$emit('input', { ...this.current, [key]: value }) }
  }
}
</script>

<style scoped>
.multi-input { padding-left: 28px; }
.multi-input--inline { padding-left: 0; }
.multi-input__row { display: block; margin-bottom: 8px; }
@media (max-width: 640px) { .multi-input { padding-left: 0; } }
</style>
