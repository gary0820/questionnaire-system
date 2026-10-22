<template>
  <div class="question-list">
    <template v-for="block in blocks">
      <section-title
        v-if="block.kind === 'section'"
        :key="block.key"
        :text="block.text"
      />
      <question-renderer
        v-else
        :key="block.key"
        :question="block.q"
        :value="answerOf(block.q)"
        :index="block.index"
        :disabled="disabled"
        :error="errorOf(block.q)"
        @input="onInput(block.q, $event)"
      />
    </template>
  </div>
</template>

<script>
/**
 * 题目列表：按 section 分组 + 顺序编号 + 逐题渲染
 *
 * 组件只做两件事：排版、把每题的 input 转成 answer 事件。
 * 校验、提交、跳转规则都不在这里 —— 它们一次作用于全卷，
 * 塞进列表组件会让"交卷"逻辑散落在渲染层。
 */
import { QuestionRenderer } from '@shared/question'
import SectionTitle from '../base/SectionTitle.vue'

export default {
  name: 'QuestionList',

  components: { QuestionRenderer, SectionTitle },

  props: {
    /** 题目数组（原始 QuestionVO 或已归一的都可以） */
    questions: { type: Array, default: () => [] },
    /** { [questionId]: value } */
    answers: { type: Object, default: () => ({}) },
    /** { [questionId]: '错误提示' } 或 { [questionId]: true } */
    errors: { type: Object, default: () => ({}) },
    disabled: { type: Boolean, default: false }
  },

  computed: {
    /**
     * 把题目数组摊平成"段落标题 + 题目"的线性序列。
     *
     * 用序列而不是"按 section 分组再双层循环"：
     * 段落的显示与否还取决于跳转规则，双重嵌套时很难判断
     * "这个段落的题全被隐藏了，标题该不该显示"。线性序列里天然就没有这个问题。
     */
    blocks () {
      const out = []
      let lastSection = null

      ;(this.questions || []).forEach((q, i) => {
        const section = q.section || ''
        if (section && section !== lastSection) {
          out.push({ kind: 'section', key: 'sec-' + i, text: section })
        }
        lastSection = section
        out.push({
          kind: 'question',
          key: 'q-' + (q.id === undefined || q.id === null ? i : q.id),
          q,
          index: i + 1
        })
      })

      return out
    }
  },

  methods: {
    /**
     * 取值一律用 String(id) 当 key。
     *
     * 后端 id 现在可能是数字（自增）、将来可能是 UUID 字符串；
     * 两种情况下 String() 都是同一个 key，答案表和题目表永远对得上。
     * 这也是团队"id 用 UUID"约定的前端落实点。
     */
    answerOf (q) {
      return this.answers[String(q.id)]
    },

    errorOf (q) {
      return this.errors[String(q.id)] || false
    },

    onInput (q, value) {
      this.$emit('answer', { id: String(q.id), value })
    }
  }
}
</script>

<style scoped>
.question-list {
  background: #fff;
  border-radius: 8px;
  padding: 8px 0 24px;
}
</style>
