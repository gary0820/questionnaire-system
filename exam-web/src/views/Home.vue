<template>
  <exam-layout class="exam-home" :class="{ 'is-answering': !!paper }"
    :hero-icon="paper ? 'el-icon-edit-outline' : 'el-icon-user-solid'"
    :hero-title="submitted ? '答卷结果' : (paper ? '问卷填答' : '确认答卷信息')"
    :hero-sub="submitted ? '本次填答已结束' : (paper ? '请根据实际情况填写问卷' : '请核对下方信息是否与本人一致，确认无误后开始答题')">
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
        <p>感谢参与！如需填写其他问卷，请返回问卷选择页。</p>
        <el-button type="primary" class="submit-success__return" @click="changeQuestionnaire">返回选择问卷</el-button>
      </el-card>

      <template v-else>
      <el-card shadow="never" class="paper-header">
        <div slot="header" class="paper-heading">{{ paper.questionnaire.name }}</div>
        <el-alert v-if="submitError" :title="submitError" type="error" :closable="false" show-icon />
      </el-card>
      <el-empty v-if="!paper.questions.length" description="该问卷暂无题目，请联系管理员" />
      <div v-else class="paper-content">
        <div class="paper-main">
          <question-list :questions="visibleQuestions" :answers="answers" :errors="errors" @answer="onAnswer" />
          <div v-if="visibleQuestions.length" class="paper-actions">
            <span>请核对答案，确认无误后提交。</span>
            <gradient-button class="paper-actions__submit" :loading="submitting" @click="openSubmit">提交问卷</gradient-button>
          </div>
        </div>
        <aside class="paper-nav">
          <question-navigator :questions="visibleQuestions" :answers="answers" :current-id="currentId" @jump="jumpToQuestion" />
        </aside>
      </div>

      <!-- 手机端答题卡：右下角悬浮球，点开从底部弹出答题卡面板 -->
      <div class="fab-nav">
        <button type="button" class="fab-nav__ball" :aria-label="'打开答题卡，已答 ' + answeredCount + '/' + visibleQuestions.length"
          @click="navPanelVisible = true">
          <i class="el-icon-menu"></i>
          <span v-if="answeredCount" class="fab-nav__badge">{{ answeredCount }}</span>
        </button>
        <transition name="fab-fade">
          <div v-if="navPanelVisible" class="fab-nav__mask" @click="navPanelVisible = false"></div>
        </transition>
        <transition name="fab-slide">
          <div v-if="navPanelVisible" class="fab-nav__sheet">
            <div class="fab-nav__sheet-head">
              <span>答题卡 {{ answeredCount }} / {{ visibleQuestions.length }}</span>
              <button type="button" class="fab-nav__close" aria-label="关闭答题卡" @click="navPanelVisible = false">
                <i class="el-icon-close"></i>
              </button>
            </div>
            <div class="fab-nav__sheet-body">
              <question-navigator :questions="visibleQuestions" :answers="answers" :current-id="currentId"
                always-open @jump="onPanelJump" />
            </div>
          </div>
        </transition>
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
import { clearDraft, evaluateRules, initAnswers, isAnswered, toPayload, validateAll } from '@shared/question'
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
      submitError: '',
      // 手机端答题卡悬浮面板：点悬浮球弹出，点题号/遮罩关闭
      navPanelVisible: false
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

    answeredCount () {
      return this.visibleQuestions.filter(q => isAnswered(q.qType, this.answers[String(q.id)])).length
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

    jumpToQuestion (id) {
      this.currentId = id
      const target = document.getElementById('q-' + id)
      if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' })
    },

    /** 手机悬浮面板里点题号：先关面板，待 DOM 移除遮罩后再滚到目标题 */
    onPanelJump (id) {
      this.navPanelVisible = false
      this.currentId = id
      this.$nextTick(() => {
        const target = document.getElementById('q-' + id)
        if (target) target.scrollIntoView({ behavior: 'smooth', block: 'start' })
      })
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
  word-wrap: break-word;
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
  max-width: 520px;
  box-sizing: border-box;
  margin: 16px auto 32px;
  border-radius: 12px;
  text-align: center;
}
.submit-success ::v-deep .el-card__body {
  padding: 32px 24px;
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
  margin: 0;
  color: #606266;
  line-height: 1.7;
}
.submit-success__return {
  margin-top: 20px;
  min-width: 160px;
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

/* 手机端答题卡悬浮球 + 底部面板：桌面端全部隐藏 */
.fab-nav {
  display: none;
}
.fab-fade-enter-active,
.fab-fade-leave-active {
  transition: opacity 0.2s;
}
.fab-fade-enter,
.fab-fade-leave-to {
  opacity: 0;
}
.fab-slide-enter-active,
.fab-slide-leave-active {
  transition: transform 0.25s ease;
}
.fab-slide-enter,
.fab-slide-leave-to {
  transform: translateY(100%);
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
    /* 手机端不再常驻侧边答题卡，改由右下角悬浮球点开 */
    display: none;
  }
  .fab-nav {
    display: block;
  }
  .fab-nav__ball {
    position: fixed;
    right: 18px;
    bottom: calc(20px + env(safe-area-inset-bottom, 0px));
    z-index: 30;
    width: 54px;
    height: 54px;
    border: none;
    border-radius: 50%;
    background: linear-gradient(135deg, #2f6bff, #1f8fa8);
    color: #fff;
    font-size: 22px;
    box-shadow: 0 6px 18px rgba(47, 107, 255, 0.4);
    cursor: pointer;
    display: flex;
    align-items: center;
    justify-content: center;
  }
  .fab-nav__badge {
    position: absolute;
    top: -2px;
    right: -2px;
    min-width: 20px;
    height: 20px;
    padding: 0 5px;
    box-sizing: border-box;
    border-radius: 10px;
    background: #f56c6c;
    color: #fff;
    font-size: 11px;
    line-height: 20px;
    text-align: center;
  }
  .fab-nav__mask {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.35);
    z-index: 40;
  }
  .fab-nav__sheet {
    position: fixed;
    left: 0;
    right: 0;
    bottom: 0;
    z-index: 41;
    max-height: 72vh;
    overflow-y: auto;
    background: #fff;
    border-radius: 16px 16px 0 0;
    box-shadow: 0 -6px 24px rgba(0, 0, 0, 0.12);
    -webkit-overflow-scrolling: touch;
  }
  .fab-nav__sheet-head {
    position: sticky;
    top: 0;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 14px 16px 10px;
    background: #fff;
    font-size: 14px;
    font-weight: 600;
    color: #303133;
  }
  .fab-nav__close {
    border: none;
    background: transparent;
    color: #909399;
    font-size: 18px;
    padding: 2px 4px;
    cursor: pointer;
  }
  .fab-nav__sheet-body {
    padding: 0 12px calc(16px + env(safe-area-inset-bottom, 0px));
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
    line-height: 1.5;
  }
  .paper-actions {
    padding: 14px;
  }
  .submit-success {
    margin: 20px auto;
  }
  .submit-success ::v-deep .el-card__body {
    padding: 24px 16px;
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
  .paper-actions {
    margin-top: 10px;
    padding: 12px;
  }
  .paper-actions > span {
    font-size: 11px;
  }
}
</style>
