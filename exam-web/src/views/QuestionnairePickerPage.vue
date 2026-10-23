<template>
  <div class="picker-page">
    <div class="topbar">
      <div class="brand">贵州省义务教育质量监测 · 问卷填答</div>
      <div class="right">
        <span class="identity">{{ identityText }}</span>
        <el-button type="text" class="logout" @click="handleLogout">退出</el-button>
      </div>
    </div>

    <div class="body">
      <el-card shadow="never" class="card">
        <div slot="header" class="card-title">选择本次要填写的问卷</div>

        <!--
          没有可答的问卷：给一句说清楚的话，而不是空白页。
          空白页用户只会以为页面坏了，反复刷新 —— 机房公用电脑最耗时间。
        -->
        <el-empty v-if="!loading && list.length === 0" description="暂无可填写的问卷，请联系所在学校"></el-empty>

        <el-radio-group v-else v-loading="loading" v-model="selectedId" class="list">
          <el-radio v-for="item in list" :key="item.questionnaireId" :label="item.questionnaireId" border class="item">
            <span class="item-title">{{ itemTitle(item) }}</span>
            <span class="item-role">{{ item.roleName }}</span>
          </el-radio>
        </el-radio-group>

        <el-button
          type="primary"
          class="submit"
          :disabled="!selectedId"
          :loading="submitting"
          @click="start"
        >
          开始答题
        </el-button>
      </el-card>
    </div>
  </div>
</template>

<script>
import { fetchMyQuestionnaires } from '@/api/exam'

export default {
  name: 'ExamQuestionnairePicker',

  data () {
    return {
      loading: false,
      submitting: false,
      // 我可答的问卷：[{ roleId, roleCode, roleName, questionnaireId }]
      list: [],
      // 选中的问卷 id。null = 还没选
      //
      // 用 el-radio-group 而不是 el-select：问卷是卡片式的选择，
      // 一个下拉框里挤三四条也看不清每条是什么。
      selectedId: null
    }
  },

  computed: {
    identityText () {
      return this.$store.getters.identityText
    }
  },

  created () {
    this.load()
  },

  methods: {
    async load () {
      this.loading = true
      try {
        this.list = await fetchMyQuestionnaires() || []
        // 只有一个可选项时直接选中：多数身份只挂一套卷，
        // 让用户点一次没有信息量的选择，不如替他省掉。
        if (this.list.length === 1) {
          this.selectedId = this.list[0].questionnaireId
        }
      } catch (e) {
        // 提示语已由 request.js 统一弹出，这里留空即可
      } finally {
        this.loading = false
      }
    },

    /**
     * 问卷的显示名。
     *
     * ⚠️ 目前只有 id，没有名字 —— 问卷名在 survey_question 库（question 服务的地盘），
     * auth 连不到。等 question 服务提供接口后，这里改成用拿到的中文名。
     *
     * 现在的降级是「问卷 #1」而不是留空：留空的话这一行看着像加载失败，
     * 加上 id 至少能让人知道自己要选的是哪一套（跟学校通知里说的对得上）。
     */
    itemTitle (item) {
      return '问卷 #' + item.questionnaireId
    },

    async start () {
      if (!this.selectedId) {
        return
      }
      this.submitting = true
      try {
        // 走 store 的 action 而不是直接调 api：
        // action 里选完会顺带刷新一次 profile，把新的 questionnaireId 拉回来。
        // 不刷的话 store 里 questionnaireId 还是 null，路由守卫会以为没选卷，
        // 点了「开始答题」又被弹回这一页。
        await this.$store.dispatch('selectQuestionnaire', this.selectedId)
        this.$router.replace('/')
      } catch (e) {
        // 提示语已由 request.js 统一弹出
      } finally {
        this.submitting = false
      }
    },

    async handleLogout () {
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
      this.$router.replace('/login')
    }
  }
}
</script>

<style scoped>
.picker-page {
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
.list {
  display: flex;
  flex-direction: column;
  width: 100%;
}
.item {
  width: 100%;
  margin: 0 0 10px 0;
  padding: 12px 15px;
}
.item-title {
  font-size: 14px;
  color: #303133;
}
.item-role {
  font-size: 12px;
  color: #909399;
  margin-left: 10px;
}
.submit {
  width: 100%;
  margin-top: 10px;
}
</style>
