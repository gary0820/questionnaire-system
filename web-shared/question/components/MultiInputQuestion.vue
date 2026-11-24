<template>
  <span v-if="inline" class="multi-input multi-input--inline">
    <!-- 题干按占位符切成两种段：
         · 文字段——普通内联文本，随容器自由换行（长引导语不会顶出屏幕）
         · 填空组——短标签 + FieldInput 包成 inline-block，整组换行不被拆散，
           且 inline-block 宽度不超过父容器，天然不会溢出。 -->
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
    // 把题干按 {{key}} 切成「文字段 + 填空组」：
    // 只有当占位符前的文字正好以该字段的短标签(field.label)结尾时，才把这段短标签
    // 和输入框绑成一组（如"中专以下[输入框]人"）；否则把文字整段独立出来、输入框
    // 单独成组（如题干"…论文有{{papers}}"对不上label"撰写论文"），避免长引导语
    // 被焊进组里造成窄屏溢出。
    segments () {
      const result = []
      let text = ''
      String(this.question.title || '').split(/(\{\{[A-Za-z0-9_-]+\}\})/g).forEach(part => {
        const match = /^\{\{([A-Za-z0-9_-]+)\}\}$/.exec(part)
        const field = match && this.fields.find(item => item.key === match[1])
        if (field) {
          if (field.label && text.endsWith(field.label)) {
            const lead = text.slice(0, text.length - field.label.length)
            if (lead) result.push({ label: lead, field: null })
            result.push({ label: field.label, field })   // 短标签绑组
          } else {
            if (text) result.push({ label: text, field: null }) // 长文字独立
            result.push({ label: '', field })                  // 输入框单独成组
          }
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
/* 填空组用 inline-block：组内(短标签+输入框+单位)不拆行，整组作为整体换行；
   宽度上限是父容器，不会像 nowrap 那样顶出屏幕。 */
.multi-input__seg { display: inline-block; vertical-align: middle; margin: 0 8px 8px 0; }
@media (max-width: 640px) {
  .multi-input { padding-left: 0; }
  .multi-input__seg { margin-right: 0; }
}
</style>
