<template>
  <div class="q-single">
    <el-radio-group :value="modelValue" :disabled="disabled" @input="onPick">
      <el-radio
        v-for="opt in question.options"
        :key="opt.key"
        :label="opt.key"
        class="q-option"
      >
        {{ opt.label }}
      </el-radio>
    </el-radio-group>

    <!-- 选了「其他」才出现输入框；输入内容与前缀一起拼成同一个答案值 -->
    <div v-if="otherOption && modelValue === otherOption.key" class="q-other">
      <other-input
        :value="otherTextValue"
        :disabled="disabled"
        @input="onOtherInput"
      />
    </div>
  </div>
</template>

<script>
/**
 * 单选题（q_type = 1）
 *
 * 答案值形态：String，如 "A"（绝不发数组 —— 后端按字符串走 scalar 分支）
 * 选「其他」时："other:用户填的文本"
 */
import { OTHER_PREFIX, otherText, isOtherValue } from '../constants'
import OtherInput from './OtherInput.vue'

export default {
  name: 'SingleChoice',

  components: { OtherInput },

  props: {
    question: { type: Object, required: true },
    value: { type: [String, Number], default: null },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    otherOption () {
      return this.question.options.find(opt => opt.isOther) || null
    },

    /**
     * 交给 el-radio-group 的值。
     * 「其他」的答案是 "other:文本"，但单选框绑的是选项 key，
     * 这里把前缀值翻译回 key，否则选了"其他"界面显示没选中。
     */
    modelValue () {
      if (isOtherValue(this.value)) {
        return this.otherOption ? this.otherOption.key : ''
      }
      return this.value === undefined || this.value === null ? '' : String(this.value)
    },

    otherTextValue () {
      return otherText(this.value)
    }
  },

  methods: {
    onPick (key) {
      if (this.otherOption && key === this.otherOption.key) {
        // 保留已经打过的字：从"其他"来回切换时不该清空
        this.$emit('input', OTHER_PREFIX + this.otherTextValue)
        return
      }
      this.$emit('input', key)
    },

    onOtherInput (text) {
      this.$emit('input', OTHER_PREFIX + text)
    }
  }
}
</script>

<style scoped>
.q-option {
  display: flex;
  align-items: flex-start;
  margin-right: 0;
  margin-bottom: 8px;
  white-space: normal;
}

/* 长选项要能换行：Element 默认 nowrap，长题干会被撑出横向滚动条 */
.q-option ::v-deep .el-radio__label {
  white-space: normal;
  line-height: 1.6;
  padding-left: 6px;
}

.q-single {
  padding-left: 28px;
}

.q-other {
  margin: 2px 0 8px 24px;
}

@media (max-width: 640px) {
  .q-single {
    padding-left: 0;
  }
  .q-option {
    min-height: 34px;
    padding: 4px 0;
  }
  .q-option ::v-deep .el-radio__label {
    font-size: 15px;
  }
  .q-other {
    margin-left: 22px;
  }
}
</style>
