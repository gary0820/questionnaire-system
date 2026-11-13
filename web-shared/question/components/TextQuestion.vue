<template>
  <div class="q-text">
    <el-input
      v-if="!useTextarea"
      :value="valueOrDefault"
      :disabled="disabled"
      :placeholder="placeholder"
      :maxlength="200"
      class="q-text__input"
      @input="onInput"
    />
    <div v-else class="q-text__area">
      <el-input
        :value="valueOrDefault"
        type="textarea"
        :rows="3"
        :disabled="disabled"
        :placeholder="placeholder"
        :maxlength="500"
        show-word-limit
        @input="onInput"
      />
    </div>
  </div>
</template>

<script>
/**
 * 填空题（q_type = 4）
 *
 * 答案值形态：String（提交前统一 trim，见 utils/answer.js 的 normalizeValue）。
 * 输入过程中**不 trim** —— 每敲一个空格就 trim 会让"每天 2 小时"这种答案打不出来。
 *
 * 单行 / 多行是猜的：schema 里没有这个字段。判据是题干里出现
 * "说明/原因/建议/其他"这类要展开写的词，或题干本身很长。
 * 将来题库服务若加了输入类型字段，只改这个 computed。
 */
export default {
  name: 'TextQuestion',

  props: {
    question: { type: Object, required: true },
    value: { type: [String, Number], default: null },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    valueOrDefault () {
      return this.value === undefined || this.value === null ? '' : String(this.value)
    },

    useTextarea () {
      const title = this.question.title || ''
      if (title.length > 60) return true
      return /说明|原因|理由|建议|具体的?做法|其他意见/.test(title)
    },

    placeholder () {
      return this.useTextarea ? '请简要填写' : '请填写'
    }
  },

  methods: {
    onInput (text) {
      this.$emit('input', text)
    }
  }
}
</script>

<style scoped>
.q-text {
  padding-left: 28px;
}

.q-text__input {
  width: 420px;
  max-width: 100%;
}

.q-text__area {
  max-width: 640px;
}

@media (max-width: 640px) {
  .q-text {
    padding-left: 0;
  }
  .q-text__input,
  .q-text__area {
    width: 100%;
    max-width: 100%;
  }
  .q-text ::v-deep .el-input__inner,
  .q-text ::v-deep .el-textarea__inner {
    font-size: 16px;
  }
}
</style>
