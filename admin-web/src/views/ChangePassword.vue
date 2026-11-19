<template>
  <div class="password-page">
    <el-card class="password-card">
      <h2>{{ firstLogin ? '首次登录，请修改初始密码' : '修改自己的密码' }}</h2>
      <p>密码修改成功后，所有旧会话失效，需要重新登录。</p>
      <el-form ref="form" :model="form" :rules="rules" label-position="top" @submit.native.prevent="save">
        <el-form-item label="当前密码" prop="oldPassword">
          <el-input v-model="form.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="form.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认新密码" prop="confirmation">
          <el-input v-model="form.confirmation" type="password" autocomplete="new-password" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving">保存新密码</el-button>
        <el-button v-if="!firstLogin" @click="$router.push('/')">返回</el-button>
        <el-button v-else @click="logout">退出登录</el-button>
      </el-form>
    </el-card>
  </div>
</template>
<script>
import request from '@/utils/request'
import { removeToken } from '@/utils/auth'
export default {
  data () {
    return {
      saving: false,
      form: { oldPassword: '', newPassword: '', confirmation: '' },
      rules: {
        oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
        newPassword: [{ required: true, min: 8, max: 32, message: '新密码需8~32位', trigger: 'blur' }],
        confirmation: [{ validator: (rule, value, done) => {
          done(value === this.form.newPassword ? undefined : new Error('两次新密码不一致'))
        }, trigger: 'blur' }]
      }
    }
  },
  computed: { firstLogin () { return !!this.$store.state.user?.mustChangePassword } },
  methods: {
    save () {
      this.$refs.form.validate(async valid => {
        if (!valid) return
        this.saving = true
        try {
          await request.put('/auth/password', { oldPassword: this.form.oldPassword, newPassword: this.form.newPassword })
          removeToken()
          this.$store.commit('SET_USER', null)
          this.$message.success('密码已修改，请使用新密码登录')
          this.$router.replace('/login')
        } finally { this.saving = false }
      })
    },
    async logout () {
      await this.$store.dispatch('logout')
      this.$router.replace('/login')
    }
  }
}
</script>
<style scoped>
.password-page { min-height: 100vh; display: flex; justify-content: center; align-items: center; background: #f0f2f5; }
.password-card { width: 440px; max-width: 100%; box-sizing: border-box; }
p { color: #909399; }
</style>
