/**
 * 题型渲染模块的统一出口
 *
 * 两种用法：
 *   1) 按需引入（推荐，tree-shaking 友好）：
 *        import { QuestionRenderer } from '@shared/question'
 *   2) 全局注册（页面里要用多个组件时省一行 import）：
 *        import QuestionPlugin from '@shared/question'
 *        Vue.use(QuestionPlugin)
 *
 * ⚠️ 本目录（web-shared/）不属于任何一个前端工程，被 exam-web 与 admin-web
 *    通过 @shared 别名共同引用。改动这里会同时影响两个工程 —— 改完两边都要构建一次。
 */

import QuestionRenderer from './components/QuestionRenderer.vue'
import QuestionStem from './components/QuestionStem.vue'
import SingleChoice from './components/SingleChoice.vue'
import MultipleChoice from './components/MultipleChoice.vue'
import ScaleQuestion from './components/ScaleQuestion.vue'
import TextQuestion from './components/TextQuestion.vue'
import MatrixQuestion from './components/MatrixQuestion.vue'
import AttentionCheck from './components/AttentionCheck.vue'
import OtherInput from './components/OtherInput.vue'
import MultiInputQuestion from './components/MultiInputQuestion.vue'
import MultipleInputQuestion from './components/MultipleInputQuestion.vue'
import SingleNumberQuestion from './components/SingleNumberQuestion.vue'

export {
  QuestionRenderer,
  QuestionStem,
  SingleChoice,
  MultipleChoice,
  ScaleQuestion,
  TextQuestion,
  MatrixQuestion,
  AttentionCheck,
  OtherInput,
  MultiInputQuestion,
  MultipleInputQuestion,
  SingleNumberQuestion
}

export * from './constants'
export * from './utils/question'
export * from './utils/answer'
export * from './utils/validate'
export * from './utils/rules'

const components = {
  QuestionRenderer,
  QuestionStem,
  SingleChoice,
  MultipleChoice,
  ScaleQuestion,
  TextQuestion,
  MatrixQuestion,
  AttentionCheck,
  OtherInput,
  MultiInputQuestion,
  MultipleInputQuestion,
  SingleNumberQuestion
}

export default {
  install (Vue) {
    Object.keys(components).forEach(name => {
      Vue.component(name, components[name])
    })
  }
}
