<template>
  <div class="role-page">
    <page-header title="角色管理">
      <template #actions>
        <el-button v-permission="'system:role:add'" size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增角色</el-button>
      </template>
    </page-header>

    <div class="role-layout" v-loading="loading">
      <aside class="role-list">
        <button v-for="role in roles" :key="role.id" class="role-row"
          :class="{ active: selectedId === role.id }" @click="selectRole(role)">
          <span>{{ role.roleName }}</span>
          <el-tag size="mini" :type="role.status === 1 ? 'success' : 'info'">{{ role.status === 1 ? '启用' : '停用' }}</el-tag>
        </button>
        <empty-state v-if="!roles.length" text="暂无角色" />
      </aside>

      <section v-if="selectedRole" class="role-main">
        <section-card :title="selectedRole.roleName">
          <template #extra>
            <el-button v-permission="'system:role:edit'" size="mini" @click="openEdit(selectedRole)">编辑</el-button>
            <el-button v-if="!selectedRole.superAdmin" v-permission="'system:role:remove'" size="mini" type="danger" plain @click="removeRole">删除</el-button>
          </template>
          <div class="role-meta">
            <span>数据范围</span><strong>{{ dataScopeLabel(selectedRole.dataScope) }}</strong>
            <span>超级管理员</span><strong>{{ selectedRole.superAdmin ? '是' : '否' }}</strong>
            <span>状态</span><strong>{{ selectedRole.status === 1 ? '启用' : '停用' }}</strong>
          </div>
        </section-card>

        <section-card title="菜单与按钮权限">
          <template #extra>
            <el-button v-if="!selectedRole.superAdmin" v-permission="'system:role:assign'" size="mini" type="primary"
              :loading="savingMenus" @click="saveMenus">保存权限</el-button>
          </template>
          <el-alert v-if="selectedRole.superAdmin" type="info" :closable="false"
            title="超级管理员自动拥有全部现有和未来菜单、按钮权限。" />
          <el-tree v-else ref="menuTree" :data="menus" node-key="id" show-checkbox default-expand-all
            :check-strictly="true" :props="{ label: 'name', children: 'children' }"
            class="permission-tree" @check="onMenuCheck">
            <span slot-scope="{ data }" class="tree-node">
              <i :class="data.icon || (data.type === 'F' ? 'el-icon-key' : 'el-icon-menu')"></i>
              <span>{{ data.name }}</span>
              <el-tag v-if="data.type === 'F'" size="mini" type="info">{{ data.permission }}</el-tag>
            </span>
          </el-tree>
        </section-card>

        <section-card v-if="selectedRole.dataScope === 2" title="指定机构子树">
          <template #extra>
            <el-button v-permission="'system:role:assign'" size="mini" type="primary"
              :loading="savingOrgs" @click="saveOrgs">保存机构</el-button>
          </template>
          <el-tree ref="orgTree" :data="orgTree" node-key="id" show-checkbox default-expand-all
            :props="{ label: 'displayName', children: 'children' }" />
        </section-card>
      </section>
    </div>

    <form-dialog :visible.sync="dialogOpen" :title="editing ? '编辑角色' : '新增角色'"
      :model="form" :rules="rules" :loading="saving" width="520px" @submit="saveRole">
      <el-form-item label="角色编码" prop="roleKey">
        <el-input v-model="form.roleKey" :disabled="editing && form.superAdmin" placeholder="小写字母、数字、下划线" />
      </el-form-item>
      <el-form-item label="角色名称" prop="roleName">
        <el-input v-model="form.roleName" />
      </el-form-item>
      <el-form-item label="数据范围" prop="dataScope">
        <el-select v-model="form.dataScope" style="width: 100%" :disabled="form.superAdmin">
          <el-option v-for="item in dataScopes" :key="item.value" :value="item.value" :label="item.label" />
        </el-select>
      </el-form-item>
      <el-form-item label="排序号" prop="sortNo">
        <el-input-number v-model="form.sortNo" :min="0" :max="9999" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-radio-group v-model="form.status" :disabled="form.superAdmin">
          <el-radio :label="1">启用</el-radio>
          <el-radio :label="0">停用</el-radio>
        </el-radio-group>
      </el-form-item>
    </form-dialog>
  </div>
</template>

<script>
import PageHeader from '@/components/base/PageHeader.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import FormDialog from '@/components/base/FormDialog.vue'
import EmptyState from '@/components/base/EmptyState.vue'
import { listSystemRoles, createSystemRole, updateSystemRole, deleteSystemRole,
  getRoleMenus, saveRoleMenus, saveRoleOrgs, listSystemMenus } from '@/api/rbac'
import { listOrgs } from '@/api/sysUser'
import { normalizeOrgSelection } from '@/utils/orgSelection.mjs'
import { applyMenuCheck } from '@/utils/menuTreeSelection.mjs'

export default {
  name: 'SysRoleManage',
  components: { PageHeader, SectionCard, FormDialog, EmptyState },
  data () {
    return {
      loading: false,
      saving: false,
      savingMenus: false,
      savingOrgs: false,
      roles: [],
      menus: [],
      orgs: [],
      selectedId: null,
      dialogOpen: false,
      editing: false,
      form: this.emptyForm(),
      dataScopes: [
        { value: 1, label: '全部机构' },
        { value: 2, label: '指定机构子树' },
        { value: 3, label: '仅本机构' },
        { value: 4, label: '本机构及下级' }
      ],
      rules: {
        roleKey: [
          { required: true, message: '请输入角色编码', trigger: 'blur' },
          { pattern: /^[a-z][a-z0-9_]{2,63}$/, message: '小写字母开头，可含数字和下划线', trigger: 'blur' }
        ],
        roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
        dataScope: [{ required: true, message: '请选择数据范围', trigger: 'change' }]
      }
    }
  },
  computed: {
    selectedRole () { return this.roles.find(role => role.id === this.selectedId) },
    orgTree () {
      const nodes = this.orgs.map(org => ({
        ...org,
        children: [],
        displayName: org.type === 'school' ? `${org.name} [${org.code}]` : org.name
      }))
      const byId = new Map(nodes.map(node => [node.id, node]))
      const roots = []
      nodes.forEach(node => {
        const parent = byId.get(node.parentId)
        if (parent) parent.children.push(node)
        else roots.push(node)
      })
      return roots
    }
  },
  created () { this.loadAll() },
  methods: {
    emptyForm () {
      return { id: null, roleKey: '', roleName: '', dataScope: 4, sortNo: 10, status: 1, superAdmin: false }
    },
    dataScopeLabel (scope) {
      return (this.dataScopes.find(item => item.value === scope) || {}).label || '未配置'
    },
    async loadAll () {
      this.loading = true
      try {
        const [roles, menus, orgs] = await Promise.all([listSystemRoles(), listSystemMenus(), listOrgs()])
        this.roles = roles || []
        this.menus = menus || []
        this.orgs = orgs || []
        if (!this.roles.some(role => role.id === this.selectedId)) this.selectedId = this.roles[0]?.id || null
        await this.fillTrees()
      } finally { this.loading = false }
    },
    async selectRole (role) {
      this.selectedId = role.id
      await this.fillTrees()
    },
    async fillTrees () {
      await this.$nextTick()
      if (!this.selectedRole) return
      if (this.selectedRole.superAdmin) {
        if (this.$refs.menuTree) this.$refs.menuTree.setCheckedKeys([])
      } else {
        const ids = await getRoleMenus(this.selectedRole.id)
        await this.$nextTick()
        if (this.$refs.menuTree) {
          this.$refs.menuTree.setCheckedKeys([])
          this.$refs.menuTree.setCheckedKeys(ids || [])
        }
      }
      if (this.selectedRole.dataScope === 2) {
        const ids = await getRoleOrgs(this.selectedRole.id)
        await this.$nextTick()
        if (this.$refs.orgTree) this.$refs.orgTree.setCheckedKeys(ids || [])
      }
    },
    onMenuCheck (node, state) {
      const checked = state.checkedKeys.some(id => String(id) === String(node.id))
      const checkedIds = applyMenuCheck(this.menus, state.checkedKeys, node.id, checked)
      this.$refs.menuTree.setCheckedKeys(checkedIds)
    },
    openCreate () { this.editing = false; this.form = this.emptyForm(); this.dialogOpen = true },
    openEdit (role) {
      this.editing = true
      this.form = {
        id: role.id, roleKey: role.roleKey, roleName: role.roleName,
        dataScope: role.dataScope, sortNo: role.sortNo, status: role.status, superAdmin: role.superAdmin
      }
      this.dialogOpen = true
    },
    async saveRole () {
      this.saving = true
      try {
        const payload = {
          roleKey: this.form.roleKey, roleName: this.form.roleName,
          dataScope: this.form.dataScope, sortNo: this.form.sortNo, status: this.form.status
        }
        let id = this.form.id
        if (this.editing) await updateSystemRole(id, payload)
        else id = await createSystemRole(payload)
        this.dialogOpen = false
        this.selectedId = id
        await this.loadAll()
        this.$message.success('角色已保存')
      } finally { this.saving = false }
    },
    async removeRole () {
      try {
        await this.$confirm('删除后不可恢复；仍有账号使用时后端会拒绝。确定删除？', '删除角色', { type: 'warning' })
      } catch (e) { return }
      await deleteSystemRole(this.selectedRole.id)
      this.$message.success('角色已删除')
      this.selectedId = null
      await this.loadAll()
    },
    async saveMenus () {
      this.savingMenus = true
      try {
        const tree = this.$refs.menuTree
        await saveRoleMenus(this.selectedRole.id, tree.getCheckedKeys())
        this.$message.success('菜单和按钮权限已保存，相关账号需重新登录')
        await this.fillTrees()
      } finally { this.savingMenus = false }
    },
    async saveOrgs () {
      this.savingOrgs = true
      try {
        const ids = normalizeOrgSelection(this.orgs, this.$refs.orgTree.getCheckedKeys())
        await saveRoleOrgs(this.selectedRole.id, ids)
        this.$message.success('机构范围已保存，相关账号需重新登录')
        await this.fillTrees()
      } finally { this.savingOrgs = false }
    }
  }
}
</script>

<style scoped>
.role-layout { display: grid; grid-template-columns: 230px minmax(0, 1fr); gap: 16px; }
.role-list { background: #fff; padding: 8px; min-height: 480px; }
.role-row { width: 100%; display: flex; justify-content: space-between; align-items: center; background: transparent;
  border: 0; padding: 12px; cursor: pointer; text-align: left; border-radius: 6px; color: #303133; }
.role-row:hover, .role-row.active { background: #f0f4ff; color: #2f6bff; }
.role-main { min-width: 0; display: grid; gap: 16px; }
.role-meta { display: grid; grid-template-columns: 110px 1fr; gap: 10px; color: #606266; }
.permission-tree { max-height: 460px; overflow: auto; }
.tree-node { display: flex; align-items: center; gap: 8px; }
@media (max-width: 1000px) {
  .role-layout { grid-template-columns: 1fr; }
  .role-list { min-height: auto; max-height: 260px; overflow: auto; }
}
</style>
