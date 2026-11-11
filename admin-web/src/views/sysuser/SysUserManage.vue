<template>
  <div class="sys-user">
    <page-header
      title="后台账号"
    >
      <template #actions>
        <el-button v-permission="'system:org:manage'" size="small" @click="orgOpen = true">新增机构</el-button>
        <el-button v-permission="'system:user:allocate'" size="small" @click="openAllocation">批量分配</el-button>
        <el-button v-permission="'system:user:allocate'" size="small" @click="openHistory">分配记录</el-button>
        <el-button v-permission="'system:user:manage'" size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增账号</el-button>
      </template>
    </page-header>

    <el-alert :closable="false" type="info" :title="'参测机构 ' + orgs.length + ' 个；已分配 ' + assignedCount + ' 个；未分配 ' + (orgs.length - assignedCount) + ' 个。初始密码仅分配后24小时内可下载。'" />
    <div class="account-layout">
    <aside class="org-sidebar">
      <el-button type="text" @click="selectedOrg = null">全部后台账号</el-button>
      <el-input v-model="orgFilter" size="small" placeholder="搜索机构" clearable />
      <el-tree ref="orgTree" :data="orgTree" node-key="id" :props="{ label: 'name' }"
        :filter-node-method="(value, node) => !value || node.name.includes(value)"
        highlight-current :default-expanded-keys="orgTree.map(n => n.id)"
        @node-click="node => selectedOrg = node.id" />
    </aside>
    <section class="account-table">
    <el-input v-model="accountFilter" size="small" placeholder="搜索登录名 / 姓名 / 所属机构" clearable style="max-width: 350px; margin-bottom: 12px" />
    <pro-table
      :data="filteredRows"
      :loading="loading"
      :show-pager="false"
      row-key="id"
    >
      <el-table-column prop="username" label="登录名" min-width="150" />
      <el-table-column prop="realName" label="姓名" width="130" />
      <el-table-column prop="orgName" label="所属机构" min-width="170" />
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
      <el-table-column label="密码状态" width="110">
        <template #default="{ row }">{{ row.mustChangePassword === 1 ? '待首次改密' : '已设置' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="215" align="center" fixed="right">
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
    </section>
    </div>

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
      <el-form-item v-if="form.role === 'viewer'" label="所属机构" prop="orgId">
        <el-select v-model="form.orgId" filterable placeholder="请选择机构（可看本机构及下级）" style="width: 100%">
          <el-option v-for="org in orgs" :key="org.id" :value="org.id" :label="org.name + ' [' + org.code + ']'"
            :disabled="org.status !== 1" />
        </el-select>
      </el-form-item>
    </form-dialog>

    <el-dialog title="新增参测机构" :visible.sync="orgOpen" width="500px">
      <el-form label-width="90px" size="small">
        <el-form-item label="机构类型"><el-select v-model="orgForm.type">
          <el-option v-for="(label, value) in orgTypes" :key="value" :label="label" :value="value" />
        </el-select></el-form-item>
        <el-form-item v-if="orgForm.type !== 'province'" label="上级机构"><el-select v-model="orgForm.parentId" filterable>
          <el-option v-for="org in orgs.filter(o => o.type !== 'school')" :key="org.id" :value="org.id" :label="org.name" />
        </el-select></el-form-item>
        <el-form-item label="机构编码"><el-input v-model="orgForm.code" maxlength="64" /></el-form-item>
        <el-form-item label="规范名称"><el-input v-model="orgForm.name" maxlength="120" /></el-form-item>
      </el-form>
      <span slot="footer"><el-button @click="orgOpen = false">取消</el-button>
        <el-button type="primary" :loading="orgSaving" @click="saveOrg">保存机构</el-button></span>
    </el-dialog>

    <el-dialog title="批量分配只读账号" :visible.sync="allocationOpen" width="720px" :close-on-click-modal="false">
      <el-alert title="每批最多100个机构；已有账号只跳过，不重置。凭据CSV含敏感密码，请安全保存与发放；可在登录后主动修改密码。"
        type="warning" :closable="false" />
      <el-checkbox v-model="allocationDescendants" @change="allocationPreview = []">包含所选机构的下级机构</el-checkbox>
      <el-tree ref="allocationTree" :data="orgTree" :props="{ label: 'name' }" node-key="id" show-checkbox
        :check-strictly="true" :default-expanded-keys="orgTree.map(n => n.id)" @check="allocationPreview = []" />
      <el-button size="small" @click="preview">预览所选机构</el-button>
      <el-table v-if="allocationPreview.length" :data="allocationPreview" size="mini" max-height="220">
        <el-table-column prop="orgName" label="机构" /><el-table-column prop="username" label="登录账号" />
        <el-table-column label="处理"><template #default="{ row }">{{ row.outcome === 'create' ? '新建' : '已有账号，跳过' }}</template></el-table-column>
      </el-table>
      <span slot="footer"><el-button :disabled="allocating" @click="allocationOpen = false">关闭</el-button>
        <el-button type="primary" :loading="allocating" :disabled="!allocationPreview.length" @click="allocate">确认分配</el-button></span>
    </el-dialog>

    <el-dialog title="账号分配记录" :visible.sync="historyOpen" width="820px">
      <el-alert title="只包含当前管理员创建的批次。下载须再次输入管理员密码，24小时到期后不可找回旧密码。"
        type="warning" :closable="false" />
      <el-table :data="history" size="small">
        <el-table-column prop="id" label="批次" min-width="190" />
        <el-table-column prop="created" label="新建" width="70" />
        <el-table-column prop="skipped" label="跳过" width="70" />
        <el-table-column prop="expiresAt" label="凭据到期时间" min-width="170" />
        <el-table-column label="操作" width="150"><template #default="{ row }">
          <el-button type="text" :disabled="!row.credentialsAvailable" @click="downloadCredentials(row)">下载初始密码</el-button>
        </template></el-table-column>
      </el-table>
    </el-dialog>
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
  , listOrgs, createOrg, previewAllocation, allocateAccounts, allocationHistory
} from '@/api/sysUser'
import { protectedDownload } from '@/utils/protectedDownload'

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
      orgs: [], selectedOrg: null, orgFilter: '', accountFilter: '',
      orgOpen: false, orgSaving: false,
      orgForm: { parentId: null, type: 'school', code: '', name: '' },
      orgTypes: { province: '省', city: '市州', county: '区县', school: '学校' },
      allocationOpen: false, allocationPreview: [], allocating: false, allocationRequest: null, allocationDescendants: true,
      historyOpen: false, history: [],

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      form: this.emptyForm()
    }
  },

  computed: {
    assignedCount () { return this.orgs.filter(org => this.rows.some(row => row.orgId === org.id)).length },
    orgTree () {
      const nodes = this.orgs.map(org => ({ ...org, children: [] }))
      const byId = new Map(nodes.map(node => [node.id, node]))
      const roots = []
      nodes.forEach(node => {
        const parent = byId.get(node.parentId)
        if (parent) parent.children.push(node)
        else roots.push(node)
      })
      return roots
    },
    filteredRows () {
      const ids = new Set(this.selectedOrg ? [this.selectedOrg] : this.orgs.map(org => org.id))
      if (this.selectedOrg) {
        for (let level = 0; level < this.orgs.length; level++) {
          this.orgs.forEach(org => { if (ids.has(org.parentId)) ids.add(org.id) })
        }
      }
      return this.rows.filter(row => (!this.selectedOrg || ids.has(row.orgId)) &&
        [row.username, row.realName, row.orgName].some(value => String(value || '').includes(this.accountFilter)))
    },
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
        role: [{ required: true, message: '请选择角色', trigger: 'change' }],
        orgId: [{ validator: (rule, value, done) => done(this.form.role === 'viewer' && !value
          ? new Error('请选择所属机构') : undefined), trigger: 'change' }]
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

  watch: { orgFilter (value) { this.$refs.orgTree?.filter(value) } },

  methods: {
    async saveOrg () {
      this.orgSaving = true
      try {
        await createOrg({ ...this.orgForm, parentId: this.orgForm.type === 'province' ? null : this.orgForm.parentId })
        this.orgOpen = false
        this.orgForm = { parentId: null, type: 'school', code: '', name: '' }
        this.$message.success('机构已新增')
        await this.loadData()
      } finally { this.orgSaving = false }
    },
    openAllocation () { this.allocationOpen = true; this.allocationPreview = []; this.allocationRequest = null },
    async preview () {
      const selected = new Set(this.$refs.allocationTree.getCheckedKeys())
      if (this.allocationDescendants) {
        const queue = Array.from(selected)
        for (let index = 0; index < queue.length; index++) {
          this.orgs.filter(org => org.parentId === queue[index]).forEach(org => {
            if (!selected.has(org.id)) { selected.add(org.id); queue.push(org.id) }
          })
        }
      }
      const ids = Array.from(selected)
      if (!ids.length || ids.length > 100) { this.$message.warning('请选择1~100个机构；较大范围请按市州或区县分批'); return }
      const random = new Uint32Array(4)
      crypto.getRandomValues(random)
      this.allocationRequest = { orgIds: ids, requestId: Array.from(random, n => n.toString(16).padStart(8, '0')).join('') }
      this.allocationPreview = await previewAllocation(this.allocationRequest)
    },
    async allocate () {
      this.allocating = true
      try {
        const result = await allocateAccounts(this.allocationRequest)
        this.$message.success('新建 ' + result.created + ' 个，跳过 ' + result.skipped + ' 个')
        this.allocationOpen = false
        await this.loadData()
        await this.openHistory()
      } finally { this.allocating = false }
    },
    async openHistory () { this.history = await allocationHistory(); this.historyOpen = true },
    async downloadCredentials (batch) {
      try {
        const { value } = await this.$prompt('请输入当前管理员密码。下载文件含初始密码，请勿公开转发。', '下载初始凭据', {
          inputType: 'password', inputValidator: value => !!value || '请输入密码'
        })
        await protectedDownload('/user/admin/allocation/' + batch.id + '/download', '初始凭据-' + batch.id + '.csv', { password: value })
      } catch (error) { if (error instanceof Error) this.$message.error(error.message) }
    },
    emptyForm () {
      // 默认只读：新建账号时最常给的是 viewer，选 admin 应当是显式动作
      return { id: null, username: '', password: '', realName: '', role: 'viewer', orgId: null }
    },

    roleTag (role) {
      return role === 'admin' ? ['管理员', 'danger'] : ['只读', 'info']
    },

    async loadData () {
      this.loading = true
      try {
        const [rows, orgs] = await Promise.all([listSysUsers(), listOrgs()])
        this.rows = rows || []
        this.orgs = orgs || []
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
        role: row.role,
        orgId: row.orgId || null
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
            role: this.form.role,
            orgId: this.form.role === 'viewer' ? this.form.orgId : null
          })
          this.$message.success('已保存修改')
        } else {
          await createSysUser({
            username: this.form.username,
            password: this.form.password,
            realName: this.form.realName,
            role: this.form.role,
            orgId: this.form.role === 'viewer' ? this.form.orgId : null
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
.account-layout { display: flex; gap: 16px; margin-top: 16px; }
.org-sidebar { flex: 0 0 230px; background: white; padding: 12px; max-height: 700px; overflow: auto; }
.account-table { flex: 1; min-width: 0; }
.sys-user ::v-deep .page-header { flex-wrap: wrap; }
.sys-user ::v-deep .page-header__main { flex: 1; min-width: 280px; }
.sys-user ::v-deep .page-header__actions { flex-wrap: wrap; }
@media (max-width: 1100px) {
  .account-layout { display: block; }
  .org-sidebar { max-height: 220px; margin-bottom: 16px; }
}
</style>
