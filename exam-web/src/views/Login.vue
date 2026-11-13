<template>
  <div class="login-page">
    <div class="bg-blob blob-a"></div>
    <div class="bg-blob blob-b"></div>

    <div class="login-card">
      <browser-warning></browser-warning>
      <div class="brand-icon"><i class="el-icon-edit-outline"></i></div>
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

        <gradient-button :loading="loading" @click="submit">
          <span v-if="!loading">进入问卷<i class="el-icon-right g-arrow"></i></span>
        </gradient-button>
      </el-form>

      <p class="hint">请输入学校下发的账号和密码，登录后选择本次要填写的问卷；如提示信息有误，请联系所在学校。</p>
    </div>
  </div>
</template>

<script>
/** 被限流时最多再自动尝试 9 次，加上第一发共 10 次。 */
const LOGIN_MAX_RETRIES = 9
/** 退避基数与上限：1s → 15s */
const LOGIN_RETRY_BASE_MS = 1000
const LOGIN_RETRY_MAX_MS = 15000

import GradientButton from '@/components/GradientButton.vue'
import BrowserWarning from '@/components/BrowserWarning.vue'

export default {
  name: 'ExamLogin',

  components: { BrowserWarning, GradientButton },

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
        if (this.isRateLimited(e)) {
          if (attempt < LOGIN_MAX_RETRIES) {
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
          this.$message.warning('当前登录人数过多，请稍后重试')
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
  background: linear-gradient(160deg, #eef4ff 0%, #e9f7f4 45%, #f4f0ff 100%);
  padding: 16px;
  box-sizing: border-box;
  position: relative;
  overflow: hidden;
}
.bg-blob {
  position: fixed;
  border-radius: 50%;
  filter: blur(70px);
  opacity: 0.55;
  pointer-events: none;
}
.blob-a {
  width: 420px;
  height: 420px;
  left: -140px;
  top: -120px;
  background: radial-gradient(circle, rgba(47, 107, 255, 0.35), transparent 65%);
  animation: floatA 14s ease-in-out infinite;
}
.blob-b {
  width: 380px;
  height: 380px;
  right: -120px;
  bottom: -100px;
  background: radial-gradient(circle, rgba(54, 207, 201, 0.32), transparent 65%);
  animation: floatB 18s ease-in-out infinite;
}
@keyframes floatA {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(30px, 24px); }
}
@keyframes floatB {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(-26px, -20px); }
}

.login-card {
  width: 400px;
  max-width: 100%;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(6px);
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 18px;
  padding: 34px 34px 24px;
  box-shadow: 0 18px 50px rgba(31, 70, 140, 0.12), 0 2px 8px rgba(31, 70, 140, 0.05);
  position: relative;
  z-index: 1;
  animation: fade-up 0.5s ease both;
}
@keyframes fade-up {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: translateY(0); }
}

.brand-icon {
  width: 60px;
  height: 60px;
  margin: 0 auto 16px;
  border-radius: 19px;
  background: linear-gradient(135deg, #2f6bff, #36cfc9);
  display: flex;
  align-items: center;
  justify-content: center;
  animation: breathe 3.2s ease-in-out infinite;
}
@keyframes breathe {
  0%, 100% { box-shadow: 0 12px 28px rgba(47, 107, 255, 0.35), 0 0 0 8px rgba(47, 107, 255, 0.07); }
  50% { box-shadow: 0 12px 28px rgba(47, 107, 255, 0.45), 0 0 0 14px rgba(47, 107, 255, 0.05); }
}
.brand-icon i {
  font-size: 30px;
  color: #fff;
}

.title {
  font-size: 20px;
  font-weight: 700;
  text-align: center;
  color: #1f2d3d;
  letter-spacing: 1px;
  margin-bottom: 4px;
}
.subtitle {
  font-size: 13px;
  color: #7d8ba1;
  text-align: center;
  margin-bottom: 26px;
  letter-spacing: 3px;
}

.login-card ::v-deep .el-input__inner {
  height: 44px;
  border-radius: 10px;
  background: #f7f9fd;
  border-color: #e4eaf3;
  transition: all 0.2s ease;
}
.login-card ::v-deep .el-input__inner:focus {
  background: #fff;
  border-color: #2f6bff;
  box-shadow: 0 0 0 3px rgba(47, 107, 255, 0.12);
}

.hint {
  font-size: 12px;
  color: #a5b0c2;
  text-align: center;
  line-height: 1.7;
  margin-top: 14px;
}

@media (max-width: 640px) {
  .login-page {
    min-height: 100vh;
    align-items: flex-start;
    overflow-x: hidden;
    overflow-y: auto;
    padding: 16px;
    padding: max(16px, env(safe-area-inset-top)) 16px max(16px, env(safe-area-inset-bottom));
  }
  .login-card {
    margin: auto 0;
    padding: 24px 20px 18px;
    border-radius: 16px;
  }
  .brand-icon {
    width: 54px;
    height: 54px;
    margin-bottom: 14px;
  }
  .title {
    font-size: 19px;
    letter-spacing: 0;
  }
  .subtitle {
    margin-bottom: 22px;
  }
  /* iOS 对小于 16px 的输入框会自动放大页面，移动端统一用 16px。 */
  .login-card ::v-deep .el-input__inner {
    height: 48px;
    font-size: 16px;
  }
  .bg-blob {
    opacity: 0.35;
    filter: blur(52px);
  }
}

@media (max-width: 360px) {
  .login-page {
    padding-left: 12px;
    padding-right: 12px;
  }
  .login-card {
    padding-left: 14px;
    padding-right: 14px;
  }
}
</style>
