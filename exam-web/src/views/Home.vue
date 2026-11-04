<template>
  <exam-layout hero-icon="el-icon-user-solid" hero-title="确认答卷信息"
    hero-sub="请核对下方信息是否与本人一致，确认无误后开始答题">
    <div class="exam-card">
      <div class="info-grid">
        <div class="info-cell" v-for="cell in cells" :key="cell.label">
          <div class="info-icon"><i :class="cell.icon"></i></div>
          <div class="info-texts">
            <span class="info-label">{{ cell.label }}</span>
            <span class="info-value">{{ cell.value }}</span>
          </div>
        </div>
      </div>

      <gradient-button @click="start">
        <span>开始答题<i class="el-icon-right g-arrow"></i></span>
      </gradient-button>
      <p class="tip">题目渲染与作答逻辑将在下一步接入。</p>
      <p class="change">
        <el-button type="text" class="change-btn" @click="changeQuestionnaire">
          <i class="el-icon-refresh"></i> 换一套问卷
        </el-button>
      </p>
    </div>
  </exam-layout>
</template>

<script>
import ExamLayout from '@/components/ExamLayout.vue'
import GradientButton from '@/components/GradientButton.vue'

export default {
  name: 'ExamHomeView',

  components: { ExamLayout, GradientButton },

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
    start () {
      this.$message.info('题目模块正在开发中，下一步接入')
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
</style>
