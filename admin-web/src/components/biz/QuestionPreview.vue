<template>
  <div class="preview">
    <div class="preview__bar">
      <span class="preview__label">题目预览</span>
      <span class="preview__tip">可直接点选，只影响本预览，不动题库</span>
      <el-button type="text" size="mini" @click="reset">重置</el-button>
    </div>

    <div class="preview__body">
      <question-renderer
        :question="question"
        :value="answer"
        :show-stem="showStem"
        @input="answer = $event"
      />
    </div>

    <div class="preview__json">
      <span class="preview__json-label">答案值</span>
      <code>{{ answerText }}</code>
    </div>
  </div>
</template>

<script>
/**
 * 题目预览 —— 后台"所见即考生所见"的实现
 *
 * 直接复用 @shared 的 QuestionRenderer，**不另写一套渲染**：
 * 另写一套的结果是后台看着好好的、考生端选项错位，
 * 而这种问题只有在真实答题时才暴露。
 *
 * 而且是**可交互**的，不只是静态截图：
 * 配置完选项后点两下就知道 key 对不对、多选题是不是真能多选、
 * 「其他」的输入框会不会把选项弹开。
 *
 * 底部显示的"答案值"就是最终会写进 answer.answers 的形态，
 * 配错题型（比如多选配成了数组但 key 重复）在这里能一眼看出来。
 */
import { QuestionRenderer } from '@shared/question'

export default {
  name: 'QuestionPreview',

  components: { QuestionRenderer },

  props: {
    question: { type: Object, required: true },
    showStem: { type: Boolean, default: true }
  },

  data () {
    return {
      answer: null
    }
  },

  computed: {
    answerText () {
      if (this.answer === null || this.answer === undefined) return '（未作答）'
      return JSON.stringify(this.answer)
    }
  },

  watch: {
    // 切换编辑的题目时清掉上一次的作答，否则会出现
    // "预览第 2 题时输入框里还留着第 1 题的答案"
    question () {
      this.answer = null
    }
  },

  methods: {
    reset () {
      this.answer = null
    }
  }
}
</script>

<style scoped>
.preview {
  border: 1px dashed #dcdfe6;
  border-radius: 6px;
  background: #fcfcfd;
}

.preview__bar {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 14px;
  border-bottom: 1px dashed #ebeef5;
}

.preview__label {
  font-size: 13px;
  font-weight: 600;
  color: #606266;
}

.preview__tip {
  flex: 1;
  font-size: 12px;
  color: #c0c4cc;
}

.preview__body {
  padding: 6px 0;
}

.preview__json {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 8px 14px 10px;
  font-size: 12px;
}

.preview__json-label {
  flex: none;
  color: #909399;
}

.preview__json code {
  color: #2c5f9e;
  background: #f2f6fc;
  padding: 2px 6px;
  border-radius: 3px;
  word-break: break-all;
  font-family: Consolas, Monaco, monospace;
}
</style>
