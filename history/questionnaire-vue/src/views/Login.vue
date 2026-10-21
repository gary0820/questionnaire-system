<template>
  <div class="login-container">
    <el-card class="login-box">
      <div class="login-header">
        <h2>贵州省中小学问卷调查系统</h2>
      </div>
      <el-form :model="loginForm" :rules="rules" ref="loginForm" label-width="80px" class="login-form" @keyup.enter.native="handleLogin">
        <el-form-item label="科目" prop="selectedOption">
          <el-cascader 
            v-model="loginForm.selectedOption" 
            :options="cascaderOptions" 
            :props="{ value: 'value', label: 'label', children: 'children', checkStrictly: false }"
            placeholder="请选择问卷类型" 
            clearable
            style="width: 220px;">
          </el-cascader>
        </el-form-item>
        <el-form-item label="学校账号" prop="schoolAccount">
          <el-input v-model="loginForm.schoolAccount" placeholder="请输入学校账号" clearable></el-input>
        </el-form-item>
        <el-form-item label="账号" prop="username">
          <el-input v-model="loginForm.username" placeholder="请输入账号" clearable></el-input>
        </el-form-item>
        <el-form-item v-if="errorMessage">
          <el-alert :title="errorMessage" type="error" show-icon :closable="false" />
        </el-form-item>
      </el-form>
      <div class="login-btn-center">
        <el-button type="primary" :loading="loading" @click="handleLogin">登录</el-button>
      </div>
    </el-card>
  </div>
</template>

<script>
import request from '@/utils/requests'

export default {
  name: 'Login',
      data() {
        return {
          loginForm: {
            selectedOption: [],
            username: '',
            schoolAccount: ''
          },
      cascaderOptions: [
        {
          label: '小学生',
          value: 'primary',
          children: [
            { label: '小学问卷', value: 'test11' },
            { label: '小学体育/心理问卷', value: 'test12' }
          ]
        },
        {
          label: '初中生',
          value: 'junior',
          children: [
            { label: '初中问卷', value: 'test21' },
            { label: '初中体育/心理问卷', value: 'test22' }
          ]
        },
        {
          label: '小学老师',
          value: 'primary_teacher',
          children: [
            { label: '小学老师数学', value: 'test31' },
            { label: '小学老师科学', value: 'test32' },
            { label: '小学老师体育', value: 'test33' },
            { label: '小学老师心理', value: 'test34' }
          ]
        },
        {
          label: '初中老师',
          value: 'junior_teacher',
          children: [
            { label: '初中老师数学', value: 'test41' },
            { label: '初中老师物理', value: 'test42' },
            { label: '初中老师体育', value: 'test43' },
            { label: '初中老师心理', value: 'test44' }
          ]
        },
        {
          label: '小学校长',
          value: 'primary_principal',
          children: [
            { label: '小学校长问卷', value: 'test51' }
          ]
        },
        {
          label: '初中校长',
          value: 'junior_principal',
          children: [
            { label: '初中校长问卷', value: 'test61' }
          ]
        },
        {
          label: '优质均衡（校长问答）',
          value: 'quality_balance',
          children: [
            { label: '教学点', value: 'test71' },
            { label: '小学', value: 'test72' },
            { label: '初中', value: 'test73' },
            { label: '九年一贯制', value: 'test74' },
            { label: '完全中学', value: 'test75' },
            { label: '十二年一贯制', value: 'test76' }
          ]
        }
      ],
      loading: false,
      errorMessage: '',
      rules: {
        selectedOption: [
          { required: true, message: '请选择问卷类型', trigger: 'change' }
        ],
        username: [
          { required: true, message: '请输入账号', trigger: 'blur' }
        ],
        schoolAccount: [
          { required: true, message: '请输入学校账号', trigger: 'blur' }
        ]
      }
    }
  },
    methods: {
    // 处理登录
    handleLogin() {
      this.$refs.loginForm.validate(async valid => {
        if (!valid) return
        this.loading = true
        this.errorMessage = ''
        try {
          // 获取选择的问卷类型（现在selectedOption是数组，取最后一个元素作为实际问卷类型）
          const selectedOption = this.loginForm.selectedOption && this.loginForm.selectedOption.length > 0 
            ? this.loginForm.selectedOption[this.loginForm.selectedOption.length - 1] 
            : null
          
          if (!selectedOption) {
            this.errorMessage = '请选择问卷类型'
            return
          }
          
          // 根据选择的问卷类型调用不同的登录API
          const loginApi = `/${selectedOption}/login`
          
          const response = await request.post(loginApi, {
            username: this.loginForm.username,
            selectedOption: selectedOption
          })
          
          // 检查后端返回的状态 - 新的简化格式
          if (response.success) {
            // 登录成功
            // 保存用户信息到localStorage（只存储username）
            localStorage.setItem('username', this.loginForm.username)
            localStorage.setItem('user', JSON.stringify({ username: this.loginForm.username }))
            if (response.token) {
                localStorage.setItem('token', response.token)
            }
            
            // 显示成功消息
            this.$message.success(response.message || '登录成功')
            
            // 登录成功，根据选择的问卷类型跳转到对应页面
            const targetRoute = `/${selectedOption}`
            this.$router.push(targetRoute)
          } else {
            // 登录失败
            this.errorMessage = (response.message || '登录失败，请检查账号') + '，请再次尝试'
          }
        } catch (error) {
          console.error('登录错误:', error)
          // 如果是网络错误或其他异常
          if (error.response && error.response.data) {
            this.errorMessage = (error.response.data.message || '登录失败，请检查账号') + '，请再次尝试'
          } else {
            this.errorMessage = '网络错误，请稍后再试或再次尝试'
          }
        } finally {
          this.loading = false
        }
      })
    }
  }
}
</script>

<style scoped>
.login-container {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  padding: 20px;
}

.login-box {
  background: white;
  border-radius: 12px;
  box-shadow: 0 15px 35px rgba(0, 0, 0, 0.1);
  padding: 40px 40px 30px 40px;
  width: 100%;
  max-width: 450px;
}

.login-header {
  text-align: center;
  margin-bottom: 30px;
}

.login-header h2 {
  color: #333;
  margin-bottom: 10px;
  font-size: 24px;
  font-weight: 600;
}

.login-header p {
  color: #666;
  font-size: 16px;
}

.login-form {
  margin: 0 auto;
  max-width: 320px;
}

.login-form .el-form-item__content {
  display: flex;
  justify-content: flex-start;
}

.login-form .el-input {
  width: 220px;
}

.login-form .el-select {
  width: 220px;
}

.login-btn-center {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}

.login-btn-center .el-button {
  width: 220px;
}

.login-footer {
  border-top: 1px solid #e1e5e9;
  padding-top: 20px;
  margin-top: 20px;
}

.account-rules {
  background: #f8f9fa;
  padding: 15px;
  border-radius: 8px;
  border: none;
}

.account-rules h4 {
  color: #333;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
}

.account-rules ul {
  margin: 0;
  padding-left: 20px;
}

.account-rules li {
  color: #666;
  font-size: 12px;
  margin-bottom: 5px;
  line-height: 1.4;
}

.account-rules strong {
  color: #333;
}

@media (max-width: 480px) {
  .login-box {
    padding: 30px 10px;
  }
  .login-header h2 {
    font-size: 24px;
  }
}
</style>
