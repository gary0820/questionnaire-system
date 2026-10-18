<template>
  <div class="login-page">
    <el-card class="login-card" shadow="never">
      <div class="title">贵州省义务教育质量监测</div>
      <div class="subtitle">管理端登录</div>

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
          登 录
        </el-button>
      </el-form>

      <p class="hint">{{ hint }}</p>
    </el-card>
  </div>
</template>

<script>
export default {
  name: 'LoginView',
  data() {
    return {
      loading: false,
      form: { username: '', password: '' },
      rules: {
        username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      },
      hint: '默认管理员：admin / admin123'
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
        this.$router.replace(typeof redirect === 'string' ? redirect : '/')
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
  background: #f5f7fa;
}
.login-card {
  width: 380px;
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
.submit {
  width: 100%;
}
.hint {
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
  margin-top: 12px;
}
</style>
