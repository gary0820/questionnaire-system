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
export default {
  name: 'ExamLogin',

  data () {
    return {
      loading: false,
      form: { username: '', password: '' },
      rules: {
        username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      }
    }
  },

  methods: {
    submit () {
      this.$refs.form.validate(valid => {
        if (valid) {
          this.doLogin()
        }
      })
    },

    async doLogin () {
      this.loading = true
      try {
        await this.$store.dispatch('login', {
          username: this.form.username.trim(),
          password: this.form.password
        })
        // 登录成功后一律进「选择问卷」页 —— 问卷还没选，不能直接进答题页。
        this.$router.replace('/questionnaires')
      } catch (e) {
        // 账号不存在 / 密码错 / 账号停用 / 没配角色，
        // 提示语已经由 request.js 统一弹过了，这里不再重复弹一次。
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
