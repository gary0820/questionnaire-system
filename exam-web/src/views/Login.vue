<template>
  <div class="login-page">
    <el-card class="login-card" shadow="never">
      <div class="title">贵州省义务教育质量监测</div>
      <div class="subtitle">问卷填答</div>

      <!-- 登录只管账号密码；问卷在登录后的「选择问卷」页选 -->
      <el-form ref="form" :model="form" :rules="rules" @submit.native.prevent="submit">
        <!-- 2026-10-20 晚：字段名跟着库走，loginAccount → username（exam_user.username） -->
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入账号"
            prefix-icon="el-icon-user"
            autocomplete="off"
            clearable
          />
        </el-form-item>

        <!-- 2026-10-20 晚新增：答卷端也要密码。show-password 让师生能核对输入 -->
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            prefix-icon="el-icon-lock"
            autocomplete="off"
            show-password
            @keyup.enter.native="submit"
          />
        </el-form-item>

        <el-button type="primary" :loading="loading" class="submit" @click="submit">
          进入问卷
        </el-button>
      </el-form>

      <p class="hint">请输入学校下发的账号和密码，登录后选择本次要填写的问卷；如提示信息有误，请联系所在学校。</p>
    </el-card>
  </div>
</template>

<script>
/** 被限流时最多再自动尝试 9 次，加上第一发共 10 次。 */
const LOGIN_MAX_RETRIES = 9
/** 退避基数与上限：1s → 15s */
const LOGIN_RETRY_BASE_MS = 1000
const LOGIN_RETRY_MAX_MS = 15000

export default {
  name: 'ExamLogin',

  data () {
    return {
      loading: false,
      form: { username: '', password: '' },
      rules: {
        username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      },
      /** 重试定时器；非 null 表示正在等待下一轮 */
      retryTimer: null,
      /** 本轮登录已经提示过"正在重试"了吗 —— 提示只弹一次，不刷屏 */
      retryNotified: false,
      /** 组件已销毁：定时器回来时不能再改状态，否则报 "set on destroyed" */
      stopped: false
    }
  },

  beforeDestroy () {
    this.stopped = true
    if (this.retryTimer) {
      clearTimeout(this.retryTimer)
      this.retryTimer = null
    }
  },

  methods: {
    submit () {
      if (this.loading) return
      this.$refs.form.validate(valid => {
        if (valid) {
          this.retryNotified = false
          this.doLogin(0)
        }
      })
    },

    /**
     * 只有 429（限流）才重试；密码错、账号停用、没配角色都是终态，重试没有意义。
     */
    isRateLimited (err) {
      return !!err && err.code === 429
    },

    /**
     * 指数退避 + 0~50% 随机抖动，并尊重服务端 Retry-After。
     *
     * 抖动是关键：多个考场同时被限流时，重试时刻会自然分散开，
     * 不会在同一秒一起涌回去继续制造洪峰。
     */
    retryDelay (attempt, retryAfterMs) {
      const delay = Math.min(
        LOGIN_RETRY_MAX_MS,
        Math.max(LOGIN_RETRY_BASE_MS * Math.pow(2, attempt), Number(retryAfterMs) || 0)
      )
      return Math.round(delay * (1 + Math.random() * 0.5))
    },

    async doLogin (attempt) {
      this.loading = true
      try {
        await this.$store.dispatch('login', {
          username: this.form.username.trim(),
          password: this.form.password
        })
        this.$router.replace('/questionnaires')
      } catch (e) {
        if (this.isRateLimited(e) && attempt < LOGIN_MAX_RETRIES) {
          if (!this.retryNotified) {
            this.retryNotified = true
            this.$message.warning('当前登录人数较多，正在自动重试…')
          }
          this.retryTimer = setTimeout(() => {
            this.retryTimer = null
            if (this.stopped) return
            this.doLogin(attempt + 1)
          }, this.retryDelay(attempt, e.retryAfterMs))
          // 重试期间保持 loading：按钮转圈，避免学生连点又打出一批请求
          return
        }
        // 账号不存在 / 密码错 / 账号停用 / 没配角色，
        // 提示语已经由 request.js 统一弹过了，这里不再重复弹一次。
      } finally {
        if (!this.retryTimer) {
          this.loading = false
        }
      }
    }
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f7fa;
  padding: 16px;
  box-sizing: border-box;
}
.login-card {
  width: 380px;
  max-width: 100%;
  padding: 12px 8px 4px;
}
.title {
  font-size: 18px;
  font-weight: 500;
  text-align: center;
  margin-bottom: 4px;
}
.subtitle {
  font-size: 13px;
  color: #909399;
  text-align: center;
  margin-bottom: 24px;
}
.full {
  width: 100%;
}
.submit {
  width: 100%;
}
.hint {
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
  line-height: 1.6;
  margin-top: 14px;
}
</style>
