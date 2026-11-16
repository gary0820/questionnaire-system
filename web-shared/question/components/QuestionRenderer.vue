<template>
  <div
    :id="anchorId"
    class="question-renderer"
    :class="{ 'is-error': !!error, 'is-disabled': disabled }"
  >
    <question-stem v-if="showStem" :question="model" :index="index">
      <multi-input-question v-if="inlineFields" :question="model" :value="value" :disabled="disabled" inline
                            @input="onInput" />
      <template v-else>{{ model.title }}</template>
    </question-stem>

    <component
      :is="componentName"
      v-if="!inlineFields || !showStem"
      :question="model"
      :value="value"
      :disabled="disabled"
      @input="onInput"
    />

    <p v-if="errorText" class="qr-error">{{ errorText }}</p>
  </div>
</template>

<script>
/**
 * 题型分发器 —— 整个前端唯一"认识 q_type"的地方
 *
 * 三端复用同一个渲染器：
 *   · 答卷端：可作答
 *   · 后台题库：预览（disabled + showStem 可关）
 *   · 后台答卷详情：只读回显（disabled）
 * 这样"后台看到的效果"和"考生看到的效果"永远一致，不会出现预览好好的、考生那边错位。
 *
 * 分发靠 Q_TYPE_COMPONENT 映射表，不写 v-if 长链 ——
 * 加题型只改表，不改模板。
 */
import QuestionStem from './QuestionStem.vue'
import SingleChoice from './SingleChoice.vue'
import MultipleChoice from './MultipleChoice.vue'
import ScaleQuestion from './ScaleQuestion.vue'
import TextQuestion from './TextQuestion.vue'
import MatrixQuestion from './MatrixQuestion.vue'
import AttentionCheck from './AttentionCheck.vue'
import MultiInputQuestion from './MultiInputQuestion.vue'
import MultipleInputQuestion from './MultipleInputQuestion.vue'
import SingleNumberQuestion from './SingleNumberQuestion.vue'
import { Q_TYPE_COMPONENT, FALLBACK_COMPONENT } from '../constants'
import { normalizeQuestion } from '../utils/question'

export default {
  name: 'QuestionRenderer',

  components: {
    QuestionStem,
    SingleChoice,
    MultipleChoice,
    ScaleQuestion,
    TextQuestion,
    MatrixQuestion,
    AttentionCheck,
    MultiInputQuestion,
    MultipleInputQuestion,
    SingleNumberQuestion
  },

  props: {
    /** 原始 QuestionVO（内部会归一，调用方不用预处理） */
    question: { type: Object, required: true },
    /** 当前答案，形态随题型变化；未答传 null / undefined */
    value: { type: [String, Number, Array, Object], default: null },
    /** 第几题（用于序号显示，question.qNo 为空时生效） */
    index: { type: Number, default: 0 },
    /** 只读：后台预览 / 答卷详情 */
    disabled: { type: Boolean, default: false },
    /** 是否渲染题干；后台只想要控件时传 false */
    showStem: { type: Boolean, default: true },
    /** 校验失败：true 只染红框，字符串则额外显示这段提示 */
    error: { type: [Boolean, String], default: false }
  },

  computed: {
    model () {
      return normalizeQuestion(this.question) || { options: [], matrix: { rows: [], cols: [] }, title: '' }
    },

    componentName () {
      return Q_TYPE_COMPONENT[this.model.qType] || FALLBACK_COMPONENT
    },

    inlineFields () {
      return this.model.qType === 7 && /\{\{[A-Za-z0-9_-]+\}\}/.test(this.model.title)
    },

    errorText () {
      return typeof this.error === 'string' ? this.error : ''
    },

    /**
     * 锚点 id：答题卡的「点题号跳转」靠它 scrollIntoView。
     * 放在组件根节点上，页面不用再包一层 div 就能定位到具体题目。
     */
    anchorId () {
      return this.model.id ? 'q-' + this.model.id : undefined
    }
  },

  created () {
    // 未知题型静默降级为填空，但要在控制台留痕 ——
    // 否则题库里配错一个 q_type，前端表现是"这题只能填字"，
    // 排查时完全想不到是题型值的问题。
    if (!Q_TYPE_COMPONENT[this.model.qType]) {
      console.warn('[QuestionRenderer] 未知题型 q_type =', this.question && this.question.qType,
        '，已降级为填空题。题目：', this.question && this.question.title)
    }
  },

  methods: {
    onInput (value) {
      this.$emit('input', value)
    }
  }
}
</script>

<style scoped>
.question-renderer {
  padding: 14px 16px;
  border-radius: 6px;
  transition: background-color 0.2s;
  scroll-margin-top: 76px;
}

/* 校验失败：左侧红条 + 浅红底，比只把字变红更容易在长表单里被看到 */
.question-renderer.is-error {
  background: #fef0f0;
  box-shadow: inset 3px 0 0 #f56c6c;
}

.question-renderer.is-disabled {
  background: #fafafa;
}

.qr-error {
  margin: 6px 0 0 28px;
  font-size: 12px;
  color: #f56c6c;
  line-height: 1.6;
}

@media (max-width: 640px) {
  .question-renderer {
    padding: 13px 9px;
    scroll-margin-top: 68px;
  }
  .qr-error {
    margin-left: 0;
  }
}
</style>
