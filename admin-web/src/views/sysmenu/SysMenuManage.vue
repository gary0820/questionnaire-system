<template>
  <div class="menu-page">
    <page-header title="菜单管理">
      <template #actions>
        <el-button v-permission="'system:menu:add'" size="small" type="primary" icon="el-icon-plus" @click="openCreate()">新增菜单</el-button>
      </template>
    </page-header>

    <pro-table :data="menus" :loading="loading" :show-pager="false" row-key="id" default-expand-all
      :tree-props="{ children: 'children' }" empty-text="暂无菜单">
      <el-table-column prop="name" label="菜单名称" min-width="220" />
      <el-table-column label="类型" width="80">
        <template #default="{ row }">
          <el-tag size="mini" :type="row.type === 'F' ? 'info' : row.type === 'M' ? 'warning' : ''">{{ typeLabel(row.type) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!narrowScreen" prop="path" label="路由路径" min-width="160" />
      <el-table-column v-if="!narrowScreen" prop="component" label="组件" min-width="170" />
      <el-table-column v-if="!narrowScreen" prop="permission" label="权限标识" min-width="210" />
      <el-table-column v-if="!narrowScreen" prop="sortNo" label="排序" width="70" />
      <el-table-column label="状态" width="80">
        <template #default="{ row }">
          <el-tag size="mini" :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="190" fixed="right" align="center">
        <template #default="{ row }">
          <el-button v-if="row.type !== 'F'" v-permission="'system:menu:add'" type="text" size="mini" @click="openCreate(row)">新增下级</el-button>
          <el-button v-permission="'system:menu:edit'" type="text" size="mini" @click="openEdit(row)">编辑</el-button>
          <el-button v-permission="'system:menu:remove'" type="text" size="mini" class="danger-link" @click="remove(row)">删除</el-button>
        </template>
      </el-table-column>
    </pro-table>

    <form-dialog :visible.sync="dialogOpen" :title="editing ? '编辑菜单' : '新增菜单'"
      :model="form" :rules="rules" :loading="saving" width="620px" @submit="save">
      <el-form-item label="上级菜单">
        <el-select v-model="form.parentId" clearable filterable placeholder="顶级菜单" style="width: 100%">
          <el-option v-for="item in parentOptions" :key="item.id" :value="item.id"
            :label="item.indent + item.name" :disabled="item.id === form.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="菜单类型" prop="menuType">
        <el-radio-group v-model="form.menuType">
          <el-radio label="M">目录</el-radio>
          <el-radio label="C">路由</el-radio>
          <el-radio label="F">按钮</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="菜单名称" prop="menuName">
        <el-input v-model="form.menuName" maxlength="64" />
      </el-form-item>
      <el-form-item v-if="form.menuType !== 'F'" label="路由路径" prop="path">
        <el-input v-model="form.path" placeholder="相对路径，如 questionnaire；首页使用空字符串" />
      </el-form-item>
      <el-form-item v-if="form.menuType === 'C'" label="组件" prop="component">
        <el-select v-model="form.component" filterable style="width: 100%">
          <el-option v-for="item in components" :key="item" :value="item" :label="item" />
        </el-select>
      </el-form-item>
      <el-form-item label="权限标识" prop="permission">
        <el-input v-model="form.permission" :disabled="form.menuType === 'M'"
          placeholder="例如 survey:question:edit" />
      </el-form-item>
      <el-form-item v-if="form.menuType !== 'F'" label="图标">
        <el-input v-model="form.icon" placeholder="Element UI 图标类名" />
      </el-form-item>
      <el-form-item label="排序号">
        <el-input-number v-model="form.sortNo" :min="0" :max="9999" />
      </el-form-item>
      <el-form-item v-if="form.menuType !== 'F'" label="是否显示">
        <el-switch v-model="form.visible" :active-value="1" :inactive-value="0" />
      </el-form-item>
      <el-form-item label="状态">
        <el-radio-group v-model="form.status">
          <el-radio :label="1">启用</el-radio>
          <el-radio :label="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </form-dialog>
  </div>
</template>

<script>
import PageHeader from '@/components/base/PageHeader.vue'
import ProTable from '@/components/base/ProTable.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import { listSystemMenus, createSystemMenu, updateSystemMenu, deleteSystemMenu } from '@/api/rbac'

const COMPONENTS = [
  'Home', 'QuestionnaireManage', 'QuestionManage', 'RuleManage', 'RoleManage',
  'RosterManage', 'AnswerManage', 'AnswerSpool', 'SysUserManage', 'SysRoleManage', 'SysMenuManage'
]

export default {
  name: 'SysMenuManage',
  components: { PageHeader, ProTable, FormDialog },
  data () {
    return {
      loading: false,
      saving: false,
      menus: [],
      dialogOpen: false,
      editing: false,
      components: COMPONENTS,
      form: this.emptyForm(),
      rules: {
        menuName: [{ required: true, message: '请输入菜单名称', trigger: 'blur' }],
        menuType: [{ required: true, message: '请选择菜单类型', trigger: 'change' }],
        path: [{ validator: (rule, value, done) => done(this.form.menuType !== 'F' && value == null
          ? new Error('请输入路由路径') : undefined), trigger: 'blur' }],
        component: [{ validator: (rule, value, done) => done(this.form.menuType === 'C' && !value
          ? new Error('请选择组件') : undefined), trigger: 'change' }]
      }
    }
  },
  computed: {
    flatMenus () {
      const rows = []
      const walk = (items, depth = 0) => (items || []).forEach(item => {
        rows.push({ ...item, indent: '　'.repeat(depth) + '└ ' })
        walk(item.children, depth + 1)
      })
      walk(this.menus)
      return rows
    },
    parentOptions () { return this.flatMenus.filter(item => item.type !== 'F') }
  },
  created () { this.load() },
  methods: {
    emptyForm () {
      return { id: null, parentId: null, menuName: '', menuType: 'C', path: '', component: '',
        permission: '', icon: '', sortNo: 10, visible: 1, status: 1 }
    },
    typeLabel (type) { return ({ M: '目录', C: '路由', F: '按钮' })[type] || type },
    async load () {
      this.loading = true
      try { this.menus = await listSystemMenus() || [] } finally { this.loading = false }
    },
    openCreate (parent) {
      this.editing = false
      this.form = this.emptyForm()
      this.form.parentId = parent ? parent.id : null
      this.dialogOpen = true
    },
    openEdit (row) {
      this.editing = true
      this.form = {
        id: row.id, parentId: row.parentId, menuName: row.name, menuType: row.type,
        path: row.path || '', component: row.component || '', permission: row.permission || '',
        icon: row.icon || '', sortNo: row.sortNo || 0, visible: row.visible == null ? 1 : row.visible,
        status: row.status == null ? 1 : row.status
      }
      this.dialogOpen = true
    },
    async save () {
      this.saving = true
      try {
        const payload = {
          parentId: this.form.parentId, menuName: this.form.menuName, menuType: this.form.menuType,
          path: this.form.menuType === 'F' ? null : this.form.path,
          component: this.form.menuType === 'C' ? this.form.component : null,
          permission: this.form.permission || null, icon: this.form.icon || null,
          sortNo: this.form.sortNo, visible: this.form.visible, status: this.form.status
        }
        if (this.editing) await updateSystemMenu(this.form.id, payload)
        else await createSystemMenu(payload)
        this.dialogOpen = false
        this.$message.success('菜单已保存，相关账号需重新登录')
        await this.load()
      } finally { this.saving = false }
    },
    async remove (row) {
      try {
        await this.$confirm('删除后关联角色将失去该菜单或按钮权限。确定删除？', '删除菜单', { type: 'warning' })
      } catch (e) { return }
      await deleteSystemMenu(row.id)
      this.$message.success('菜单已删除')
      await this.load()
    }
  }
}
</script>

<style scoped>
.menu-page { padding-bottom: 16px; }
.danger-link { color: #f56c6c; }
</style>
