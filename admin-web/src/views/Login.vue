<template>
  <div class="login-page">
    <div class="bg-blob blob-a"></div>
    <div class="bg-blob blob-b"></div>

    <div class="login-card">
      <div class="brand-icon"><i class="el-icon-s-platform"></i></div>
      <div class="title">贵州省义务教育质量监测</div>
      <div class="subtitle">{{ demo ? '管理端登录 · 独立权限演示' : '管理端登录' }}</div>

      <el-form ref="form" :model="form" :rules="rules" @submit.native.prevent="submit">
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="用户名"
            prefix-icon="el-icon-user"
            clearable
          />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            prefix-icon="el-icon-lock"
            show-password
            @keyup.enter.native="submit"
          />
        </el-form-item>
        <el-button type="primary" :loading="loading" class="submit" @click="submit">
          <span v-if="!loading">登 录<i class="el-icon-right g-arrow"></i></span>
        </el-button>
      </el-form>

    </div>
  </div>
</template>

<script>
import { isNavigationFailure, NavigationFailureType } from 'vue-router'

export default {
  name: 'LoginView',
  data() {
    return {
      loading: false,
      demo: process.env.VUE_APP_PERMISSION_DEMO === 'true',
      form: { username: '', password: '' },
      rules: {
        username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      }
    }
  },
  methods: {
    // 先本地校验，通过了才发请求 —— 空表单不该浪费一次网络往返
    submit() {
      this.$refs.form.validate(valid => {
        if (valid) {
          this.doLogin()
        }
      })
    },
    async doLogin() {
      this.loading = true
      try {
        await this.$store.dispatch('login', this.form)
        // 登录成功后回到「原本想去的那页」，没有就回首页。
        // D 步守卫会把 // 跳转前的地址塞进 query.redirect，这里提前接上。
        const redirect = this.$route.query.redirect
        const target = typeof redirect === 'string' ? redirect : '/'
        try {
          await this.$router.replace(target)
        } catch (error) {
          // 动态路由首次注入时，守卫会重新分派同一次导航；
          // Vue Router 3 用 redirected 结果结束原 Promise，这不是登录失败。
          if (!isNavigationFailure(error, NavigationFailureType.redirected)) {
            throw error
          }
        }
      } catch (e) {
        // 密码错误等提示已由 request.js 统一弹出，这里不重复弹
      } finally {
        this.loading = false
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

.submit {
  width: 100%;
  height: 46px;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 8px;
  border: none !important;
  border-radius: 12px !important;
  background: linear-gradient(135deg, #2f6bff, #36cfc9) !important;
  box-shadow: 0 10px 24px rgba(47, 107, 255, 0.32);
  transition: all 0.22s ease;
}
.g-arrow {
  margin-left: 6px;
  letter-spacing: 0;
  font-weight: 700;
  transition: transform 0.22s ease;
}
.submit:hover {
  transform: translateY(-2px);
  box-shadow: 0 14px 30px rgba(47, 107, 255, 0.42);
}
.submit:hover .g-arrow {
  transform: translateX(4px);
}
</style>
