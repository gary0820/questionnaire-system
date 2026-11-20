<template>
  <div class="sys-user">
    <page-header
      title="后台账号"
    >
      <template #actions>
        <!-- 手机端：低频操作收进「更多」，避免多个按钮把页头挤成多行 -->
        <template v-if="narrowScreen">
          <el-dropdown trigger="click" @command="handleMoreCommand">
            <el-button size="small">更多<i class="el-icon-arrow-down el-icon--right" /></el-button>
            <el-dropdown-menu slot="dropdown">
              <el-dropdown-item v-permission="'system:org:sync'" command="syncOrg">同步学校信息</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:sync'" command="syncAll">{{ syncButtonText }}</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:import'" command="importUsers">导入账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:remove'" command="batchDelete" :disabled="!selectedRows.length" divided>批量删除</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportSchool">导出学校账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportCounty">导出区县账号</el-dropdown-item>
              <el-dropdown-item v-permission="'system:user:download'" command="exportCity">导出市账号</el-dropdown-item>
            </el-dropdown-menu>
          </el-dropdown>
        </template>
        <!-- 电脑端：常用维护和三类导出直接展示 -->
        <template v-else>
          <el-button v-permission="'system:org:sync'" size="small" :loading="orgSyncing"
            @click="syncSchoolOrganizations">同步学校信息</el-button>
          <el-button v-permission="'system:user:sync'" size="small" icon="el-icon-refresh"
            :title="'将全部后台账号同步到 Redis'" :loading="syncing"
            @click="syncToRedis">{{ syncButtonText }}</el-button>
          <el-button v-permission="'system:user:import'" size="small" icon="el-icon-upload2"
            @click="openImport">导入账号</el-button>
          <el-button v-permission="'system:user:remove'" size="small" type="danger" plain
            :disabled="!selectedRows.length" @click="batchDelete">批量删除</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportSchoolAccounts">导出学校账号</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportCountyAccounts">导出区县账号</el-button>
          <el-button v-permission="'system:user:download'" size="small"
            @click="exportCityAccounts">导出市账号</el-button>
        </template>
      </template>
    </page-header>

    <el-alert :closable="false" type="info"
      :title="'参测学校 ' + schoolOrgs.length + ' 所；已配置学校管理员 ' + assignedSchoolCount
        + ' 所；未配置 ' + (schoolOrgs.length - assignedSchoolCount) + ' 所。'" />
    <div class="account-layout">
    <aside class="org-sidebar">
      <el-button type="text" @click="selectAllAccounts">全部后台账号</el-button>
      <el-input v-model="orgFilter" size="small" placeholder="搜索机构" clearable />
      <el-tree v-if="orgTree.length" ref="orgTree" :data="orgTree" node-key="id"
        :props="{ label: 'displayName' }" :default-expanded-keys="defaultExpandedOrgKeys"
        :filter-node-method="(value, node) => !value || node.displayName.includes(value)"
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

    <import-dialog
      ref="adminImportDlg"
      :visible.sync="importOpen"
      title="导入后台管理员"
      accept=".xlsx,.xls"
      :max-size="5"
      show-template
      :loading="importing"
      hint="按“管理员类型 + 机构编码”导入；机构编码对应 sys_org.code，已有账号不会覆盖"
      @download-template="downloadImportTemplate"
      @upload="doImport"
    />

    <form-dialog
      :visible.sync="formOpen"
      title="编辑后台账号"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="480px"
      @submit="save"
    >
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
import ImportDialog from '@/components/base/ImportDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'

import {
  pageSysUsers, updateSysUser, updateSysUserStatus, resetSysUserPassword,
  batchDeleteSysUsers, importSysUsers, listOrgs, syncSchoolOrganizations as syncSchoolOrganizationsApi,
  sysUserImportTemplateUrl, schoolAccountExportUrl,
  cityAccountExportUrl, countyAccountExportUrl,
  startAdminLoginSnapshotSync, getAdminLoginSnapshotSyncTask
} from '@/api/sysUser'
import { protectedDownload } from '@/utils/protectedDownload'
import { displayErrorMessage, safeUserMessage } from '@shared/errorMessages.mjs'
import { listEnabledRoles } from '@/api/rbac'

export default {
  name: 'SysUserManageView',

  components: { PageHeader, ProTable, FormDialog, ImportDialog, StatusTag, ConfirmButton },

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
      selectedRows: [],
      orgSyncing: false,
      importing: false,
      importOpen: false,
      syncing: false,
      syncTask: null,
      syncPolling: false,
      orgs: [], selectedOrg: null, orgFilter: '', accountFilter: '',
      roles: [],
      actionVisible: false, actionRow: null,   // 手机端底部操作菜单

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      form: { id: null, realName: '', roleId: null, orgId: null }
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
    orgRequired () { return this.selectedRole && this.selectedRole.dataScope !== 1 },
    orgOptions () {
      const available = this.orgs.filter(org => org.status === 1)
      const expectedType = this.roleOrgType(this.selectedRole)
      return expectedType
        ? available.filter(org => org.type === expectedType)
        : available
    },
    /** 顶部覆盖统计只统计学校节点；市、区县管理员账号不参与该校数统计。 */
    schoolOrgs () { return this.orgs.filter(org => org.type === 'school') },
    orgTree () {
      const nodes = this.orgs.map(org => ({
        ...org,
        children: [],
        displayName: `${org.name} [${org.code}]`
      }))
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
        importUsers: this.openImport,
        batchDelete: this.batchDelete,
        exportSchool: this.exportSchoolAccounts,
        exportCounty: this.exportCountyAccounts,
        exportCity: this.exportCityAccounts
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

    emptyForm () {
      return { id: null, realName: '', roleId: null, orgId: null }
    },
    dataScopeLabel (scope) {
      return ({ 1: '全部机构', 2: '指定机构子树', 3: '仅本机构', 4: '本机构及下级' })[scope] || '未配置'
    },
    roleOrgType (role) {
      return ({ city_admin: 'city', county_admin: 'county', school_admin: 'school' })[role?.roleKey] || ''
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

    openEdit (row) {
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
        // 编辑只传姓名、角色和机构：登录名不可改，密码走重置接口
        await updateSysUser(this.form.id, {
          realName: this.form.realName,
          roleId: this.form.roleId,
          orgId: this.orgRequired ? this.form.orgId : null
        })
        this.$message.success('已保存修改')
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

    openImport () {
      this.importOpen = true
    },

    async downloadImportTemplate () {
      try {
        await protectedDownload(sysUserImportTemplateUrl, '后台管理员导入模板.xlsx')
      } catch (error) {
        if (error instanceof Error) this.$message.error(displayErrorMessage(error, '下载失败，请稍后重试'))
      }
    },

    async doImport (file) {
      this.importing = true
      try {
        const result = await importSysUsers(file)
        this.$refs.adminImportDlg.setResult({
          total: result.total || 0,
          success: result.imported || 0,
          failed: result.failed || 0,
          message: result.message,
          errors: result.errors || []
        })
        await this.loadData()
      } catch (e) {
        // request.js 已统一提示；保持弹窗打开，便于重新选择文件或下载模板
      } finally {
        this.importing = false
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
