<template>
  <div class="sys-user">
    <page-header
      title="后台账号"
      desc="能进管理端的人：管理员全权，只读账号能看不能改。停用会立即吊销该账号的登录会话。"
    >
      <template #actions>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增账号</el-button>
      </template>
    </page-header>

    <pro-table
      :data="rows"
      :loading="loading"
      :show-pager="false"
      row-key="id"
    >
      <el-table-column prop="username" label="登录名" min-width="150" />
      <el-table-column prop="realName" label="姓名" width="130" />
      <el-table-column label="角色" width="130">
        <template #default="{ row }">
          <el-tag :type="roleTag(row.role)[1]" size="small">{{ roleTag(row.role)[0] }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="175" />
      <el-table-column label="操作" width="215" align="center">
        <template #default="{ row }">
          <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
          <el-button type="text" size="mini" @click="resetPassword(row)">重置密码</el-button>
          <confirm-button
            :text="row.status === 1 ? '停用' : '启用'"
            :message="row.status === 1
              ? '停用后该账号立即掉线且无法再登录管理端，确定停用？'
              : '启用后该账号可以重新登录管理端。'"
            @confirm="toggleStatus(row)"
          />
        </template>
      </el-table-column>
    </pro-table>

    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑后台账号' : '新增后台账号'"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="480px"
      @submit="save"
    >
      <!-- el-form-item 必须写 prop：不写的话 rules 完全不生效（只剩一个红星） -->
      <el-form-item label="登录名" prop="username">
        <el-input
          v-model="form.username"
          :disabled="isEdit"
          placeholder="小写字母开头，可含数字与下划线"
        />
      </el-form-item>
      <el-form-item v-if="!isEdit" label="初始密码" prop="password">
        <el-input v-model="form.password" show-password placeholder="6~32 位" />
      </el-form-item>
      <el-form-item label="姓名" prop="realName">
        <el-input v-model="form.realName" placeholder="可不填" />
      </el-form-item>
      <el-form-item label="角色" prop="role">
        <el-radio-group v-model="form.role">
          <el-radio label="admin">管理员（全权）</el-radio>
          <el-radio label="viewer">只读（能看不能改）</el-radio>
        </el-radio-group>
      </el-form-item>
    </form-dialog>
  </div>
</template>

<script>
/**
 * 后台账号管理（sys_user）
 *
 * ⚠️ 别和「名单管理」混：那个管答卷者（exam_user，登录答题的人），
 * 这个管能进管理端的人（admin 全权 / viewer 只读）。
 *
 * 两个后端约定（改之前先看）：
 *   1. 登录名创建后不可改 —— 改名等于换人，会话和审计都对不上。
 *   2. 停用会顺带吊销该账号的全部 Redis 会话；网关只读 Redis 不查库，
 *      不删会话的话旧 token 在过期前照样能进管理端。
 *   3. 后端不允许停用当前登录的账号（防止把自己锁在门外）。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'

import {
  listSysUsers, createSysUser, updateSysUser, updateSysUserStatus, resetSysUserPassword
} from '@/api/sysUser'

export default {
  name: 'SysUserManageView',

  components: { PageHeader, ProTable, FormDialog, StatusTag, ConfirmButton },

  data () {
    return {
      loading: false,
      saving: false,
      rows: [],
      formOpen: false,
      isEdit: false,

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      form: this.emptyForm()
    }
  },

  computed: {
    /**
     * 校验规则。
     *
     * password 只在新增时校验：编辑态那个输入框根本没渲染，
     * 规则留着也只会让人以为是 bug。
     */
    rules () {
      const base = {
        username: [
          { required: true, message: '请输入登录名', trigger: 'blur' },
          { pattern: /^[a-z][a-z0-9_]*$/, message: '小写字母开头，可含小写字母、数字、下划线', trigger: 'blur' },
          { min: 3, max: 64, message: '登录名长度需在 3~64 位之间', trigger: 'blur' }
        ],
        role: [{ required: true, message: '请选择角色', trigger: 'change' }]
      }
      if (!this.isEdit) {
        base.password = [
          { required: true, message: '请输入初始密码', trigger: 'blur' },
          { min: 6, max: 32, message: '密码长度需在 6~32 位之间', trigger: 'blur' }
        ]
      }
      return base
    }
  },

  created () {
    this.loadData()
  },

  methods: {
    emptyForm () {
      // 默认只读：新建账号时最常给的是 viewer，选 admin 应当是显式动作
      return { id: null, username: '', password: '', realName: '', role: 'viewer' }
    },

    roleTag (role) {
      return role === 'admin' ? ['管理员', 'danger'] : ['只读', 'info']
    },

    async loadData () {
      this.loading = true
      try {
        this.rows = await listSysUsers() || []
      } catch (e) {
        // request.js 的拦截器已经弹过错误提示，这里只保证页面不崩
        this.rows = []
      } finally {
        this.loading = false
      }
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    openEdit (row) {
      this.isEdit = true
      this.form = {
        id: row.id,
        username: row.username,
        password: '',
        realName: row.realName || '',
        role: row.role
      }
      this.formOpen = true
    },

    async save () {
      this.saving = true
      try {
        if (this.isEdit) {
          // 编辑只传姓名与角色：登录名不可改，密码走重置接口
          await updateSysUser(this.form.id, {
            realName: this.form.realName,
            role: this.form.role
          })
          this.$message.success('已保存修改')
        } else {
          await createSysUser({
            username: this.form.username,
            password: this.form.password,
            realName: this.form.realName,
            role: this.form.role
          })
          this.$message.success('已新增账号')
        }
        this.formOpen = false
        this.loadData()
      } catch (e) {
        // 错误提示由拦截器统一弹；这里停在表单上，保留用户已填的内容
      } finally {
        this.saving = false
      }
    },

    async toggleStatus (row) {
      const next = row.status === 1 ? 0 : 1
      try {
        await updateSysUserStatus(row.id, next)
        this.$message.success(next === 1 ? '已启用' : '已停用，该账号已下线')
        this.loadData()
      } catch (e) {
        // 拦截器已提示（例如「不能停用当前登录的账号」）
      }
    },

    resetPassword (row) {
      this.$prompt('为「' + row.username + '」设置新密码（6~32 位）', '重置密码', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPattern: /^.{6,32}$/,
        inputErrorMessage: '密码长度需在 6~32 位之间'
      }).then(async ({ value }) => {
        await resetSysUserPassword(row.id, value)
        this.$message.success('密码已重置')
      }).catch(() => {
        // 点「取消」也走这里；接口失败由 request.js 的拦截器统一提示
      })
    }
  }
}
</script>

<style scoped>
.sys-user {
  padding-bottom: 16px;
}
</style>
