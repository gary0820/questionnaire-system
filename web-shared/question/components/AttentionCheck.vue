<template>
  <single-choice
    :question="question"
    :value="value"
    :disabled="disabled"
    @input="$emit('input', $event)"
  />
</template>

<script>
/**
 * 注意力检测题（q_type = 6）
 *
 * 目前**渲染与单选完全一致**，单独成一个组件只为了三件事：
 * 1. 绝不出现在界面上任何"检测题"字样 —— 考生一旦察觉就会认真读题，检测失去意义；
 * 2. 后台题库编辑器里能按题型区分（配置时知道这是检测题）；
 * 3. 将来若要加计时、加埋点（记录本题停留时长），改这里不影响其他题型。
 *
 * 判对错在后端（question.score_type = 'attention'），前端只负责如实采集答案。
 */
import SingleChoice from './SingleChoice.vue'

export default {
  name: 'AttentionCheck',

  components: { SingleChoice },

  props: {
    question: { type: Object, required: true },
    value: { type: [String, Number], default: null },
    disabled: { type: Boolean, default: false }
  }
}
</script>
