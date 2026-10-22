<template>
  <div class="roster">
    <page-header
      title="名单管理"
      desc="exam_user 决定谁能登录答题，也是完成率统计的分母。停用不删数据，已交的答卷全部保留。"
    >
      <template #actions>
        <el-button size="small" icon="el-icon-upload2" @click="importOpen = true">批量导入</el-button>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增</el-button>
      </template>
    </page-header>

    <!-- 登录凭证缓存：增删改用户 / 重置密码后要同步一次，否则新口令登不上。
         原来在「系统管理」页，随该页取消并入这里 —— 它刷的就是 exam_user 的凭证。 -->
    <sync-redis-panel
      class="roster__sync"
      :count="rows.length"
      :loading="syncing"
      :result="syncResult"
      @sync="doSync"
    />

    <query-bar :loading="loading" @search="search" @reset="reset">
      <el-form-item label="姓名">
        <el-input v-model="query.realName" size="small" placeholder="模糊匹配" style="width: 150px" clearable />
      </el-form-item>
      <el-form-item label="账号">
        <el-input v-model="query.username" size="small" placeholder="学号 / 教师编号" style="width: 170px" clearable />
      </el-form-item>
      <el-form-item label="角色">
        <role-select v-model="query.roleId" :roles="roles" placeholder="全部" clearable style="width: 150px" />
      </el-form-item>
      <el-form-item label="学校">
        <el-input v-model="query.schoolName" size="small" placeholder="学校名称" style="width: 180px" clearable />
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" size="small" placeholder="全部" style="width: 110px" clearable>
          <el-option label="启用" :value="1" />
          <el-option label="停用" :value="0" />
        </el-select>
      </el-form-item>
    </query-bar>

    <pro-table
      :data="pageRows"
      :loading="loading"
      :total="filteredRows.length"
      :page.sync="page"
      :page-size.sync="pageSize"
      row-key="id"
      selection
      @selection-change="onSelectionChange"
    >
      <template #toolbar>
        <div class="roster__bar">
          <span class="roster__count">
            共 {{ filteredRows.length }} 人
            <span v-if="selectedRows.length">· 已选 {{ selectedRows.length }} 人</span>
          </span>
          <div class="roster__bar-actions">
            <confirm-button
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
        <template #default="{ row }">{{ roleName(row.roleId) }}</template>
      </el-table-column>
      <el-table-column prop="schoolName" label="学校" min-width="200" show-overflow-tooltip />
      <el-table-column label="地区" width="150">
        <template #default="{ row }">{{ row.city }}{{ row.county ? ' / ' + row.county : '' }}</template>
      </el-table-column>
      <el-table-column prop="grade" label="年级" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <status-tag :value="row.status" :map="statusMap" />
        </template>
      </el-table-column>
      <el-table-column prop="createTime" label="创建时间" width="165" />
      <el-table-column label="操作" width="150" align="center">
        <template #default="{ row }">
          <el-button type="text" size="mini" @click="openEdit(row)">编辑</el-button>
          <confirm-button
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
      <user-form :value.sync="form" :roles="roles" :areas="areas" :is-edit="isEdit" />
    </form-dialog>

    <!-- 批量导入 -->
    <import-dialog
      ref="importDlg"
      :visible.sync="importOpen"
      title="导入名单"
      template-url="#"
      hint="账号为唯一键，重复导入会覆盖同账号记录"
      :loading="importing"
      @upload="doImport"
    />
  </div>
</template>

<script>
/**
 * 名单管理
 *
 * 这是后台最典型的"列表页"：查询栏 + 表格 + 分页 + 行操作 + 弹窗表单 + 导入。
 * 六个组件拼起来，页面自己只剩「取数 + 过滤 + 保存」三件事。
 *
 * ⚠️ 数据是示例值（auth 服务未实现）。真实接口规划：
 *    GET    /api/user/page?realName=&roleId=&status=&page=&size=
 *    POST   /api/user
 *    PUT    /api/user/{id}
 *    PUT    /api/user/{id}/status
 *    POST   /api/user/import
 *    POST   /api/user/sync-redis          （凭证缓存同步，见顶部 SyncRedisPanel）
 *
 * ⛔ 没有「删除」按钮，也永远不要加：answer.user_id 会变孤儿，统计漏人。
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
import SyncRedisPanel from '@/components/biz/SyncRedisPanel.vue'

export default {
  name: 'RosterManageView',

  components: {
    PageHeader, QueryBar, ProTable, FormDialog, ImportDialog,
    StatusTag, ConfirmButton, UserForm, RoleSelect, SyncRedisPanel
  },

  data () {
    return {
      loading: false,
      saving: false,
      importing: false,
      syncing: false,
      syncResult: null,
      formOpen: false,
      importOpen: false,
      isEdit: false,

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      page: 1,
      pageSize: 10,
      selectedRows: [],

      query: { realName: '', username: '', roleId: null, schoolName: '', status: '' },

      // TODO 接 GET /api/role/list（auth 服务）
      roles: [
        { id: 1, code: 'student_primary', name: '小学学生', status: 1 },
        { id: 2, code: 'student_junior', name: '初中学生', status: 1 },
        { id: 3, code: 'teacher_primary', name: '小学教师', status: 1 },
        { id: 4, code: 'principal_primary', name: '小学校长', status: 1 }
      ],

      // TODO 接行政区划接口（或从后端字典取），不要在前端硬编码编码
      areas: [
        {
          value: '贵阳市', label: '贵阳市',
          children: [
            { value: '南明区', label: '南明区' },
            { value: '云岩区', label: '云岩区' },
            { value: '花溪区', label: '花溪区' }
          ]
        },
        {
          value: '遵义市', label: '遵义市',
          children: [
            { value: '红花岗区', label: '红花岗区' },
            { value: '汇川区', label: '汇川区' }
          ]
        },
        {
          value: '黔东南州', label: '黔东南州',
          children: [{ value: '凯里市', label: '凯里市' }]
        }
      ],

      // TODO 接 GET /api/user/page
      rows: [
        { id: 1, username: '20240101', realName: '张小明', roleId: 1, schoolName: '贵阳市第一实验小学', city: '贵阳市', county: '南明区', grade: '五年级', status: 1, createTime: '2026-10-20 09:12' },
        { id: 2, username: '20240102', realName: '王小雨', roleId: 1, schoolName: '南明区第二小学', city: '贵阳市', county: '南明区', grade: '四年级', status: 1, createTime: '2026-10-20 09:12' },
        { id: 3, username: '20240201', realName: '李思远', roleId: 2, schoolName: '遵义市第十二中学', city: '遵义市', county: '红花岗区', grade: '八年级', status: 1, createTime: '2026-10-20 09:13' },
        { id: 4, username: 'T2024001', realName: '陈老师', roleId: 3, schoolName: '贵阳市第一实验小学', city: '贵阳市', county: '云岩区', grade: '', status: 1, createTime: '2026-10-20 09:15' },
        { id: 5, username: 'P2024001', realName: '刘校长', roleId: 4, schoolName: '凯里市第一小学', city: '黔东南州', county: '凯里市', grade: '', status: 0, createTime: '2026-10-20 09:20' }
      ],

      form: this.emptyForm(),
      rules: {
        username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
        roleId: [{ required: true, message: '请选择角色', trigger: 'change' }]
      }
    }
  },

  computed: {
    filteredRows () {
      const q = this.query
      return this.rows.filter(row => {
        if (q.realName && row.realName.indexOf(q.realName) === -1) return false
        if (q.username && row.username.indexOf(q.username) === -1) return false
        if (q.roleId && row.roleId !== q.roleId) return false
        if (q.schoolName && (row.schoolName || '').indexOf(q.schoolName) === -1) return false
        if (q.status !== '' && q.status !== null && row.status !== q.status) return false
        return true
      })
    },

    pageRows () {
      const start = (this.page - 1) * this.pageSize
      return this.filteredRows.slice(start, start + this.pageSize)
    }
  },

  methods: {
    emptyForm () {
      return {
        username: '',
        realName: '',
        schoolName: '',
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

    onSelectionChange (rows) {
      this.selectedRows = rows
    },

    search () {
      // 本地过滤已经生效，这里只是回到第一页并给个反馈
      this.page = 1
      this.$message.success('已筛选（示例数据，未请求后端）')
    },

    reset () {
      this.query = { realName: '', username: '', roleId: null, schoolName: '', status: '' }
      this.page = 1
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    openEdit (row) {
      this.isEdit = true
      this.form = JSON.parse(JSON.stringify(row))
      this.formOpen = true
    },

    save () {
      this.saving = true
      // 模拟一次请求耗时，让 FormDialog 的 loading 有东西可演
      setTimeout(() => {
        this.saving = false

        if (this.isEdit) {
          const index = this.rows.findIndex(item => item.id === this.form.id)
          if (index > -1) this.rows.splice(index, 1, Object.assign({}, this.form))
        } else {
          const nextId = Math.max.apply(null, this.rows.map(item => item.id)) + 1
          this.rows.unshift(Object.assign({}, this.form, {
            id: nextId,
            createTime: new Date().toISOString().slice(0, 16).replace('T', ' ')
          }))
        }

        this.formOpen = false
        this.$message.success('已保存（本地示例数据，未落库）')
      }, 400)
    },

    toggleStatus (row) {
      row.status = row.status === 1 ? 0 : 1
      this.$message.success('已' + (row.status === 1 ? '启用' : '停用') + '（本地示例数据）')
    },

    batchDisable () {
      this.selectedRows.forEach(row => { row.status = 0 })
      this.$message.success('已停用 ' + this.selectedRows.length + ' 个账号（本地示例数据）')
      this.selectedRows = []
    },

    doImport (file) {
      this.importing = true
      setTimeout(() => {
        this.importing = false
        this.$refs.importDlg.setResult({
          total: 1280,
          success: 1276,
          failed: 4,
          message: '4 行账号重复或为空，已跳过'
        })
      }, 800)
    },

    doSync () {
      this.syncing = true
      setTimeout(() => {
        this.syncing = false
        this.syncResult = {
          synced: this.rows.length,
          durationMs: 128,
          at: new Date().toISOString().slice(0, 19).replace('T', ' ')
        }
      }, 600)
    }
  }
}
</script>

<style scoped>
.roster__sync {
  margin-bottom: 16px;
}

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
