<template>
  <div class="q-multiple">
    <el-checkbox-group :value="checkedKeys" class="q-group" @input="onCheck">
      <el-checkbox
        v-for="opt in question.options"
        :key="opt.key"
        :label="opt.key"
        :disabled="disabled"
        class="q-option"
      >
        {{ opt.label }}
      </el-checkbox>
    </el-checkbox-group>

    <div v-if="otherOption && isOtherChecked" class="q-other">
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
 * 多选题（q_type = 2）
 *
 * ⚠️ 答案值形态必须是 Array<String>，如 ["A","C"]。
 * 发成字符串 "A,C" 的话，后端统计会把这个整串当成一个选项 ——
 * 不报错，但那一题的分布图会凭空少掉一大类人。这是本系统最危险的一个坑。
 *
 * 数组顺序统一按「选项顺序」重排，不按勾选先后：
 * 同一个人重答一次，只要勾的项一样，两次的 answers JSON 就完全一致，
 * 便于对比、也便于后端做去重。
 */
import { OTHER_PREFIX, otherText, isOtherValue } from '../constants'
import OtherInput from './OtherInput.vue'

export default {
  name: 'MultipleChoice',

  components: { OtherInput },

  props: {
    question: { type: Object, required: true },
    value: { type: Array, default: null },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    otherOption () {
      return this.question.options.find(opt => opt.isOther) || null
    },

    /** 把 ["A","other:北京"] 翻译成选项 key 数组给 el-checkbox-group */
    checkedKeys () {
      const arr = Array.isArray(this.value) ? this.value : []
      return arr
        .map(item => (isOtherValue(item)
          ? (this.otherOption ? this.otherOption.key : '')
          : item))
        .filter(key => key !== '')
    },

    isOtherChecked () {
      return !!this.otherOption && this.checkedKeys.indexOf(this.otherOption.key) > -1
    },

    otherTextValue () {
      const arr = Array.isArray(this.value) ? this.value : []
      const target = arr.find(isOtherValue)
      return target ? otherText(target) : ''
    }
  },

  methods: {
    onCheck (keys) {
      this.$emit('input', this.buildValue(keys))
    },

    onOtherInput (text) {
      if (!this.isOtherChecked) return
      this.$emit('input', this.buildValue(this.checkedKeys, text))
    },

    /**
     * 组装答案数组：按选项顺序遍历，而不是按用户勾选顺序。
     * text 传了就覆盖"其他"的文本，否则沿用当前值。
     */
    buildValue (keys, text) {
      const otherContent = text === undefined ? this.otherTextValue : text
      return this.question.options
        .filter(opt => keys.indexOf(opt.key) > -1)
        .map(opt => (opt.isOther ? OTHER_PREFIX + otherContent : opt.key))
    }
  }
}
</script>

<style scoped>
.q-multiple {
  padding-left: 28px;
}

.q-option {
  display: flex;
  align-items: flex-start;
  margin-right: 0;
  margin-bottom: 8px;
  white-space: normal;
}

.q-option ::v-deep .el-checkbox__label {
  white-space: normal;
  line-height: 1.6;
  padding-left: 6px;
}

.q-other {
  margin: 2px 0 8px 24px;
}

@media (max-width: 640px) {
  .q-multiple {
    padding-left: 0;
  }
  .q-option {
    min-height: 34px;
    padding: 4px 0;
  }
  .q-option ::v-deep .el-checkbox__label {
    font-size: 15px;
  }
  .q-other {
    margin-left: 22px;
  }
}
</style>
