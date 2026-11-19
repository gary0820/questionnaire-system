<template>
  <span v-if="inline" class="multi-input multi-input--inline">
    <!-- 每段的文字和它后面的填空绑成一个不可分割的单元，窄容器里整组换行，
         避免"标签留在上一行、输入框掉到下一行"的错位。 -->
    <template v-for="(seg, index) in segments">
      <span v-if="seg.field" :key="'f' + index" class="multi-input__seg">{{ seg.label }}<field-input :field="seg.field"
        :value="current[seg.field.key]" :disabled="disabled" @input="setValue(seg.field.key, $event)" /></span>
      <span v-else :key="'t' + index">{{ seg.label }}</span>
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
    // 把题干拆成「文字 + 紧随其后的填空」的分段：遇到 {{key}} 就把它和前面累积的文字
    // 合成一段，这样渲染时文字与输入框绑在一起，不会在窄容器里被拆散错位。
    segments () {
      const result = []
      let text = ''
      String(this.question.title || '').split(/(\{\{[A-Za-z0-9_-]+\}\})/g).forEach(part => {
        const match = /^\{\{([A-Za-z0-9_-]+)\}\}$/.exec(part)
        const field = match && this.fields.find(item => item.key === match[1])
        if (field) {
          result.push({ label: text, field })
          text = ''
        } else if (part) {
          text += part
        }
      })
      if (text) result.push({ label: text, field: null })
      return result
    },
    remaining () { return this.fields.filter(field => !this.segments.some(seg => seg.field && seg.field.key === field.key)) }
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
/* 文字与填空绑成一组：inline-flex 保证它们不被换行拆开，窄屏整组另起一行 */
.multi-input__seg { display: inline-flex; align-items: center; flex-wrap: nowrap; margin: 0 8px 8px 0; }
.multi-input__seg .field-input .el-input { width: 140px; }
@media (max-width: 640px) {
  .multi-input { padding-left: 0; }
  .multi-input__seg { margin-right: 0; }
  .multi-input__seg .field-input .el-input { width: 120px; }
}
</style>
