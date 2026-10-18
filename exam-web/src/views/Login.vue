<template>
  <div class="login-page">
    <el-card class="login-card" shadow="never">
      <div class="title">贵州省义务教育质量监测</div>
      <div class="subtitle">问卷填答</div>

      <el-form ref="form" :model="form" :rules="rules" @submit.native.prevent="submit">
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入学号 / 学校编号"
            prefix-icon="el-icon-user"
            autocomplete="off"
            clearable
          />
        </el-form-item>

        <el-form-item prop="realName">
          <el-input
            v-model="form.realName"
            placeholder="请输入姓名"
            prefix-icon="el-icon-postcard"
            autocomplete="off"
            clearable
            @keyup.enter.native="submit"
          />
        </el-form-item>

        <el-button type="primary" :loading="loading" class="submit" @click="submit">
          进入问卷
        </el-button>
      </el-form>

      <p class="hint">请使用学校下发的账号登录；如提示信息有误，请联系所在学校。</p>
    </el-card>
  </div>
</template>

<script>
export default {
  name: 'ExamLogin',

  data () {
    return {
      loading: false,
      // 姓名和学号都 trim 后再发：学生复制粘贴时很容易带前后空格，
      // 后端虽然也归一化了一次，但这一层先做掉，请求日志里看到的才是干净的。
      form: { username: '', realName: '' },
      rules: {
        username: [{ required: true, message: '请输入学号', trigger: 'blur' }],
        realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }]
      }
    }
  },

  methods: {
    // 先本地校验再发请求：空表单不该浪费一次网络往返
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
          realName: this.form.realName.trim()
        })
        // 回到「原本想去的那页」，没有就进答题页。
        // redirect 是守卫塞进 query 的，这里必须判一下类型再跳 ——
        // 直接 push 一个字符串数组/对象会让路由抛错，页面卡在登录页且没有任何提示。
        const redirect = this.$route.query.redirect
        this.$router.replace(typeof redirect === 'string' ? redirect : '/')
      } catch (e) {
        // 学号或姓名不正确 / 账号已停用 / 未分配问卷，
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
