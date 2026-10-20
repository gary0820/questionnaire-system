<template>
  <div class="login-page">
    <el-card class="login-card" shadow="never">
      <div class="title">贵州省义务教育质量监测</div>
      <div class="subtitle">问卷填答</div>

      <el-form ref="form" :model="form" :rules="rules" v-loading="listLoading" @submit.native.prevent="submit">
        <!-- 第一级：身份类别。选项来自 /exam/questionnaires（后端读 exam_role），后台加问卷这里自动多一项 -->
        <el-form-item prop="groupValue">
          <el-select
            v-model="form.groupValue"
            placeholder="请选择身份"
            class="full"
            @change="handleGroupChange"
          >
            <el-option
              v-for="g in groups"
              :key="g.value"
              :label="g.label"
              :value="g.value"
            />
          </el-select>
        </el-form-item>

        <!-- 第二级：具体问卷。value 是问卷 id 的字符串形式（questionnaire.code 列已删除） -->
        <el-form-item prop="questionnaireId">
          <el-select
            v-model="form.questionnaireId"
            placeholder="请选择问卷"
            class="full"
            :disabled="!form.groupValue"
            no-data-text="请先选择身份"
          >
            <el-option
              v-for="q in currentQuizzes"
              :key="q.value"
              :label="q.label"
              :value="q.value"
            />
          </el-select>
        </el-form-item>

        <!-- 2026-10-20 晚：字段名跟着库走，loginAccount → username（exam_user.username） -->
        <el-form-item prop="username">
          <el-input
            v-model="form.username"
            :placeholder="accountPlaceholder"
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

      <p class="hint">请选择与你身份对应的问卷，并输入学校下发的账号和密码；如提示信息有误，请联系所在学校。</p>
    </el-card>
  </div>
</template>

<script>
import { fetchQuestionnaires } from '@/api/exam'

export default {
  name: 'ExamLogin',

  data () {
    return {
      loading: false,
      // 问卷清单的加载态单独一个变量：
      // 和提交按钮共用一个 loading，会在「刚进页面」时就把按钮转起来，看起来像能点但点不动。
      listLoading: false,
      // [{ value: 'student_primary', label: '小学学生', children: [{value:'1', label:'…'}] }]
      // 一级 value 是角色码（exam_role.code），二级 value 是问卷 id 的字符串形式；
      // 两级的中文名都来自数据库，前端不维护任何映射表。
      groups: [],
      form: { groupValue: '', questionnaireId: '', username: '', password: '' },
      rules: {
        groupValue: [{ required: true, message: '请选择身份', trigger: 'change' }],
        questionnaireId: [{ required: true, message: '请选择问卷', trigger: 'change' }],
        username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
      }
    }
  },

  computed: {
    // 当前身份下可选的问卷
    currentQuizzes () {
      const g = this.groups.find(x => x.value === this.form.groupValue)
      return g ? g.children : []
    },

    // 学生是学号，老师和校长是教师编号 —— 提示语跟着身份变，少一次试错
    accountPlaceholder () {
      if (!this.form.groupValue) {
        return '请先选择身份'
      }
      return this.form.groupValue.startsWith('student_') ? '请输入学号' : '请输入账号'
    }
  },

  created () {
    this.loadQuestionnaires()
  },

  methods: {
    async loadQuestionnaires () {
      this.listLoading = true
      try {
        this.groups = await fetchQuestionnaires() || []
      } catch (e) {
        // 提示语已由 request.js 统一弹出，这里留空即可
      } finally {
        this.listLoading = false
      }
    },

    // 换身份必须清掉已选问卷，否则「小学老师」下选了教师卷、再切到「小学生」，
    // 输入框看着是空的（因为选项不在列表里），但 form.questionnaireId 里还留着那个 id，
    // 提交时就成了「以学生身份答老师的卷」—— 后端会拒，但用户完全不知道自己错在哪。
    handleGroupChange () {
      this.form.questionnaireId = ''
      // 只有一个选项时直接选中，省一次点击（如「小学校长」这种单卷身份）
      if (this.currentQuizzes.length === 1) {
        this.form.questionnaireId = this.currentQuizzes[0].value
      }
    },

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
          // 后端 DTO 是 Integer，这里传的是字符串，Jackson 会自动转换
          questionnaireId: this.form.questionnaireId,
          username: this.form.username.trim(),
          password: this.form.password
        })
        // 回到「原本想去的那页」，没有就进答题页。
        // redirect 是守卫塞进 query 的，这里必须判一下类型再跳 ——
        // 直接 push 一个字符串数组/对象会让路由抛错，页面卡在登录页且没有任何提示。
        const redirect = this.$route.query.redirect
        this.$router.replace(typeof redirect === 'string' ? redirect : '/')
      } catch (e) {
        // 账号不存在 / 密码错 / 身份不符 / 问卷已下线，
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
