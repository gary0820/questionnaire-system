<template>
  <div class="exam-progress">
    <div class="exam-progress__bar">
      <div class="exam-progress__inner" :style="{ width: percent + '%' }"></div>
    </div>
    <div class="exam-progress__text">
      已答 <b>{{ answered }}</b> / {{ total }}
      <span v-if="total" class="exam-progress__percent">（{{ percent }}%）</span>
    </div>
  </div>
</template>

<script>
/**
 * 答题进度条
 *
 * 为什么不用 el-progress：机房屏幕宽窄差异大，el-progress 的 percentage 文字
 * 在小屏上会跟进度条挤在一起。这里条和文字分开排，且百分比单独弱化显示。
 *
 * 入参 answered 应该由 countAnswered() 算好再传进来 ——
 * 组件内不算，是为了让「进度」「答题卡」「交卷校验」三处口径完全一致。
 */
export default {
  name: 'ExamProgress',

  props: {
    answered: { type: Number, default: 0 },
    total: { type: Number, default: 0 }
  },

  computed: {
    percent () {
      if (!this.total) return 0
      return Math.round((this.answered / this.total) * 100)
    }
  }
}
</script>

<style scoped>
.exam-progress {
  display: flex;
  align-items: center;
  min-width: 0;
}

.exam-progress__bar {
  flex: 1;
  min-width: 80px;
  height: 6px;
  background: #ebeef5;
  border-radius: 3px;
  overflow: hidden;
}

.exam-progress__inner {
  height: 100%;
  background: #409eff;
  border-radius: 3px;
  transition: width 0.25s ease;
}

.exam-progress__text {
  flex: none;
  margin-left: 10px;
  font-size: 13px;
  color: #606266;
  font-variant-numeric: tabular-nums;
}

.exam-progress__text b {
  color: #409eff;
  font-weight: 600;
}

.exam-progress__percent {
  color: #909399;
}
</style>
