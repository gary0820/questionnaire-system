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
      <el-card shadow="never" class="card">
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

        <el-button type="primary" size="medium" class="start" @click="start">
          开始答题
        </el-button>
        <p class="tip">题目渲染与作答逻辑将在下一步接入。</p>
        <p class="tip">
          <el-button type="text" @click="changeQuestionnaire">换一套问卷</el-button>
        </p>
      </el-card>
    </div>
  </div>
</template>

<script>
export default {
  name: 'ExamHomeView',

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
  color: #c0c4cc;
  text-align: center;
  margin-top: 10px;
}
</style>
