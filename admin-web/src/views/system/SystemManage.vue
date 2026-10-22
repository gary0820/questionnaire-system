<template>
  <div class="system">
    <page-header
      title="系统管理"
      desc="后台账号（sys_user）与登录凭证缓存。这两块都只对管理员开放。"
    >
      <template #actions>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增账号</el-button>
      </template>
    </page-header>

    <!-- 凭证缓存：放最上面，因为它是"出了问题才想起来"的操作 -->
    <sync-redis-panel
      :count="examUserCount"
      :loading="syncing"
      :result="syncResult"
      @sync="doSync"
    />

    <section-card title="后台账号" desc="admin 全权 / viewer 只读。viewer 能看全部数据但不能改。">
      <pro-table
        :data="users"
        :total="users.length"
        :show-pager="false"
        :page-size="users.length || 1"
        row-key="id"
      >
        <el-table-column prop="username" label="登录名" min-width="140" />
        <el-table-column prop="realName" label="姓名" width="120" />
        <el-table-column label="角色" width="120">
          <template #default="{ row }">
            <el-tag size="mini" :type="row.role === 'admin' ? 'danger' : 'info'">
              {{ row.role === 'admin' ? '管理员' : '只读' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <status-tag :value="row.status" :map="statusMap" />
          </template>
        </el-table-column>
        <el-table-column prop="lastLogin" label="最后登录" width="170">
          <template #default="{ row }">{{ row.lastLogin || '—' }}</template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="165" />
        <el-table-column label="操作" width="190" align="center">
          <template #default="{ row }">
            <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
            <confirm-button
              text="重置密码"
              message="重置为初始密码，并强制该账号下线（清 Redis 会话）。"
              @confirm="resetPassword(row)"
            />
            <confirm-button
              :text="row.status === 1 ? '停用' : '启用'"
              :message="row.status === 1
                ? '停用后该账号无法登录，且 Redis 里的会话会被立刻清掉。'
                : '启用后该账号可以重新登录。'"
              @confirm="toggleStatus(row)"
            />
          </template>
        </el-table-column>
      </pro-table>
    </section-card>

    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑后台账号' : '新增后台账号'"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="480px"
      @submit="save"
    >
      <el-form-item label="登录名" prop="username">
        <el-input v-model="form.username" :disabled="isEdit" placeholder="登录名创建后不可修改" />
      </el-form-item>
      <el-form-item label="姓名">
        <el-input v-model="form.realName" placeholder="便于识别的名字" />
      </el-form-item>
      <el-form-item label="角色" prop="role">
        <el-radio-group v-model="form.role">
          <el-radio label="admin">管理员（全权）</el-radio>
          <el-radio label="viewer">只读（只能看）</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item v-if="!isEdit" label="初始密码">
        <el-input v-model="form.password" placeholder="留空则使用默认初始密码" show-password />
      </el-form-item>
      <el-form-item label="状态">
        <el-switch v-model="form.status" :active-value="1" :inactive-value="0" />
      </el-form-item>
    </form-dialog>
  </div>
</template>

<script>
/**
 * 系统管理
 *
 * 两块内容：后台账号（sys_user）+ 登录凭证缓存（Redis）。
 * 注意 exam_user（答卷者）不在这里 —— 那边在「名单管理」，
 * 两个 user 表语义完全不同：sys_user 是后台管理员，exam_user 是答题的人。
 *
 * ⚠️ 两个"顺手"操作在这里必须连带做，否则会留下安全隐患：
 *    停用账号 / 重置密码 → 立刻删掉该用户 Redis 里的会话。
 *    拦截器只验签 + 查 Redis，不查库，所以不删会话的话旧 token 还能用满 12 小时。
 *
 * ⚠️ 数据是示例值。真实接口规划：
 *    GET    /api/sys/user/list
 *    POST   /api/sys/user
 *    PUT    /api/sys/user/{id}
 *    PUT    /api/sys/user/{id}/status
 *    POST   /api/sys/user/{id}/reset-password
 *    POST   /api/user/sync-redis          （答卷者凭证同步）
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import SyncRedisPanel from '@/components/biz/SyncRedisPanel.vue'

export default {
  name: 'SystemManageView',

  components: {
    PageHeader, SectionCard, ProTable, FormDialog, StatusTag, ConfirmButton, SyncRedisPanel
  },

  data () {
    return {
      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      examUserCount: 270000,
      syncing: false,
      syncResult: null,

      formOpen: false,
      isEdit: false,
      saving: false,

      users: [
        { id: 1, username: 'admin', realName: '系统管理员', role: 'admin', status: 1, lastLogin: '2026-10-22 09:12', createTime: '2026-10-15 10:00' },
        { id: 2, username: 'viewer01', realName: '督导室', role: 'viewer', status: 1, lastLogin: '2026-10-21 16:40', createTime: '2026-10-18 14:20' },
        { id: 3, username: 'admin02', realName: '基础教育处', role: 'admin', status: 0, lastLogin: '2026-10-19 11:05', createTime: '2026-10-18 14:25' }
      ],

      form: this.emptyForm(),
      rules: {
        username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
        role: [{ required: true, message: '请选择角色', trigger: 'change' }]
      }
    }
  },

  methods: {
    emptyForm () {
      return { username: '', realName: '', role: 'admin', password: '', status: 1 }
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    openEdit (row) {
      this.isEdit = true
      this.form = Object.assign({}, row, { password: '' })
      this.formOpen = true
    },

    save () {
      this.saving = true
      setTimeout(() => {
        this.saving = false

        if (this.isEdit) {
          const index = this.users.findIndex(item => item.id === this.form.id)
          if (index > -1) this.users.splice(index, 1, Object.assign({}, this.users[index], this.form))
        } else {
          const nextId = Math.max.apply(null, this.users.map(item => item.id)) + 1
          this.users.unshift(Object.assign({}, this.form, {
            id: nextId,
            lastLogin: null,
            createTime: new Date().toISOString().slice(0, 16).replace('T', ' ')
          }))
        }

        this.formOpen = false
        this.$message.success('已保存（本地示例数据，未落库）')
      }, 400)
    },

    toggleStatus (row) {
      row.status = row.status === 1 ? 0 : 1
      this.$message.success('已' + (row.status === 1 ? '启用' : '停用') + '，并清理该账号会话（示例）')
    },

    resetPassword (row) {
      this.$message.success('已重置「' + row.username + '」的密码，并强制下线（示例）')
    },

    doSync () {
      this.syncing = true
      setTimeout(() => {
        this.syncing = false
        this.syncResult = {
          synced: this.examUserCount,
          durationMs: 4280,
          at: new Date().toISOString().slice(11, 19)
        }
        this.$message.success('同步完成（示例数据）')
      }, 1200)
    }
  }
}
</script>

<style scoped>
.system ::v-deep .sync-panel {
  margin-bottom: 16px;
}
</style>
