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
            <span class="info-value">{{ cell.value }}</span>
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
      <el-card shadow="never" class="paper-header">
        <div slot="header" class="paper-heading">
          <span class="card-title">{{ paper.questionnaire.name }}</span>
          <el-button type="text" @click="changeQuestionnaire">换一套问卷</el-button>
        </div>
        <p class="paper-summary">
          共 {{ paper.questions.length }} 题 · {{ paper.rules.length }} 条规则 ·
          {{ paper.questionnaire.allowMultiple ? '允许多次提交' : '仅允许提交一次' }}
        </p>
        <el-alert title="当前仅接入取题与展示：可试填，答案仅保存在当前页面，刷新或离开后丢失；暂不执行跳转规则，也不提交答案。"
                  type="warning" :closable="false" show-icon />
      </el-card>
      <el-empty v-if="!paper.questions.length" description="该问卷暂无题目，请联系管理员" />
      <div v-else class="paper-content">
        <question-list :questions="paper.questions" :answers="answers" @answer="onAnswer" />
        <aside class="paper-nav">
          <question-navigator :questions="paper.questions" :answers="answers" :current-id="currentId" @jump="jumpToQuestion" />
        </aside>
      </div>
    </div>
  </exam-layout>
</template>

<script>
import { fetchQuestionPaper } from '@/api/exam'
import QuestionList from '@/components/exam/QuestionList.vue'
import QuestionNavigator from '@/components/exam/QuestionNavigator.vue'
import ExamLayout from '@/components/ExamLayout.vue'
import GradientButton from '@/components/GradientButton.vue'

export default {
  name: 'ExamHomeView',

  components: { ExamLayout, GradientButton, QuestionList, QuestionNavigator },

  data () {
    return {
      loading: false,
      loadError: '',
      paper: null,
      answers: {},
      currentId: null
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
        this.answers = {}
        this.currentId = null
      } catch (e) {
        this.loadError = e.message || '加载题目失败，请重试'
      } finally {
        this.loading = false
      }
    },

    onAnswer ({ id, value }) {
      this.$set(this.answers, id, value)
      this.currentId = id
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
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-bottom: 20px;
}
.info-cell {
  display: flex;
  align-items: center;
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
  gap: 16px;
}
.paper-summary {
  margin: 0 0 16px;
  color: #606266;
  font-size: 13px;
}
.paper-content {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}
.paper-content > .question-list {
  flex: 1;
  min-width: 0;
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
  .paper-content {
    flex-direction: column-reverse;
  }
  .paper-nav,
  .paper-content > .question-list {
    width: 100%;
  }
  .paper-nav {
    position: static;
  }
}
</style>
