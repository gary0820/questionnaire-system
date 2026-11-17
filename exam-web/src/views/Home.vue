<template>
  <exam-layout class="exam-home" :class="{ 'is-answering': !!paper }"
    :hero-icon="paper ? 'el-icon-edit-outline' : 'el-icon-user-solid'"
    :hero-title="paper ? '问卷填答' : '确认答卷信息'"
    :hero-sub="paper ? '请根据实际情况填写问卷' : '请核对下方信息是否与本人一致，确认无误后开始答题'">
    <div v-if="!paper" class="exam-card">
      <div class="info-grid">
        <div class="info-cell" v-for="cell in cells" :key="cell.label">
          <div class="info-icon"><i :class="cell.icon"></i></div>
          <div class="info-texts">
            <span class="info-label">{{ cell.label }}</span>
            <span class="info-value" :class="{ 'info-value--questionnaire': cell.label === '问卷' }">{{ cell.value }}</span>
          </div>
        </div>
      </div>

      <el-alert v-if="loadError" class="load-error" :title="loadError" type="error" :closable="false" show-icon />
      <gradient-button :loading="loading" @click="start">
        <span>{{ loadError ? '重试加载题目' : '开始答题' }}<i class="el-icon-right g-arrow"></i></span>
      </gradient-button>
      <p class="tip">读取已选问卷的已发布题目。</p>
      <p class="change">
        <el-button type="text" class="change-btn" @click="changeQuestionnaire">
          <i class="el-icon-refresh"></i> 换一套问卷
        </el-button>
      </p>
    </div>

    <div v-else class="paper">
      <el-card v-if="submitted" shadow="never" class="submit-success">
        <i class="el-icon-success submit-success__icon"></i>
        <h3>问卷提交成功</h3>
        <p>本次答案已受理。你可以再次填写，也可以返回选择其他问卷。</p>
        <div class="submit-success__actions">
          <el-button type="primary" @click="retryAnswering">再次填写</el-button>
          <el-button @click="changeQuestionnaire">返回选择问卷</el-button>
        </div>
      </el-card>

      <template v-else>
      <el-card shadow="never" class="paper-header">
        <div slot="header" class="paper-heading">
          <span class="card-title">{{ paper.questionnaire.name }}</span>
          <el-button type="text" @click="changeQuestionnaire">换一套问卷</el-button>
        </div>
        <p class="paper-summary">
          当前显示 {{ visibleQuestions.length }} 题 · {{ paper.rules.length }} 条跳转规则 · 允许多次提交
        </p>
        <el-alert v-if="submitError" :title="submitError" type="error" :closable="false" show-icon />
      </el-card>
      <el-empty v-if="!paper.questions.length" description="该问卷暂无题目，请联系管理员" />
      <div v-else class="paper-content">
        <div class="paper-main">
          <question-list :questions="visibleQuestions" :answers="answers" :errors="errors" @answer="onAnswer" />
          <div v-if="visibleQuestions.length" class="paper-actions">
            <span>提交后仍可再次填写，答卷管理会保留每次提交记录。</span>
            <gradient-button class="paper-actions__submit" :loading="submitting" @click="openSubmit">提交问卷</gradient-button>
          </div>
        </div>
        <aside class="paper-nav">
          <question-navigator :questions="visibleQuestions" :answers="answers" :current-id="currentId" @jump="jumpToQuestion" />
        </aside>
      </div>
      </template>
    </div>

    <submit-confirm-dialog :visible.sync="submitDialogVisible" :missing="validationErrorList"
      :loading="submitting" @confirm="confirmSubmit" />
  </exam-layout>
</template>

<script>
import { fetchQuestionPaper, submitAnswers } from '@/api/exam'
import QuestionList from '@/components/exam/QuestionList.vue'
import QuestionNavigator from '@/components/exam/QuestionNavigator.vue'
import SubmitConfirmDialog from '@/components/exam/SubmitConfirmDialog.vue'
import ExamLayout from '@/components/ExamLayout.vue'
import GradientButton from '@/components/GradientButton.vue'
import { clearDraft, evaluateRules, initAnswers, toPayload, validateAll } from '@shared/question'
import { clearSubmissionIntent, getOrCreateSubmissionId } from '@/utils/submission'
import { displayErrorMessage } from '@shared/errorMessages.mjs'

export default {
  name: 'ExamHomeView',

  components: { ExamLayout, GradientButton, QuestionList, QuestionNavigator, SubmitConfirmDialog },

  data () {
    return {
      loading: false,
      loadError: '',
      paper: null,
      answers: {},
      ruleState: { states: {}, questions: [] },
      currentId: null,
      errors: {},
      validationErrors: [],
      submitDialogVisible: false,
      submitting: false,
      submitted: false,
      submitError: ''
    }
  },

  computed: {
    // 守卫已经保证进来的人一定登录过，但组件兜一层 ——
    // 万一路由配置将来被改、或这个组件被复用到别处，不至于直接 TypeError 白屏。
    profile () {
      return this.$store.state.profile || {}
    },

    identityText () {
      return this.$store.getters.identityText
    },

    roleText () {
      return this.$store.getters.roleText
    },

    visibleQuestions () {
      return this.ruleState.questions || []
    },

    validationErrorList () {
      return this.validationErrors
    },

    /**
     * 六格信息按固定顺序展示；值缺失统一显示「—」，
     * 和后端的降级口径一致：宁可显示占位符，也不留空白格子。
     */
    cells () {
      const p = this.profile
      return [
        { label: '账号', icon: 'el-icon-postcard', value: p.username },
        { label: '姓名', icon: 'el-icon-user', value: p.realName || '—' },
        { label: '身份', icon: 'el-icon-s-check', value: this.roleText },
        { label: '问卷', icon: 'el-icon-document', value: p.questionnaireName || (p.questionnaireId ? '问卷 #' + p.questionnaireId : '—') },
        { label: '学校', icon: 'el-icon-school', value: p.schoolName || '—' },
        { label: '年级', icon: 'el-icon-collection-tag', value: p.grade || '—' }
      ]
    }
  },

  methods: {
    async start () {
      if (this.loading || this.paper) return
      const questionnaireId = this.profile.questionnaireId
      if (!questionnaireId) {
        this.$router.replace('/questionnaires')
        return
      }

      this.loading = true
      this.loadError = ''
      try {
        const paper = await fetchQuestionPaper(questionnaireId)
        if (!paper || !paper.questionnaire || String(paper.questionnaire.id) !== String(questionnaireId) ||
            !Array.isArray(paper.questions) || !Array.isArray(paper.rules)) {
          throw new Error('题目数据格式异常，请重试或联系管理员')
        }
        this.paper = paper
        this.answers = initAnswers(paper.questions)
        this.ruleState = { states: {}, questions: paper.questions }
        this.currentId = null
        this.errors = {}
        this.validationErrors = []
        this.submitted = false
        this.submitError = ''
        this.recalculateRules()
      } catch (e) {
        this.loadError = displayErrorMessage(e, '加载题目失败，请重试')
      } finally {
        this.loading = false
      }
    },

    onAnswer ({ id, value }) {
      this.answers = { ...this.answers, [id]: value }
      this.currentId = id
      this.errors = {}
      this.validationErrors = []
      this.recalculateRules()
    },

    recalculateRules () {
      if (!this.paper) return
      const evaluation = evaluateRules(this.paper.questions, this.paper.rules, this.answers)
      this.answers = evaluation.answers
      this.ruleState = evaluation
      const currentVisible = evaluation.questions.some(q => String(q.id) === String(this.currentId))
      if (this.currentId && !currentVisible) this.currentId = null
    },

    validate () {
      this.recalculateRules()
      const result = validateAll(this.visibleQuestions, this.answers)
      this.errors = {}
      result.errors.forEach(error => {
        this.$set(this.errors, String(error.id), error.msg)
      })
      this.validationErrors = result.errors
      return result
    },

    openSubmit () {
      if (this.submitting) return
      const result = this.validate()
      this.submitDialogVisible = true
      if (!result.ok) {
        const first = result.errors[0]
        if (first) this.jumpToQuestion(String(first.id))
      }
    },

    async confirmSubmit () {
      if (this.submitting) return
      const result = this.validate()
      if (!result.ok) return
      this.submitting = true
      this.submitError = ''
      const payload = toPayload(this.visibleQuestions, this.answers)
      const questionnaireId = this.paper.questionnaire.id
      const submissionId = getOrCreateSubmissionId(this.profile.userId, questionnaireId, payload)
      try {
        await submitAnswers(payload, submissionId)
        this.submitDialogVisible = false
        this.submitted = true
        clearDraft(questionnaireId)
        clearSubmissionIntent(this.profile.userId, questionnaireId)
      } catch (error) {
        this.submitError = displayErrorMessage(error, '交卷失败，请稍后重试')
      } finally {
        this.submitting = false
      }
    },

    retryAnswering () {
      this.submitted = false
      this.answers = initAnswers(this.paper.questions)
      this.ruleState = { states: {}, questions: this.paper.questions }
      this.errors = {}
      this.validationErrors = []
      this.currentId = null
      this.submitError = ''
      this.recalculateRules()
    },

    jumpToQuestion (id) {
      this.currentId = id
      const target = document.getElementById('q-' + id)
      if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' })
    },

    /**
     * 换一套问卷 —— 回到「选择问卷」页。
     *
     * 一个角色可以挂多套卷，学生可能这次答语文下次答数学。
     * 重新选一次即可，服务端会把会话里的 questionnaireId 换掉。
     */
    changeQuestionnaire () {
      this.$router.push('/questionnaires')
    }
  }
}
</script>

<style scoped>
.exam-home.is-answering ::v-deep .body {
  max-width: 1100px;
  justify-content: flex-start;
  padding-bottom: 24px;
}
.info-grid {
  font-size: 0;
  margin: 0 -6px 8px;
}
.info-cell {
  display: inline-flex;
  align-items: center;
  width: calc(50% - 12px);
  margin: 0 6px 12px;
  vertical-align: top;
  box-sizing: border-box;
  font-size: 14px;
  background: #f7f9fd;
  border: 1px solid #edf1f8;
  border-radius: 12px;
  padding: 12px 14px;
  transition: all 0.2s ease;
}
.info-cell:hover {
  border-color: rgba(47, 107, 255, 0.35);
  background: #fff;
  box-shadow: 0 6px 16px rgba(47, 107, 255, 0.10);
}
.info-icon {
  flex: 0 0 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, rgba(47, 107, 255, 0.10), rgba(54, 207, 201, 0.12));
  color: #2f6bff;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-right: 12px;
}
.info-texts {
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.info-label {
  font-size: 12px;
  color: #8a97ad;
}
.info-value {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  margin-top: 2px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.info-value--questionnaire {
  white-space: normal;
  word-wrap: break-word;
}
.tip {
  font-size: 12px;
  color: #a5b0c2;
  text-align: center;
  margin: 12px 0 0;
}
.change {
  text-align: center;
  margin: 4px 0 0;
}
.change-btn {
  color: #2f6bff;
  font-size: 13px;
}
.change-btn i {
  margin-right: 4px;
}
.load-error {
  margin-bottom: 16px;
}
.paper {
  width: 100%;
  max-width: 1100px;
  margin: 0 auto;
}
.paper-header {
  margin-bottom: 16px;
}
.paper-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.paper-heading > span {
  flex: 1;
  min-width: 0;
}
.paper-heading ::v-deep .el-button {
  margin-left: 16px;
}
.paper-summary {
  margin: 0 0 16px;
  color: #606266;
  font-size: 13px;
}
.paper-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin-top: 16px;
  padding: 16px;
  background: #fff;
  border-radius: 8px;
}
.paper-actions > span {
  flex: 1;
  min-width: 0;
  margin-right: 16px;
  color: #909399;
  font-size: 12px;
  line-height: 1.6;
}
.paper-actions__submit {
  flex: 0 0 220px;
  width: 220px;
}
.submit-success {
  width: 100%;
  max-width: 680px;
  margin: 48px auto;
  text-align: center;
}
.submit-success__icon {
  color: #67c23a;
  font-size: 52px;
}
.submit-success h3 {
  margin: 14px 0 8px;
  color: #303133;
}
.submit-success p {
  color: #606266;
  line-height: 1.7;
}
.submit-success__actions {
  margin-top: 20px;
  display: flex;
  justify-content: center;
}
.submit-success__actions ::v-deep .el-button {
  margin: 0 6px;
}
.paper-content {
  display: flex;
  align-items: flex-start;
}
.paper-main {
  flex: 1;
  min-width: 0;
}
.paper-main > .question-list {
  padding-right: 16px;
  box-sizing: border-box;
}
.paper-nav {
  width: 220px;
  flex-shrink: 0;
  position: sticky;
  top: 76px;
}
@media (max-width: 768px) {
  .exam-home.is-answering ::v-deep .body {
    padding: 12px;
  }
  .exam-home.is-answering ::v-deep .hero {
    margin-bottom: 12px;
  }
  .exam-home.is-answering ::v-deep .hero-icon,
  .exam-home.is-answering ::v-deep .hero-sub {
    display: none;
  }
  .exam-home.is-answering ::v-deep .hero-title {
    font-size: 19px;
  }
  .paper-content {
    flex-direction: column-reverse;
  }
  .paper-nav,
  .paper-main {
    width: 100%;
  }
  .paper-main {
    flex: 0 0 auto;
  }
  .paper-main > .question-list {
    padding-right: 0;
  }
  .paper-nav {
    position: static;
  }
  .paper-actions {
    align-items: stretch;
    flex-direction: column;
  }
  .paper-actions > span {
    margin: 0 0 12px;
  }
  .paper-actions__submit {
    flex: 0 0 auto;
    width: 100%;
  }
  .paper-header ::v-deep .el-card__header {
    padding: 12px 14px;
  }
  .paper-header ::v-deep .el-card__body {
    padding: 14px;
  }
  .paper-heading {
    align-items: flex-start;
  }
  .paper-heading > span {
    line-height: 1.5;
  }
  .paper-heading ::v-deep .el-button {
    flex: none;
    margin-left: 8px;
    padding: 0;
    white-space: nowrap;
  }
  .paper-summary {
    margin-bottom: 12px;
    line-height: 1.6;
  }
  .paper-actions {
    padding: 14px;
  }
  .submit-success {
    margin: 20px auto;
  }
  .submit-success__actions {
    flex-direction: column;
  }
  .submit-success__actions ::v-deep .el-button {
    margin: 6px 0;
  }
}
@media (max-width: 600px) {
  .info-cell {
    width: calc(100% - 12px);
  }
}

@media (max-width: 480px) {
  .exam-home.is-answering ::v-deep .body {
    padding: 8px;
  }
  .paper-header {
    margin-bottom: 10px;
  }
  .paper-header ::v-deep .el-card__header {
    padding: 10px 12px;
  }
  .paper-header ::v-deep .el-card__body {
    padding: 12px;
  }
  .paper-heading {
    flex-direction: column;
  }
  .paper-heading ::v-deep .el-button {
    align-self: flex-start;
    margin: 6px 0 0;
  }
  .paper-summary {
    font-size: 12px;
  }
  .paper-actions {
    margin-top: 10px;
    padding: 12px;
  }
  .paper-actions > span {
    font-size: 11px;
  }
}
</style>
