<template>
  <div class="sys-user">
    <page-header
      title="后台账号"
    >
      <template #actions>
        <!-- 手机端：只外露「新增账号」，其余收进「更多」下拉，避免 9 个按钮堆四行 -->
        <template v-if="narrowScreen">
          <el-button v-permission="'system:user:add'" type="primary" size="small" icon="el-icon-plus" @click="openCreate">新增账号</el-button>
          <el-dropdown trigger="click" @command="handleMoreCommand">
            <el-button size="small">更多<i class="el-icon-arrow-down el-icon--right" /></el-button>
            <el-dropdown-menu slot="dropdown">
              <el-dropdown-item v-permission="'system:org:sync'" command="syncOrg">同步学校信息</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:sync'" command="syncAll">{{ syncButtonText }}</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:remove'" command="batchDelete" :disabled="!selectedRows.length" divided>批量删除</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportSchool">导出学校账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportCounty">导出区县账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportCity">导出市账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:allocate'" command="allocate" divided>批量分配</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:history'" command="history">分配记录</el-dropdown-item>
            </el-dropdown-menu>
          </el-dropdown>
        </template>
        <!-- 电脑端：原样 9 个按钮，一个不动 -->
        <template v-else>
          <el-button v-permission="'system:org:sync'" size="small" :loading="orgSyncing"
            @click="syncSchoolOrganizations">同步学校信息</el-button>
          <el-button v-permission="'system:user:sync'" size="small" icon="el-icon-refresh"
            :title="'将全部后台账号同步到 Redis'" :loading="syncing"
            @click="syncToRedis">{{ syncButtonText }}</el-button>
          <el-button v-permission="'system:user:remove'" size="small" type="danger" plain
            :disabled="!selectedRows.length" @click="batchDelete">批量删除</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportSchoolAccounts">导出学校账号</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportCountyAccounts">导出区县账号</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportCityAccounts">导出市账号</el-button>
          <el-button v-permission="'system:user:allocate'" size="small" @click="openAllocation">批量分配</el-button>
          <el-button v-permission="'system:user:history'" size="small" @click="openHistory">分配记录</el-button>
          <el-button v-permission="'system:user:add'" size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增账号</el-button>
        </template>
      </template>
    </page-header>

    <el-alert :closable="false" type="info"
      :title="'参测学校 ' + schoolOrgs.length + ' 所；已分配 ' + assignedSchoolCount
        + ' 所；未分配 ' + (schoolOrgs.length - assignedSchoolCount) + ' 所。初始密码仅分配后24小时内可下载。'" />
    <div class="account-layout">
    <aside class="org-sidebar">
      <el-button type="text" @click="selectAllAccounts">全部后台账号</el-button>
      <el-input v-model="orgFilter" size="small" placeholder="搜索机构" clearable />
      <el-tree v-if="orgTree.length" ref="orgTree" :data="orgTree" node-key="id" :props="{ label: 'name' }"
        :default-expanded-keys="defaultExpandedOrgKeys"
        :filter-node-method="(value, node) => !value || node.name.includes(value)"
        highlight-current
        @node-click="selectOrg" />
    </aside>
    <section class="account-table">
    <el-input v-model="accountFilter" size="small" placeholder="搜索登录名 / 姓名 / 所属机构"
      clearable style="max-width: 350px; margin-bottom: 12px" @input="scheduleAccountSearch" />
    <pro-table
      ref="accountTable"
      :data="rows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      :pager-layout="narrowScreen ? 'prev, pager, next' : 'total, sizes, prev, pager, next, jumper'"
      :pager-count="narrowScreen ? 3 : 7"
      row-key="id"
      selection
      :index="!narrowScreen"
      :selectable="canSelectAccount"
      @selection-change="selectedRows = $event"
      @page-change="handlePageChange"
      @size-change="handlePageSizeChange"
    >
      <!-- 手机端：操作列放最左，不用横滚到表格最右就能点 -->
      <el-table-column v-if="narrowScreen" label="操作" width="62" align="center" class-name="su-op-col" label-class-name="su-op-head">
        <template #default="{ row }">
          <el-button v-if="row.roleKey !== 'super_admin'" type="primary" size="mini" class="su-op-btn" @click="openActions(row)">操作</el-button>
        </template>
      </el-table-column>
      <el-table-column prop="username" label="登录名" :min-width="narrowScreen ? 60 : 150" show-overflow-tooltip />
      <el-table-column v-if="!narrowScreen" prop="realName" label="姓名" width="130" />
      <el-table-column prop="orgName" label="所属机构" :min-width="narrowScreen ? 60 : 170" show-overflow-tooltip />
      <el-table-column v-if="!narrowScreen" label="角色" width="130">
        <template #default="{ row }">
          <el-tag :type="row.roleKey === 'super_admin' ? 'danger' : 'info'" size="small">{{ row.roleName || row.roleKey }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" :width="narrowScreen ? 58 : 90">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" prop="createTime" label="创建时间" width="175" />
      <el-table-column v-if="!narrowScreen" label="密码状态" width="110">
        <template #default="{ row }">{{ row.mustChangePassword === 1 ? '待首次改密' : '已设置' }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" label="操作" width="215" align="center" fixed="right">
        <template #default="{ row }">
          <template v-if="row.roleKey !== 'super_admin'">
            <el-button v-permission="'system:user:edit'" type="text" size="mini" @click="openEdit(row)">编辑</el-button>
            <el-button v-permission="'system:user:reset'" type="text" size="mini" @click="resetPassword(row)">重置密码</el-button>
            <confirm-button
              v-permission="'system:user:status'"
              :text="row.status === 1 ? '停用' : '启用'"
              :message="row.status === 1
                ? '停用后该账号立即掉线且无法再登录管理端，确定停用？'
                : '启用后该账号可以重新登录管理端。'"
              @confirm="toggleStatus(row)"
            />
          </template>
        </template>
      </el-table-column>
    </pro-table>
    </section>
    </div>

    <!-- 手机端：账号操作底部菜单 -->
    <el-drawer v-if="narrowScreen" :visible.sync="actionVisible" direction="btt" size="auto"
      :with-header="false" append-to-body class="su-action-sheet">
      <div class="su-action-sheet__head">
        <div class="su-action-sheet__title">账号操作</div>
        <div class="su-action-sheet__sub" v-if="actionRow">{{ actionRow.username }} · {{ actionRow.orgName || '—' }}</div>
      </div>
      <div class="su-action-sheet__body">
        <el-button v-permission="'system:user:edit'" class="su-action-sheet__btn" type="primary" @click="doActionEdit">编辑账号</el-button>
        <el-button v-permission="'system:user:reset'" class="su-action-sheet__btn" type="warning" @click="doActionReset">重置密码</el-button>
        <confirm-button
          v-permission="'system:user:status'"
          class="su-action-sheet__btn su-action-sheet__confirm"
          type="danger"
          size="medium"
          :text="actionRow && actionRow.status === 1 ? '停用账号' : '启用账号'"
          :message="actionRow && actionRow.status === 1
            ? '停用后该账号立即掉线且无法再登录管理端，确定停用？'
            : '启用后该账号可以重新登录管理端。'"
          @confirm="doActionToggle"
        />
        <el-button class="su-action-sheet__btn su-action-sheet__cancel" @click="actionVisible = false">取消</el-button>
      </div>
    </el-drawer>

    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑后台账号' : '新增后台账号'"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="480px"
      @submit="save"
    >
      <el-alert v-if="!isEdit" title="保存后自动生成10位字母数字账号，初始密码为 Aa123456。"
        type="info" :closable="false" />
      <el-form-item label="姓名" prop="realName">
        <el-input v-model="form.realName" placeholder="可不填" />
      </el-form-item>
      <el-form-item label="后台角色" prop="roleId">
        <el-select v-model="form.roleId" filterable placeholder="请选择角色" style="width: 100%" @change="form.orgId = null">
          <el-option v-for="role in formRoles" :key="role.id" :value="role.id"
            :label="role.roleName + '（' + dataScopeLabel(role.dataScope) + '）'" />
        </el-select>
      </el-form-item>
      <el-form-item v-if="orgRequired" label="所属机构" prop="orgId">
        <el-select v-model="form.orgId" filterable placeholder="请选择所属机构" style="width: 100%">
          <el-option v-for="org in orgOptions" :key="org.id" :value="org.id" :label="org.name + ' [' + org.code + ']'"
            :disabled="org.status !== 1" />
        </el-select>
      </el-form-item>
    </form-dialog>

    <el-dialog title="账号创建成功" :visible.sync="credentialOpen" width="480px" :close-on-click-modal="false">
      <el-alert title="初始密码只在这里显示一次，请妥善记录。学校账号也可通过“导出学校账号”再次查看默认密码。"
        type="warning" :closable="false" />
      <el-descriptions :column="1" border class="credential-info">
        <el-descriptions-item label="登录账号">{{ credentialInfo.username }}</el-descriptions-item>
        <el-descriptions-item label="初始密码">{{ credentialInfo.initialPassword }}</el-descriptions-item>
      </el-descriptions>
      <span slot="footer">
        <el-button type="primary" @click="credentialOpen = false">已记录</el-button>
      </span>
    </el-dialog>

    <el-dialog title="批量分配后台账号" :visible.sync="allocationOpen" width="720px" :close-on-click-modal="false">
      <el-alert title="先选择后台角色。已有“机构+角色”账号只跳过，不重置。凭据CSV含敏感密码，请安全保存。"
        type="warning" :closable="false" />
      <el-select v-model="allocationRoleId" filterable placeholder="选择后台角色" style="width: 100%; margin: 12px 0"
        @change="allocationRoleChanged">
        <el-option v-for="role in allocationRoles" :key="role.id" :value="role.id"
          :label="role.roleName + '（' + dataScopeLabel(role.dataScope) + '）'" />
      </el-select>
      <el-tree ref="allocationTree" :data="orgTree" :props="{ label: 'name' }" node-key="id" show-checkbox
        :check-strictly="true" @check="allocationPreview = []" />
      <p class="dialog-hint">{{ allocationHint }}</p>
      <div class="allocation-org-actions">
        <el-button size="small" :disabled="!allocationRoleId || !orgs.length"
          @click="selectAllAllocationOrgs">全选{{ allocationOrgTypeLabel }}</el-button>
        <el-button size="small" :disabled="!allocationRoleId" @click="preview">预览所选机构</el-button>
      </div>
      <el-table v-if="allocationPreview.length" :data="allocationPreview" size="mini" max-height="220">
        <el-table-column prop="orgName" label="机构" />
        <el-table-column prop="roleName" label="后台角色" width="130" />
        <el-table-column prop="username" label="登录账号" />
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
        <el-table-column prop="roleName" label="后台角色" width="130" />
        <el-table-column prop="expiresAt" label="凭据到期时间" min-width="170" />
        <el-table-column label="操作" width="150"><template #default="{ row }">
          <el-button v-permission="'system:user:download'" type="text"
            :disabled="!row.credentialsAvailable" @click="downloadCredentials(row)">下载初始密码</el-button>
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
 * 三个后端约定（改之前先看）：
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
  pageSysUsers, createSysUser, updateSysUser, updateSysUserStatus, resetSysUserPassword,
  batchDeleteSysUsers, listOrgs, previewAllocation, allocateAccounts, allocationHistory,
  syncSchoolOrganizations as syncSchoolOrganizationsApi, schoolAccountExportUrl,
  cityAccountExportUrl, countyAccountExportUrl,
  startAdminLoginSnapshotSync, getAdminLoginSnapshotSyncTask
} from '@/api/sysUser'
import { protectedDownload } from '@/utils/protectedDownload'
import { displayErrorMessage, safeUserMessage } from '@shared/errorMessages.mjs'
import { listEnabledRoles } from '@/api/rbac'
import { normalizeOrgSelection } from '@/utils/orgSelection.mjs'
import { activeOrgIdsByType, allocationOrgTypeLabel, resolveAllocationOrgType } from '@/utils/allocationTargets.mjs'

export default {
  name: 'SysUserManageView',

  components: { PageHeader, ProTable, FormDialog, StatusTag, ConfirmButton },

  data () {
    return {
      loading: false,
      saving: false,
      rows: [],
      total: 0,
      page: 1,
      pageSize: 10,
      assignedSchoolCount: 0,
      pageRequestSequence: 0,
      formOpen: false,
      isEdit: false,
      selectedRows: [], credentialOpen: false,
      orgSyncing: false,
      syncing: false,
      syncTask: null,
      syncPolling: false,
      credentialInfo: { username: '', initialPassword: '' },
      orgs: [], selectedOrg: null, orgFilter: '', accountFilter: '',
      roles: [],
      allocationOpen: false, allocationPreview: [], allocating: false, allocationRequest: null, allocationRoleId: null,
      historyOpen: false, history: [],
      actionVisible: false, actionRow: null,   // 手机端底部操作菜单

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      form: this.emptyForm()
    }
  },

  computed: {
    syncButtonText () {
      if (!this.syncing) return '同步全部账号'
      if (this.syncTask && this.syncTask.progress != null) {
        return `后台同步中 ${this.syncTask.progress}%`
      }
      return '正在提交同步任务…'
    },
    selectedRole () { return this.roles.find(role => role.id === this.form.roleId) },
    formRoles () { return this.roles.filter(role => !role.superAdmin) },
    allocationRoles () { return this.roles.filter(role => role.dataScope !== 1) },
    allocationOrgType () {
      return resolveAllocationOrgType(this.roles.find(role => role.id === this.allocationRoleId))
    },
    allocationOrgTypeLabel () { return allocationOrgTypeLabel(this.allocationOrgType) },
    allocationHint () {
      return this.allocationOrgType === 'school'
        ? '学校管理员按学校生成账号；勾选市州或区县只表示范围根节点，提交时会展开为范围内全部学校。'
        : `按勾选的${this.allocationOrgTypeLabel}机构逐个生成账号，不会展开到学校。`
    },
    orgRequired () { return this.selectedRole && this.selectedRole.dataScope !== 1 },
    orgOptions () {
      const available = this.orgs.filter(org => org.status === 1)
      return this.isSchoolRole(this.selectedRole)
        ? available.filter(org => org.type === 'school')
        : available
    },
    /** 只有学校节点需要学校管理员账号；省市县只是机构树层级，不参与分配统计。 */
    schoolOrgs () { return this.orgs.filter(org => org.type === 'school') },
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
    /** 手机端默认展开机构树第一级，让左侧卡片直接显示市州、不留大片空白；电脑端保持折叠习惯 */
    defaultExpandedOrgKeys () {
      return this.narrowScreen ? this.orgTree.map(node => node.id) : []
    },
    rules () {
      return {
        roleId: [{ required: true, message: '请选择后台角色', trigger: 'change' }],
        orgId: [{ validator: (rule, value, done) => done(this.orgRequired && !value
          ? new Error('请选择所属机构') : undefined), trigger: 'change' }]
      }
    }
  },

  created () {
    this.loadData()
  },

  watch: { orgFilter (value) { this.$refs.orgTree?.filter(value) } },

  methods: {
    /** 手机端「更多」下拉：按 command 转到原有按钮方法，逻辑不重复 */
    handleMoreCommand (command) {
      const map = {
        syncOrg: this.syncSchoolOrganizations,
        syncAll: this.syncToRedis,
        batchDelete: this.batchDelete,
        exportSchool: this.exportSchoolAccounts,
        exportCounty: this.exportCountyAccounts,
        exportCity: this.exportCityAccounts,
        allocate: this.openAllocation,
        history: this.openHistory
      }
      const fn = map[command]
      if (fn) fn()
    },

    /** 手机端底部操作菜单：先关菜单再调原方法 */
    openActions (row) {
      this.actionRow = row
      this.actionVisible = true
    },
    doActionEdit () {
      const row = this.actionRow
      this.actionVisible = false
      if (row) this.openEdit(row)
    },
    doActionReset () {
      const row = this.actionRow
      this.actionVisible = false
      if (row) this.resetPassword(row)
    },
    doActionToggle () {
      const row = this.actionRow
      this.actionVisible = false
      if (row) this.toggleStatus(row)
    },

    openAllocation () {
      this.allocationOpen = true
      this.allocationPreview = []
      this.allocationRequest = null
      this.allocationRoleId = null
      this.$nextTick(() => {
        if (this.$refs.allocationTree) this.$refs.allocationTree.setCheckedKeys([])
      })
    },
    allocationRoleChanged () {
      this.allocationPreview = []
      this.$nextTick(() => {
        if (this.$refs.allocationTree) this.$refs.allocationTree.setCheckedKeys([])
      })
    },
    selectAllAllocationOrgs () {
      this.$refs.allocationTree.setCheckedKeys(activeOrgIdsByType(this.orgs, this.allocationOrgType))
      this.allocationPreview = []
    },
    async preview () {
      if (!this.allocationRoleId) { this.$message.warning('请先选择人员类型'); return }
      const ids = normalizeOrgSelection(this.orgs, this.$refs.allocationTree.getCheckedKeys())
      if (!ids.length) { this.$message.warning('请至少选择一个机构'); return }
      const random = new Uint32Array(4)
      crypto.getRandomValues(random)
      this.allocationRequest = {
        orgIds: ids,
        roleId: this.allocationRoleId,
        requestId: Array.from(random, n => n.toString(16).padStart(8, '0')).join('')
      }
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
      } catch (error) { if (error instanceof Error) this.$message.error(displayErrorMessage(error, '下载失败，请稍后重试')) }
    },
    emptyForm () {
      return { id: null, realName: '', roleId: null, orgId: null }
    },

    dataScopeLabel (scope) {
      return ({ 1: '全部机构', 2: '指定机构子树', 3: '仅本机构', 4: '本机构及下级' })[scope] || '未配置'
    },
    isSchoolRole (role) {
      return role && role.roleKey === 'school_admin'
    },

    async loadData () {
      const sequence = ++this.pageRequestSequence
      this.loading = true
      try {
        const [result, orgs, roles] = await Promise.all([
          pageSysUsers(this.pageParams()), listOrgs(), listEnabledRoles()
        ])
        if (sequence !== this.pageRequestSequence) return
        this.orgs = orgs || []
        this.roles = roles || []
        this.applyPage(result)
      } catch (e) {
        if (sequence !== this.pageRequestSequence) return
        // request.js 的拦截器已经弹过错误提示，这里只保证页面不崩
        this.rows = []
      } finally {
        if (sequence === this.pageRequestSequence) this.loading = false
      }
    },

    pageParams () {
      const params = { page: this.page, size: this.pageSize }
      if (this.selectedOrg) params.orgId = this.selectedOrg
      if (this.accountFilter.trim()) params.keyword = this.accountFilter.trim()
      return params
    },

    applyPage (result) {
      this.rows = Array.isArray(result && result.list) ? result.list : []
      this.total = Number(result && result.total) || 0
      this.page = Number(result && result.page) || this.page
      this.pageSize = Number(result && result.size) || this.pageSize
      this.assignedSchoolCount = Number(result && result.assignedSchoolCount) || 0
      this.selectedRows = []
      this.$nextTick(() => {
        if (this.$refs.accountTable) this.$refs.accountTable.clearSelection()
      })
    },

    async loadPage () {
      const sequence = ++this.pageRequestSequence
      this.loading = true
      try {
        const result = await pageSysUsers(this.pageParams())
        if (sequence !== this.pageRequestSequence) return
        this.applyPage(result)
      } catch (e) {
        if (sequence !== this.pageRequestSequence) return
        this.rows = []
        this.total = 0
      } finally {
        if (sequence === this.pageRequestSequence) this.loading = false
      }
    },

    selectAllAccounts () {
      this.selectedOrg = null
      this.page = 1
      this.loadPage()
    },

    selectOrg (node) {
      this.selectedOrg = node.id
      this.page = 1
      this.loadPage()
    },

    scheduleAccountSearch () {
      window.clearTimeout(this.accountSearchTimer)
      this.accountSearchTimer = window.setTimeout(() => {
        this.page = 1
        this.loadPage()
      }, 300)
    },

    handlePageChange (page) {
      this.page = page
      this.loadPage()
    },

    handlePageSizeChange (pageSize) {
      this.page = 1
      this.pageSize = pageSize
      this.loadPage()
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
        realName: row.realName || '',
        roleId: row.roleId,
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
            roleId: this.form.roleId,
            orgId: this.orgRequired ? this.form.orgId : null
          })
          this.$message.success('已保存修改')
        } else {
          const result = await createSysUser({
            realName: this.form.realName,
            roleId: this.form.roleId,
            orgId: this.orgRequired ? this.form.orgId : null
          })
          this.credentialInfo = result
          this.credentialOpen = true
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
    },

    canSelectAccount (row) {
      // 超级管理员和初始化脚本内置的默认普通管理员都不允许批量操作。
      return row.roleKey !== 'super_admin' && row.username !== '6103634496'
    },

    /** 与名单管理一致：提交后台任务后轮询进度，不阻塞页面其他操作。 */
    async syncToRedis () {
      if (this.syncing) return
      this.syncing = true
      this.syncPolling = true
      this.syncTask = null
      try {
        const task = await startAdminLoginSnapshotSync()
        this.syncTask = task
        if (task.status === 'RUNNING') {
          this.$message.info('已有后台账号同步任务在运行，正在接入进度')
        } else {
          this.$message.info('全部后台账号同步任务已转到后台执行，可继续使用其他功能')
        }

        const finalTask = await this.waitForSyncTask(task)
        if (!finalTask) return
        const seconds = finalTask.startedAt && finalTask.finishedAt
          ? ((finalTask.finishedAt - finalTask.startedAt) / 1000).toFixed(1)
          : null
        if (finalTask.status === 'SUCCESS') {
          this.$message.success(`全部后台账号同步完成：写入 ${finalTask.cached || 0} 条，扫描 ${finalTask.scanned || 0} 行${seconds ? `，用时 ${seconds} 秒` : ''}`)
        } else {
          this.$message.warning(safeUserMessage(finalTask.message, '同步失败，请重新执行；登录会回查数据库'))
        }
      } catch (e) {
        this.$message.warning('同步全部账号未完成，可稍后重试；登录会回查数据库')
      } finally {
        this.syncPolling = false
        this.syncing = false
      }
    },

    async waitForSyncTask (initialTask) {
      let task = initialTask
      while (this.syncPolling && !this.isSyncTaskFinished(task)) {
        await new Promise(resolve => setTimeout(resolve, 1000))
        if (!this.syncPolling) return null
        task = await getAdminLoginSnapshotSyncTask(task.taskId)
        this.syncTask = task
      }
      return task
    },

    isSyncTaskFinished (task) {
      return task && (task.status === 'SUCCESS' || task.status === 'FAILED')
    },

    async syncSchoolOrganizations () {
      try {
        await this.$confirm('将从用户表重新统计省、市、区县、学校，并替换 sys_org 现有机构。'
          + '如有账号或角色仍绑定将被删除的机构，同步会被拒绝。是否继续？',
        '同步学校信息', { type: 'warning', confirmButtonText: '开始同步' })
      } catch (e) {
        return
      }
      this.orgSyncing = true
      try {
        const result = await syncSchoolOrganizationsApi()
        await this.loadData()
        this.$message.success('同步完成：' + result.cityCount + ' 个市州、'
          + result.countyCount + ' 个区县、' + result.schoolCount + ' 所学校')
      } finally {
        this.orgSyncing = false
      }
    },

    async batchDelete () {
      if (!this.selectedRows.length) return
      const names = this.selectedRows.slice(0, 5).map(row => row.username).join('、')
      const suffix = this.selectedRows.length > 5 ? ' 等' : ''
      try {
        await this.$confirm('确定删除 ' + this.selectedRows.length + ' 个账号：' + names + suffix + '？删除后不可恢复。',
          '批量删除账号', { type: 'warning' })
      } catch (e) {
        return
      }
      const result = await batchDeleteSysUsers(this.selectedRows.map(row => row.id))
      this.$message.success('已删除 ' + result + ' 个账号')
      await this.loadData()
    },

    exportSchoolAccounts () {
      return this.exportAccounts(schoolAccountExportUrl, '学校管理员账号.xlsx')
    },

    exportCountyAccounts () {
      return this.exportAccounts(countyAccountExportUrl, '区县管理员账号.xlsx')
    },

    exportCityAccounts () {
      return this.exportAccounts(cityAccountExportUrl, '市管理员账号.xlsx')
    },

    async exportAccounts (url, filename) {
      try {
        await protectedDownload(url, filename)
      } catch (error) {
        if (error instanceof Error) this.$message.error(displayErrorMessage(error, '下载失败，请稍后重试'))
      }
    }
  },

  beforeDestroy () {
    this.pageRequestSequence += 1
    this.syncPolling = false
    window.clearTimeout(this.accountSearchTimer)
  }
}
</script>

<style scoped>
.sys-user {
  padding-bottom: 16px;
}
.account-layout { display: flex; gap: 16px; margin-top: 16px; }
.allocation-org-actions { display: flex; gap: 8px; }
.org-sidebar { flex: 0 0 230px; background: white; padding: 12px; max-height: 700px; overflow: auto; }
.account-table { flex: 1; min-width: 0; }
.sys-user ::v-deep .page-header { flex-wrap: wrap; }
.sys-user ::v-deep .page-header__main { flex: 1; min-width: 280px; }
.sys-user ::v-deep .page-header__actions { flex-wrap: wrap; }
.sys-user ::v-deep .el-dialog {
  max-width: calc(100vw - 32px);
}
@media (max-width: 1100px) {
  .account-layout { display: block; }
  .org-sidebar { max-height: 220px; margin-bottom: 16px; }
}
/* 手机端底部操作菜单：整行大按钮 + 44px 触摸热区，间距用 margin 不用 gap */
.su-action-sheet__head { padding: 18px 20px 4px; text-align: center; }
.su-action-sheet__title { font-size: 15px; font-weight: 600; color: #303133; }
.su-action-sheet__sub { margin-top: 6px; font-size: 12px; color: #909399; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.su-action-sheet__body { padding: 8px 20px calc(16px + env(safe-area-inset-bottom)); }
.su-action-sheet__btn.el-button { display: block; width: 100%; height: 44px; margin: 0 0 12px; font-size: 15px; }
.su-action-sheet__btn.el-button:last-child { margin-bottom: 0; }
.su-action-sheet__cancel.el-button { color: #606266; }
/* 手机端页头：标题与「新增/更多」按钮同排，机构侧栏卡片不要太高 */
@media (max-width: 768px) {
  .sys-user ::v-deep .page-header__actions { gap: 8px; flex-wrap: nowrap; }
  .org-sidebar { max-height: 200px; }
  /* 手机端操作列：按钮左右留足内边距，"操作"两字横排完整显示不截断 */
  .su-op-col .cell { padding-left: 1px; padding-right: 1px; }
  .sys-user ::v-deep .su-op-head .cell { padding-left: 0; padding-right: 0; white-space: nowrap; }
  .su-op-btn.el-button { padding-left: 8px; padding-right: 8px; white-space: nowrap; }
}
</style>
