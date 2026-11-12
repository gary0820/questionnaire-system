<template>
  <div class="navigator">
    <div class="navigator__head">
      答题卡
      <span class="navigator__count">{{ answeredCount }} / {{ questions.length }}</span>
    </div>

    <div class="navigator__grid">
      <button
        v-for="(q, i) in questions"
        :key="q.id === undefined || q.id === null ? i : q.id"
        type="button"
        class="nav-item"
        :class="itemClass(q)"
        :title="'第 ' + (i + 1) + ' 题' + (q.qNo ? '（' + q.qNo + '）' : '')"
        @click="$emit('jump', String(q.id))"
      >
        {{ labelOf(q, i) }}
      </button>
    </div>

    <div class="navigator__legend">
      <span><i class="dot dot--answered"></i>已答</span>
      <span><i class="dot dot--todo"></i>未答</span>
      <span><i class="dot dot--current"></i>当前</span>
    </div>
  </div>
</template>

<script>
/**
 * 答题卡（题号导航）
 *
 * 只接收「当前可见的题目」：被跳转规则隐藏的题不应出现在这里，
 * 否则考生点进一个根本不显示的题，会以为系统坏了。
 * 过滤动作在页面做（页面才算得出规则结果），组件不猜。
 *
 * 判定"已答"统一走 isAnswered —— 与交卷前的未答清单同一个函数，
 * 避免出现"答题卡全绿、交卷却说有 3 题没答"。
 */
import { isAnswered } from '@shared/question'

export default {
  name: 'QuestionNavigator',

  props: {
    questions: { type: Array, default: () => [] },
    answers: { type: Object, default: () => ({}) },
    /** 当前题 id（String）；为 null 表示不在任何题上 */
    currentId: { type: String, default: null }
  },

  computed: {
    answeredCount () {
      return this.questions.filter(q => isAnswered(q.qType, this.answers[String(q.id)])).length
    }
  },

  methods: {
    labelOf (q, i) {
      return q.qNo || i + 1
    },

    itemClass (q) {
      return {
        'is-answered': isAnswered(q.qType, this.answers[String(q.id)]),
        'is-current': this.currentId === String(q.id)
      }
    }
  }
}
</script>

<style scoped>
.navigator {
  background: #fff;
  border-radius: 8px;
  padding: 14px 12px;
}

.navigator__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 10px;
}

.navigator__count {
  font-weight: 400;
  color: #909399;
  font-variant-numeric: tabular-nums;
}

.navigator__grid {
  font-size: 0;
  margin: 0 -3px;
}

.nav-item {
  display: inline-block;
  vertical-align: top;
  width: calc(20% - 6px);
  margin: 0 3px 6px;
  box-sizing: border-box;
  height: 30px;
  min-width: 0;
  padding: 0 2px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
  background: #fff;
  color: #606266;
  font-size: 12px;
  cursor: pointer;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: all 0.15s;
  font-variant-numeric: tabular-nums;
}

.nav-item:hover {
  border-color: #409eff;
  color: #409eff;
}

.nav-item.is-answered {
  background: #409eff;
  border-color: #409eff;
  color: #fff;
}

.nav-item.is-current {
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.35);
}

.navigator__legend {
  display: block;
  margin-top: 12px;
  font-size: 12px;
  color: #909399;
}

.navigator__legend > span {
  display: inline-block;
  margin: 0 12px 4px 0;
}

.dot {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 2px;
  margin-right: 4px;
  vertical-align: middle;
}

.dot--answered {
  background: #409eff;
}

.dot--todo {
  background: #fff;
  border: 1px solid #dcdfe6;
}

.dot--current {
  background: #fff;
  border: 1px solid #409eff;
  box-shadow: 0 0 0 2px rgba(64, 158, 255, 0.3);
}
</style>
