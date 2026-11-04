<template>
  <div class="exam-home">
    <div class="topbar">
      <div class="brand">贵州省义务教育质量监测 · 问卷填答</div>
      <div class="right">
        <span class="identity">{{ identityText }}</span>
        <el-button type="text" class="logout" @click="handleLogout">退出</el-button>
      </div>
    </div>

    <div class="body">
      <el-card v-if="!paper" shadow="never" class="card">
        <div slot="header" class="card-title">答卷信息</div>

        <el-descriptions :column="2" size="medium" :colon="false">
          <el-descriptions-item label="账号">{{ profile.username }}</el-descriptions-item>
          <el-descriptions-item label="姓名">{{ profile.realName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="身份">{{ roleText }}</el-descriptions-item>
          <el-descriptions-item label="问卷">{{ profile.questionnaireName || ('问卷 #' + profile.questionnaireId) }}</el-descriptions-item>
          <el-descriptions-item label="学校">{{ profile.schoolName || '—' }}</el-descriptions-item>
          <el-descriptions-item label="年级">{{ profile.grade || '—' }}</el-descriptions-item>
        </el-descriptions>

        <el-divider />

        <el-alert v-if="loadError" class="load-error" :title="loadError" type="error" :closable="false" show-icon />
        <el-button type="primary" size="medium" class="start" :loading="loading" @click="start">
          {{ loadError ? '重试加载题目' : '开始答题' }}
        </el-button>
        <p class="tip">读取已选问卷的已发布题目。</p>
        <p class="tip">
          <el-button type="text" @click="changeQuestionnaire">换一套问卷</el-button>
        </p>
      </el-card>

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
    </div>
  </div>
</template>

<script>
import { fetchQuestionPaper } from '@/api/exam'
import QuestionList from '@/components/exam/QuestionList.vue'
import QuestionNavigator from '@/components/exam/QuestionNavigator.vue'

export default {
  name: 'ExamHomeView',

  components: { QuestionList, QuestionNavigator },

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
    },

    async handleLogout () {
      // 先问一句：机房公用电脑，点错一下就把自己踢出去，得重输学号姓名
      try {
        await this.$confirm('确定退出登录吗？', '提示', {
          confirmButtonText: '退出',
          cancelButtonText: '取消',
          type: 'warning'
        })
      } catch (e) {
        return // 用户点了取消
      }

      await this.$store.dispatch('logout')
      // replace 而不是 push：退出后按「后退」不该再回到答题页
      this.$router.replace('/login')
    }
  }
}
</script>

<style scoped>
.exam-home {
  min-height: 100vh;
  background: #f5f7fa;
}
.topbar {
  height: 56px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
}
.brand {
  font-size: 15px;
  font-weight: 500;
  color: #303133;
}
.right {
  display: flex;
  align-items: center;
}
.identity {
  font-size: 13px;
  color: #606266;
  margin-right: 12px;
}
.logout {
  color: #909399;
}
.body {
  padding: 24px;
}
.card {
  max-width: 720px;
  margin: 0 auto;
}
.card-title {
  font-weight: 500;
}
.start {
  width: 100%;
}
.tip {
  font-size: 12px;
  color: #909399;
  text-align: center;
  margin-top: 10px;
}
.load-error {
  margin-bottom: 16px;
}
.paper {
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
  top: 16px;
}
@media (max-width: 768px) {
  .body {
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
