<template>
  <div class="answer-viewer">
    <div class="answer-viewer__head">
      <span class="answer-viewer__stat">
        共 {{ questions.length }} 题，已答 <b>{{ answeredCount }}</b> 题
      </span>
      <slot name="extra"></slot>
    </div>

    <div
      v-for="(q, i) in questions"
      :key="q.id === undefined || q.id === null ? i : q.id"
      class="answer-viewer__item"
    >
      <question-renderer
        :question="q"
        :value="map[String(q.id)]"
        :index="i + 1"
        :disabled="true"
      />
      <div v-if="!isAnswered(q)" class="answer-viewer__missing">未作答</div>
    </div>
  </div>
</template>

<script>
/**
 * 答卷详情（只读回显）
 *
 * 入参 answers 兼容两种形态：
 *   · 数组：[{questionId, value}] —— 也就是 answer.answers 里存的原样
 *   · 对象：{questionId: value}  —— 前端已经转过一次的情况
 * 兼容它是因为统计/查询接口可能直接返回原始 JSON，也可能返回到前端转好的 map，
 * 让这个组件两种都能吃，页面就不用关心上游是怎么加工的。
 *
 * 「未作答」的标记很重要：统计里"没答"和"答了空字符串"是两件事，
 * 只读页必须显式区分，否则复核时会以为考生选了一个空选项。
 */
import { QuestionRenderer, fromPayload, isAnswered } from '@shared/question'

export default {
  name: 'AnswerSheetViewer',

  components: { QuestionRenderer },

  props: {
    questions: { type: Array, default: () => [] },
    /** 答案：数组（后端原样）或对象（已转 map） */
    answers: { type: [Array, Object], default: () => [] }
  },

  computed: {
    map () {
      if (Array.isArray(this.answers)) return fromPayload(this.answers)
      return this.answers || {}
    },

    answeredCount () {
      return this.questions.filter(q => this.isAnswered(q)).length
    }
  },

  methods: {
    isAnswered (q) {
      // 题目可能是后端原始字段（q_type），也可能是归一后的（qType），两种都认
      const type = q.qType !== undefined ? q.qType : q.q_type
      return isAnswered(type, this.map[String(q.id)])
    }
  }
}
</script>

<style scoped>
.answer-viewer {
  background: #fff;
}

.answer-viewer__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 16px;
  background: #f5f7fa;
  border-radius: 6px;
  margin-bottom: 8px;
  font-size: 13px;
  color: #606266;
}

.answer-viewer__stat b {
  color: #409eff;
}

.answer-viewer__item {
  position: relative;
  border-bottom: 1px solid #f5f7fa;
}

.answer-viewer__item:last-child {
  border-bottom: none;
}

.answer-viewer__missing {
  position: absolute;
  top: 14px;
  right: 16px;
  font-size: 12px;
  color: #c0c4cc;
  border: 1px dashed #dcdfe6;
  border-radius: 3px;
  padding: 0 6px;
}
</style>
