<template>
  <div class="roster">
    <page-header title="名单管理">
      <template #actions>
        <el-button v-permission="'survey:roster:import'" size="small" icon="el-icon-upload2" @click="importOpen = true">批量导入</el-button>
        <el-button v-permission="'survey:roster:import'" size="small" @click="schoolIdImportOpen = true">补录学校ID</el-button>
        <el-button v-permission="'survey:roster:sync'" size="small" icon="el-icon-refresh" :loading="syncing" @click="syncToRedis">{{ syncButtonText }}</el-button>
        <el-button v-permission="'survey:roster:add'" size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增</el-button>
      </template>
    </page-header>

    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="姓名前缀" style="width: 150px" clearable />
      </el-form-item>
      <el-form-item label="账号">
        <el-input v-model="query.username" size="small" placeholder="学号 / 教师编号" style="width: 170px" clearable />
      </el-form-item>
      <el-form-item label="角色">
        <role-select v-model="query.roleId" :roles="roles" :loading="roleLoading"
          placeholder="全部" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="学校">
        <el-input v-model="query.schoolName" size="small" placeholder="学校名前缀" style="width: 180px" clearable />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" size="small" placeholder="全部" clearable style="width: 120px">
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
    </query-bar>

    <pro-table
      :data="rows"
      :loading="loading"
      :total="total"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="id"
      selection
      @selection-change="onSelectionChange"
    >
      <template #toolbar>
        <div class="roster__bar">
          <span class="roster__count">
            共 {{ total }} 人
            <span v-if="selectedRows.length">· 已选 {{ selectedRows.length }} 人</span>
          </span>
          <div class="roster__bar-actions">
            <confirm-button
              v-permission="'survey:roster:status'"
              text="批量停用"
              type="warning"
              :disabled="!selectedRows.length"
              :message="'将停用选中的 ' + selectedRows.length + ' 个账号，停用后不能登录但答卷保留。'"
              @confirm="batchDisable"
            />
          </div>
        </div>
      </template>

      <el-table-column prop="username" label="账号" min-width="130" />
      <el-table-column prop="realName" label="姓名" width="100" />
      <el-table-column label="角色" width="110">
        <template #default="{ row }">{{ row.roleName || roleName(row.roleId) }}</template>
      </el-table-column>
      <el-table-column prop="schoolName" label="学校" min-width="200" show-overflow-tooltip />
      <el-table-column v-if="!narrowScreen" prop="schoolId" label="学校ID" min-width="130" show-overflow-tooltip />
      <el-table-column v-if="!narrowScreen" label="地区" width="150">
        <template #default="{ row }">{{ row.city }}{{ row.county ? ' / ' + row.county : '' }}</template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" prop="grade" label="年级" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="215" align="center">
        <template #default="{ row }">
          <el-button v-permission="'survey:roster:edit'" type="text" size="mini" @click="openEdit(row)">编辑</el-button>
          <el-button v-permission="'survey:roster:reset'" type="text" size="mini" @click="resetPassword(row)">重置密码</el-button>
          <confirm-button
            v-permission="'survey:roster:status'"
            :text="row.status === 1 ? '停用' : '启用'"
            :message="row.status === 1
              ? '停用后该账号无法登录，已提交答卷保留。'
              : '启用后该账号可以重新登录答题。'"
            @confirm="toggleStatus(row)"
          />
        </template>
      </el-table-column>
    </pro-table>

    <!-- 新增 / 编辑 -->
    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑答卷者' : '新增答卷者'"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="600px"
      @submit="save"
    >
      <!-- 必须用 @input 接：UserForm 是 v-model 风格（$emit('input', 新对象)），
           写成 :value.sync 等于在等 update:value 事件，form 永远收不到输入，
           受控的 el-input 会把每个字符立刻回滚 —— 表现就是"啥都改不了" -->
      <user-form :value="form" :roles="roles" :areas="areas" :is-edit="isEdit" @input="form = $event" />
    </form-dialog>

    <!-- 批量导入：浏览器流式读 CSV、分批 POST 行数组，不把文件传给后端 -->
    <import-dialog
      ref="importDlg"
      :visible.sync="importOpen"
      title="导入名单"
      accept=".csv"
      :max-size="50"
      show-template
      hint="账号为唯一键，重复导入覆盖同账号（不动密码与启停状态）"
      :loading="importing"
      @download-template="downloadRosterTemplate"
      @upload="doImport"
    />
    <import-dialog
      ref="schoolIdImportDlg"
      :visible.sync="schoolIdImportOpen"
      title="补录学校ID"
      accept=".csv"
      :max-size="50"
      show-template
      hint="CSV 填写账号和原始学校ID，只更新学校ID；请将编码列设为文本以保留前导零。"
      :loading="schoolIdImporting"
      @download-template="downloadSchoolIdTemplate"
      @upload="doSchoolIdImport"
    />
  </div>
</template>

<script>
/**
 * 名单管理
 *
 * 后端接口全部就绪：page / create / update / status / resetPassword / import。
 *
 * ⛔ 没有「删除」按钮，也永远不要加：answer.user_id 会变孤儿，统计漏人。
 *    停用是软删（status=0），已交答卷全部保留，且后端会顺带吊销该账号的会话。
 *
 * 两个关于后端能力的适配（很重要，改之前先看）：
 *   1. keyword 是「username 模糊 OR real_name 模糊」，所以页面上「账号」和「姓名」
 *      两个输入框都映射到同一个 keyword（账号优先）—— 不能同时生效。
 *   2. status 的 0 是合法筛选值，不能写成 if (q.status) 判断，
 *      否则「筛停用的人」永远筛不出来（见 buildParams）。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import QueryBar from '@/components/base/QueryBar.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import ImportDialog from '@/components/base/ImportDialog.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import ConfirmButton from '@/components/base/ConfirmButton.vue'
import UserForm from '@/components/biz/UserForm.vue'
import RoleSelect from '@/components/biz/RoleSelect.vue'

import {
  pageUser, createUser, importRows, importSchoolIds, updateUser, updateUserStatus,
  resetUserPassword, startLoginSnapshotSync, getLoginSnapshotSyncTask,
  rosterImportTemplateUrl, schoolIdImportTemplateUrl
} from '@/api/user'
import { listRoleOptions } from '@/api/role'
import { readExamineeCsv, parseExamineeImportLine, parseSchoolIdImportLine } from '@/utils/examineeImport'
import { AREA_OPTIONS } from '@/utils/areas'
import { protectedDownload } from '@/utils/protectedDownload'
import { displayErrorMessage, safeUserMessage } from '@shared/errorMessages.mjs'

export default {
  name: 'RosterManageView',

  components: {
    PageHeader, QueryBar, ProTable, FormDialog, ImportDialog,
    StatusTag, ConfirmButton, UserForm, RoleSelect
  },

  data () {
    return {
      loading: false,
      roleLoading: false,
      saving: false,
      importing: false,
      schoolIdImporting: false,
      schoolIdErrorFileUrl: '',
      /** 登录快照异步任务运行中：按钮显示进度并挡住重复提交 */
      syncing: false,
      /** 最近一次/当前同步任务，由后台任务状态接口轮询更新 */
      syncTask: null,
      /** 页面销毁后停止轮询；后台任务本身仍会继续执行 */
      syncPolling: false,
      formOpen: false,
      importOpen: false,
      schoolIdImportOpen: false,
      isEdit: false,

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      page: 1,
      pageSize: 10,
      total: 0,
      selectedRows: [],

      query: { realName: '', username: '', roleId: null, schoolName: '', status: '' },

      /** 角色下拉数据：GET /api/role/options（后端只返回启用角色） */
      roles: [],

      // TODO 接行政区划接口（或从后端字典取），见 utils/areas.js 的说明
      areas: AREA_OPTIONS,

      /** 当前页数据（服务端分页，不再是本地假数据） */
      rows: [],

      form: this.emptyForm(),
      rules: {
        username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        schoolId: [{ required: true, message: '请输入学校ID', trigger: 'blur' }],
        roleId: [{ required: true, message: '请选择角色', trigger: 'change' }]
      }
    }
  },

  computed: {
    /** 翻页/改每页条数都由 ProTable 通过 .sync 改这两个值，这里只负责监听 */
    pager () {
      return { page: this.page, size: this.pageSize }
    },

    syncButtonText () {
      if (!this.syncing) {
        return '同步到 Redis'
      }
      if (this.syncTask && this.syncTask.progress != null) {
        return `后台同步中 ${this.syncTask.progress}%`
      }
      return '正在提交同步任务…'
    }
  },

  watch: {
    pager () {
      this.loadData()
    }
  },

  created () {
    this.loadData()
    this.loadRoles()
  },

  beforeDestroy () {
    this.syncPolling = false
    if (this.schoolIdErrorFileUrl) URL.revokeObjectURL(this.schoolIdErrorFileUrl)
  },

  methods: {
    downloadRosterTemplate () {
      return this.downloadTemplate(rosterImportTemplateUrl, '名单导入模板.csv')
    },

    downloadSchoolIdTemplate () {
      return this.downloadTemplate(schoolIdImportTemplateUrl, '学校ID补录模板.csv')
    },

    async downloadTemplate (url, filename) {
      try {
        await protectedDownload(url, filename)
      } catch (error) {
        if (error instanceof Error) this.$message.error(displayErrorMessage(error, '模板下载失败，请稍后重试'))
      }
    },

    emptyForm () {
      return {
        // id 只在编辑时有值：新增走 POST，编辑走 PUT /api/user/{id}
        id: null,
        username: '',
        realName: '',
        schoolName: '',
        schoolId: '',
        city: '',
        county: '',
        grade: '',
        roleId: null,
        status: 1,
        password: ''
      }
    },

    roleName (roleId) {
      const role = this.roles.find(item => item.id === roleId)
      return role ? role.name : '—'
    },

    /**
     * 组装分页参数。
     *
     * 后端 keyword 同时模糊 username 和 real_name：
     *   · 只填账号 → keyword = 账号前缀
     *   · 只填姓名 → keyword = 姓名前缀（也可能命中账号前缀相同的人）
     *   · 两个都填 → 只能取账号，姓名被忽略（后端没有分离的两个参数）
     */
    buildParams () {
      const q = this.query
      const params = { page: this.page, size: this.pageSize }
      if (q.roleId) {
        params.roleId = q.roleId
      }
      // 账号和姓名分开传给后端，分别命中唯一索引和姓名前缀索引。
      // 旧后端仍支持 keyword，但合并成 OR 会降低千万级名单的查询效率。
      if (q.username) {
        params.username = q.username
      }
      if (q.realName) {
        params.realName = q.realName
      }
      if (q.schoolName) {
        params.schoolName = q.schoolName
      }
      // 0 是合法筛选值（停用），不能用 if (q.status) 判断，否则筛不到停用的人
      if (q.status === 0 || q.status === 1) {
        params.status = q.status
      }
      return params
    },

    async loadData () {
      this.loading = true
      try {
        const data = await pageUser(this.buildParams())
        this.rows = data.list || []
        this.total = data.total || 0
      } catch (e) {
        // request.js 的响应拦截器已经弹过错误提示，这里保底不崩
        this.rows = []
        this.total = 0
      } finally {
        this.loading = false
      }
    },

    /** 角色下拉：只显示启用的（停用角色不该再分给新账号） */
    async loadRoles () {
      this.roleLoading = true
      try {
        const roles = await listRoleOptions()
        this.roles = Array.isArray(roles) ? roles : []
      } catch (e) {
        this.roles = []
      } finally {
        this.roleLoading = false
      }
    },

    /**
     * 重置密码：管理员直接设一个新的，不需要旧密码。
     *
     * 后端明文入库（该账号首次登录成功后升级 BCrypt），并吊销它的全部会话 ——
     * 所以重置完这个人必须重新登录。
     */
    resetPassword (row) {
      this.$prompt('为「' + row.username + '」设置新密码（6~32 位）', '重置密码', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPattern: /^.{6,32}$/,
        inputErrorMessage: '密码长度需在 6~32 位之间'
      }).then(async ({ value }) => {
        await resetUserPassword(row.id, value)
        this.$message.success('密码已重置，该账号需重新登录')
      }).catch(() => {
        // 点「取消」也走这里；接口失败由 request.js 的拦截器统一提示
      })
    },

    onSelectionChange (rows) {
      this.selectedRows = rows
    },

    search () {
      this.page = 1
      this.loadData()
    },

    reset () {
      this.query = { realName: '', username: '', roleId: null, schoolName: '', status: '' }
      this.page = 1
      this.loadData()
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    /** 打开编辑：把这一行回填进表单。账号在表单里是禁用的，改不了 */
    openEdit (row) {
      this.isEdit = true
      this.form = {
        id: row.id,
        username: row.username,
        realName: row.realName || '',
        schoolName: row.schoolName || '',
        schoolId: row.schoolId || '',
        city: row.city || '',
        county: row.county || '',
        grade: row.grade || '',
        roleId: row.roleId,
        status: row.status,
        password: ''
      }
      this.formOpen = true
    },

    /**
     * 保存：新增走 POST /api/user，编辑走 PUT /api/user/{id}。
     *
     * 只挑后端 DTO 认识的字段提交：表单里的 id / status / createTime 不属于入参，
     * 多传虽然会被 Jackson 忽略，但隐式依赖"忽略未知字段"不如显式挑干净。
     *
     * ⚠️ 编辑是"整体覆盖"：后端把没传的字段当成"要清空"，
     * 所以这里必须把资料字段**全带上**（不能只传改动项），否则会把没填的字段清空。
     * password 只在新增时传；编辑时后端会忽略它。
     */
    async save () {
      this.saving = true
      try {
        const payload = {
          username: this.form.username,
          realName: this.form.realName,
          schoolName: this.form.schoolName,
          schoolId: this.form.schoolId,
          city: this.form.city,
          county: this.form.county,
          grade: this.form.grade,
          roleId: this.form.roleId
        }
        if (this.isEdit) {
          await updateUser(this.form.id, payload)
          this.formOpen = false
          this.$message.success('已保存修改')
          this.loadData()
        } else {
          await createUser({ ...payload, password: this.form.password })
          this.formOpen = false
          this.$message.success('已新增：' + this.form.username)
          // 列表按 id 倒序，新记录在第 1 页第一条
          if (this.page === 1) {
            this.loadData()
          } else {
            this.page = 1
          }
        }
      } catch (e) {
        // 错误提示由 request.js 统一弹（如「账号已存在」「所选角色不存在」）
      } finally {
        this.saving = false
      }
    },

    /** 单个启用 / 停用。停用是软删：不能登录，但答卷全部保留 */
    /**
     * 把名单同步成 Redis 登录快照 —— 开考瞬间几十万人同时登录时，省掉每人两次查库。
     *
     * 提交接口立即返回，真正的扫描和写入在 auth 服务后台线程执行；
     * 页面只轮询任务进度，不会因为几十万行名单一直占着请求。
     */
    async syncToRedis () {
      if (this.syncing) return
      this.syncing = true
      this.syncPolling = true
      this.syncTask = null
      try {
        const task = await startLoginSnapshotSync()
        this.syncTask = task
        if (task.status === 'RUNNING') {
          this.$message.info('已有同步任务在后台运行，正在接入进度')
        } else {
          this.$message.info('同步任务已转到后台执行，可继续使用其他功能')
        }

        const finalTask = await this.waitForSyncTask(task)
        if (!finalTask) return
        const seconds = finalTask.startedAt && finalTask.finishedAt
          ? ((finalTask.finishedAt - finalTask.startedAt) / 1000).toFixed(1)
          : null
        if (finalTask.status === 'SUCCESS') {
          this.$message.success(`同步完成：写入 ${finalTask.cached || 0} 条，扫描 ${finalTask.scanned || 0} 行${seconds ? `，用时 ${seconds} 秒` : ''}`)
        } else {
          this.$message.warning(safeUserMessage(finalTask.message, '同步失败，请重新执行；登录暂回查数据库'))
        }
      } catch (e) {
        // 具体 HTTP 错误由 request 拦截器统一弹出
        this.$message.warning('同步任务未完成，可稍后重新点击「同步到 Redis」；登录暂回查数据库')
      } finally {
        this.syncPolling = false
        this.syncing = false
      }
    },

    /** 轮询后台任务；页面离开后停止轮询，但服务端任务会继续跑完。 */
    async waitForSyncTask (initialTask) {
      let task = initialTask
      while (this.syncPolling && !this.isSyncTaskFinished(task)) {
        await new Promise(resolve => setTimeout(resolve, 1000))
        if (!this.syncPolling) return null
        task = await getLoginSnapshotSyncTask(task.taskId)
        this.syncTask = task
      }
      return task
    },

    isSyncTaskFinished (task) {
      return task && (task.status === 'SUCCESS' || task.status === 'FAILED')
    },

    async toggleStatus (row) {
      const next = row.status === 1 ? 0 : 1
      try {
        await updateUserStatus(row.id, next)
        this.$message.success(next === 1 ? '已启用' : '已停用')
        this.loadData()
      } catch (e) {
        // 错误提示由 request.js 统一弹
      }
    },

    /**
     * 批量停用：逐个调 status 接口（后端没有批量口）。
     *
     * 已停用的先过滤掉，避免发一堆无意义的请求；
     * 单条失败不打断循环，最后统一报成功条数。
     */
    async batchDisable () {
      const targets = this.selectedRows.filter(row => row.status === 1)
      if (!targets.length) {
        this.$message.info('选中的账号都已经是停用状态')
        return
      }
      let done = 0
      for (const row of targets) {
        try {
          await updateUserStatus(row.id, 0)
          done += 1
        } catch (e) {
          // 单条失败继续下一条
        }
      }
      this.$message.success(`已停用 ${done} 个账号`)
      this.loadData()
    },

    /** 按账号分批补录学校ID，跨批次检查重复账号。 */
    async doSchoolIdImport (file) {
      this.schoolIdImporting = true
      if (this.schoolIdErrorFileUrl) {
        URL.revokeObjectURL(this.schoolIdErrorFileUrl)
        this.schoolIdErrorFileUrl = ''
      }
      const stat = { total: 0, updated: 0, skipped: 0, failed: 0 }
      const errors = []
      const seen = new Map()
      let batch = []
      let lastLine = 0
      const flush = async () => {
        if (!batch.length) return
        const rows = batch
        batch = []
        const result = await importSchoolIds(rows)
        stat.updated += result.updated || 0
        stat.skipped += result.skipped || 0
        stat.failed += (result.errors || []).length
        errors.push(...(result.errors || []))
      }
      const makeErrorFile = () => {
        if (!errors.length) return ''
        const escape = value => {
          let text = String(value == null ? '' : value)
          if (/^[=+\-@\t\r]/.test(text)) text = "'" + text
          return '"' + text.replace(/"/g, '""') + '"'
        }
        const lines = errors.map(error => [error.lineNo, error.username, error.reason].map(escape).join(','))
        const csv = '\uFEFF行号,账号,失败原因\r\n' + lines.join('\r\n')
        this.schoolIdErrorFileUrl = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
        return this.schoolIdErrorFileUrl
      }
      try {
        await readExamineeCsv(file, async (line, lineNo) => {
          lastLine = lineNo
          let row
          try {
            row = parseSchoolIdImportLine(line, lineNo)
          } catch (error) {
            stat.total += 1
            stat.failed += 1
            errors.push({ lineNo, reason: displayErrorMessage(error, '该行数据格式不正确') })
            return
          }
          if (!row) return
          stat.total += 1
          if (seen.has(row.username)) {
            if (seen.get(row.username) === row.schoolId) {
              stat.skipped += 1
            } else {
              stat.failed += 1
              errors.push({ lineNo, username: row.username, reason: '账号重复且学校ID不一致' })
            }
            return
          }
          seen.set(row.username, row.schoolId)
          batch.push(row)
          if (batch.length >= 2000) await flush()
        })
        await flush()
        const summary = `共 ${stat.total} 行：更新 ${stat.updated}、跳过 ${stat.skipped}、失败 ${stat.failed}`
        const detail = errors.slice(0, 5)
          .map(e => `第 ${e.lineNo || '?'} 行${e.username ? `（${e.username}）` : ''}：${safeUserMessage(e.reason, '请检查数据')}`)
          .join('；')
        this.$refs.schoolIdImportDlg.setResult({
          total: stat.total,
          success: stat.updated + stat.skipped,
          failed: stat.failed,
          errorFileUrl: makeErrorFile(),
          errorFileName: '学校ID补录失败明细.csv',
          message: errors.length ? `${summary}。${errors.length > 5 ? '前 5 条失败：' : ''}${detail}` : summary
        })
        if (stat.updated) this.loadData()
      } catch (error) {
        this.$refs.schoolIdImportDlg.setResult({
          total: stat.total,
          success: stat.updated + stat.skipped,
          failed: stat.failed,
          errorFileUrl: makeErrorFile(),
          errorFileName: '学校ID补录失败明细.csv',
          message: `读到第 ${lastLine} 行时中断：${displayErrorMessage(error, '补录失败，请稍后重试')}。已更新的 ${stat.updated} 行不会回滚。`
        })
      } finally {
        this.schoolIdImporting = false
      }
    },

    /** 流式读取名单并分批导入，保留每行的失败原因。 */
    async doImport (file) {
      this.importing = true
      const MAX_BATCH = 2000
      const stat = { total: 0, imported: 0, updated: 0, skipped: 0, failed: 0 }
      const errors = []
      let batch = []
      let lastLine = 0

      // 发一批，把计数累加进 stat；请求异常直接抛给外层 catch
      const flush = async () => {
        if (!batch.length) return
        const rows = batch
        batch = []
        const res = await importRows(rows)
        stat.imported += res.imported || 0
        stat.updated += res.updated || 0
        stat.skipped += res.skipped || 0
        if (res.errors && res.errors.length) {
          stat.failed += res.errors.length
          errors.push(...res.errors)
        }
      }

      try {
        await readExamineeCsv(file, async (line, lineNo) => {
          lastLine = lineNo
          let row
          try {
            row = parseExamineeImportLine(line, lineNo)
          } catch (e) {
            // 格式错的行不进 batch，直接记失败（行号从读取侧拿，报错能指到具体行）
            stat.failed += 1
            errors.push({ lineNo, username: '', reason: displayErrorMessage(e, '该行数据格式不正确') })
            return
          }
          if (!row) return // 空行 / 表头
          stat.total += 1
          batch.push(row)
          if (batch.length >= MAX_BATCH) await flush()
        })
        await flush()

        const summary = `共 ${stat.total} 行：新增 ${stat.imported}、覆盖 ${stat.updated}`
          + (stat.skipped ? `、跳过 ${stat.skipped}` : '')
          + (stat.failed ? `、失败 ${stat.failed}` : '')
        const detail = errors.slice(0, 5)
          .map(e => `第 ${e.lineNo || '?'} 行${e.username ? `（${e.username}）` : ''}：${safeUserMessage(e.reason, '该行处理失败，请检查数据')}`)
          .join('；')

        this.$refs.importDlg.setResult({
          total: stat.total,
          success: stat.imported + stat.updated,
          failed: stat.failed,
          message: errors.length
            ? `${summary}。${errors.length > 5 ? '前 5 条失败：' : ''}${detail}`
            : summary
        })

        if (stat.imported + stat.updated > 0) this.loadData()
      } catch (e) {
        // 某一批请求失败：前面批次已经落库，这里如实说明，别让人以为全没进去
        this.$refs.importDlg.setResult({
          total: stat.total,
          success: stat.imported + stat.updated,
          failed: stat.failed,
          message: `读到第 ${lastLine} 行时中断：${displayErrorMessage(e, '导入失败，请稍后重试')}。`
            + `已写入的 ${stat.imported + stat.updated} 行不会回滚；`
            + '修好问题后重新导入同一份文件即可 —— 已存在的账号只会被覆盖，不会重复。'
        })
      } finally {
        this.importing = false
      }
    }
  }
}
</script>

<style scoped>
.roster__bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.roster__count {
  font-size: 12px;
  color: #909399;
}

.roster__bar-actions {
  display: flex;
  gap: 8px;
}
</style>
