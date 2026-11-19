<template>
  <div class="input-field-editor">
    <div class="input-field-editor__row">
      <span class="input-field-editor__key">{{ field.key }}</span>
      <el-input v-if="!hideLabel" :value="field.label" maxlength="120" placeholder="填空名称"
                @input="patch('label', $event)" />
      <el-select :value="field.type" class="input-field-editor__type" @change="changeType">
        <el-option v-if="!numberOnly" label="文本" value="text" />
        <el-option label="整数" value="integer" />
        <el-option label="小数" value="decimal" />
      </el-select>
      <el-input :value="field.unit" class="input-field-editor__unit" maxlength="20" placeholder="单位"
                @input="patch('unit', $event)" />
      <el-checkbox :value="field.required" :disabled="numberOnly" @change="patch('required', $event)">必填</el-checkbox>
      <el-button v-if="removable" icon="el-icon-delete" @click="$emit('remove')" />
    </div>
    <div v-if="field.type !== 'text'" class="input-field-editor__bounds">
      <span>范围</span>
      <el-input :value="field.min" type="number" placeholder="不限最小值" @input="bound('min', $event)" />
      <span>至</span>
      <el-input :value="field.max" type="number" placeholder="不限最大值" @input="bound('max', $event)" />
    </div>
  </div>
</template>

<script>
export default {
  name: 'InputFieldEditor',
  props: {
    field: { type: Object, required: true },
    hideLabel: { type: Boolean, default: false },
    numberOnly: { type: Boolean, default: false },
    removable: { type: Boolean, default: false }
  },
  methods: {
    patch (key, value) { this.$emit('input', { ...this.field, [key]: value }) },
    bound (key, value) { this.patch(key, value === '' || value === null ? null : Number(value)) },
    changeType (type) {
      this.$emit('input', { ...this.field, type, min: type === 'text' ? null : this.field.min, max: type === 'text' ? null : this.field.max })
    }
  }
}
</script>

<style scoped>
.input-field-editor { margin-bottom: 12px; }
.input-field-editor__row, .input-field-editor__bounds { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.input-field-editor__row > .el-input { flex: 1; min-width: 130px; }
.input-field-editor__key { min-width: 34px; color: #909399; }
.input-field-editor__type { width: 105px; }
.input-field-editor__row > .input-field-editor__unit { flex: 0 0 85px; min-width: 85px; }
.input-field-editor__bounds { margin: 6px 0 0 42px; color: #909399; }
.input-field-editor__bounds .el-input { width: 130px; }
/* 手机端：填空字段一行塞 5 个控件会挤成一团，
   让名称输入占满首行，其余控件自然换行到第二行，清晰好点。仅窄屏生效。 */
@media (max-width: 768px) {
  .input-field-editor__row > .el-input:not(.input-field-editor__unit) { flex: 1 1 100%; }
  .input-field-editor__unit { flex: 1 1 70px !important; min-width: 70px !important; }
  .input-field-editor__bounds { margin-left: 0; }
  .input-field-editor__bounds .el-input, .input-field-editor__fixed-value { width: 100%; }
}
</style>
