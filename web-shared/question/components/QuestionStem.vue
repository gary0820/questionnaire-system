<template>
  <div class="q-stem">
    <span class="q-stem__no">{{ noText }}</span>
    <span class="q-stem__title"><slot>{{ question.title }}</slot></span>
    <span v-if="required" class="q-stem__required" title="必答题">*</span>
  </div>
</template>

<script>
/**
 * 题干：题号 + 题干 + 必答星标
 *
 * 抽出来的原因：6 个题型组件如果各写一遍，星标颜色、题号间距、换行缩进
 * 迟早会出现 3 种版本。收在一处，改一次全对。
 */
export default {
  name: 'QuestionStem',

  props: {
    /** 归一后的题目对象（见 utils/question.js） */
    question: { type: Object, required: true },
    /** 第几题（序号），question.qNo 为空时用它兜底 */
    index: { type: Number, default: 0 },
    /** 是否显示必答星标 */
    showRequired: { type: Boolean, default: true }
  },

  computed: {
    // 有可读题号（A1-1）就优先显示 —— 纸质问卷上印的是这个号，
    // 考生对着纸找题时按序号（第 7 题）对不上。
    noText () {
      if (this.question.qNo) return this.question.qNo + '.'
      return this.index ? this.index + '.' : ''
    },

    required () {
      return this.showRequired && this.question.isRequired === true
    }
  }
}
</script>

<style scoped>
.q-stem {
  display: flex;
  align-items: flex-start;
  line-height: 1.7;
  font-size: 15px;
  color: #303133;
  margin-bottom: 10px;
}

.q-stem__no {
  flex: none;
  min-width: 28px;
  color: #909399;
  font-variant-numeric: tabular-nums;
}

.q-stem__title {
  flex: 1;
  word-break: break-word;
}

.q-stem__required {
  flex: none;
  color: #f56c6c;
  margin-left: 4px;
  font-weight: 600;
}
</style>
