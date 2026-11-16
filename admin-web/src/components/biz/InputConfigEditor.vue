<template>
  <div class="input-config-editor">
    <template v-if="qType === 7">
      <div v-for="field in fields" :key="field.key">
        <input-field-editor :field="field" :removable="fields.length > 1" @input="setField" @remove="removeField(field.key)" />
        <div class="input-config-editor__tip">题干中可插入 {{ placeholder(field.key) }}，在文字中显示输入框。</div>
      </div>
      <el-button size="mini" icon="el-icon-plus" @click="addField">添加填空</el-button>
    </template>
    <template v-else-if="qType === 8">
      <div v-for="option in options" :key="option.key" class="input-config-editor__option">
        <el-checkbox :value="!!fieldFor(option.key)" @change="toggleField(option, $event)">
          {{ option.label || ('选项 ' + option.key) }}需要填写
        </el-checkbox>
        <input-field-editor v-if="fieldFor(option.key)" :field="fieldFor(option.key)" hide-label @input="setField" />
      </div>
      <div class="input-config-editor__tip">未勾选“需要填写”的选项仍可单独选择，例如“无课题”。</div>
    </template>
    <template v-else-if="qType === 9">
      <input-field-editor v-if="fields[0]" :field="fields[0]" number-only @input="setField" />
      <div v-for="option in options" :key="option.key" class="input-config-editor__fixed">
        <el-checkbox :value="hasFixed(option.key)" @change="toggleFixed(option.key, $event)">
          {{ option.label || ('选项 ' + option.key) }}时固定数量
        </el-checkbox>
        <el-input v-if="hasFixed(option.key)" :value="fixedValues[option.key]" type="number"
                  class="input-config-editor__fixed-value" @input="setFixed(option.key, $event)" />
      </div>
    </template>
  </div>
</template>

<script>
import InputFieldEditor from './InputFieldEditor.vue'
export default {
  name: 'InputConfigEditor',
  components: { InputFieldEditor },
  props: {
    value: { type: Object, required: true },
    qType: { type: Number, required: true },
    options: { type: Array, default: () => [] }
  },
  computed: {
    fields () { return this.value.fields || [] },
    fixedValues () { return this.value.fixedValues || {} }
  },
  methods: {
    placeholder (key) { return '{' + '{' + key + '}' + '}' },
    fieldFor (key) { return this.fields.find(field => field.key === key) },
    setField (field) { this.$emit('input', { ...this.value, fields: this.fields.map(item => item.key === field.key ? field : item) }) },
    removeField (key) { this.$emit('input', { ...this.value, fields: this.fields.filter(field => field.key !== key) }) },
    addField () {
      let key
      do { key = 'f' + Date.now().toString(36) + Math.random().toString(36).slice(2, 6) } while (this.fieldFor(key))
      this.$emit('input', { ...this.value, fields: this.fields.concat([{ key, label: '', type: 'integer', unit: '', required: true, min: 0, max: null }]) })
    },
    toggleField (option, checked) {
      const fields = this.fields.filter(field => field.key !== option.key)
      if (checked) fields.push({ key: option.key, label: option.label || ('选项 ' + option.key), type: 'integer', unit: '', required: true, min: 0, max: null })
      this.$emit('input', { ...this.value, fields })
    },
    hasFixed (key) { return Object.prototype.hasOwnProperty.call(this.fixedValues, key) },
    toggleFixed (key, checked) {
      const fixedValues = { ...this.fixedValues }
      if (checked) fixedValues[key] = 0
      else delete fixedValues[key]
      this.$emit('input', { ...this.value, fixedValues })
    },
    setFixed (key, value) {
      const fixedValues = { ...this.fixedValues, [key]: value === '' ? null : Number(value) }
      this.$emit('input', { ...this.value, fixedValues })
    }
  }
}
</script>

<style scoped>
.input-config-editor__option, .input-config-editor__fixed { margin-bottom: 10px; }
.input-config-editor__option .input-field-editor { margin-top: 8px; }
.input-config-editor__tip { color: #909399; font-size: 12px; line-height: 1.5; margin-bottom: 8px; }
.input-config-editor__fixed-value { width: 130px; margin-left: 10px; }
</style>
