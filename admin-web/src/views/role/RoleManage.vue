<template>
  <div class="role-manage">
    <page-header title="角色管理">
      <template #actions>
        <el-button v-permission="'survey:role:add'" size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增角色</el-button>
      </template>
    </page-header>

    <div class="role-manage__body" v-loading="roleLoading">
      <!-- 左：角色列表 -->
      <aside class="role-manage__aside">
        <side-nav
          :items="roleNav"
          :active="String(currentId)"
          title="角色"
          @select="selectRole"
        />
      </aside>

      <!-- 右：当前角色的信息与问卷分配 -->
      <div class="role-manage__main">
        <section-card :title="currentRole.name || '—'">
          <template #extra>
            <el-button v-permission="'survey:role:edit'" type="text" size="mini" @click="openEdit">编辑角色</el-button>
            <el-button v-permission="'survey:role:remove'" type="text" size="mini"
              class="role-manage__delete" @click="removeRole">删除角色</el-button>
          </template>

          <!-- 角色自身字段 -->
          <div class="role-manage__meta">
            <div class="role-manage__meta-item">
              <span class="role-manage__meta-label">编码</span>
              <span class="role-manage__meta-value">{{ currentRole.code || '—' }}</span>
            </div>
            <div class="role-manage__meta-item">
              <span class="role-manage__meta-label">排序号</span>
              <span class="role-manage__meta-value">{{ currentRole.sortNo }}</span>
            </div>
            <div class="role-manage__meta-item">
              <span class="role-manage__meta-label">状态</span>
              <status-tag :value="currentRole.status" :map="statusMap" />
            </div>
            <div class="role-manage__meta-item">
              <span class="role-manage__meta-label">名单人数</span>
              <span class="role-manage__meta-value">
                {{ countLoading ? '统计中' : userCountOf(currentRole.id) + ' 人' }}
              </span>
            </div>
          </div>

          <!-- 问卷分配：勾选 = exam_role_questionnaire 里有这一行 -->
          <div class="role-manage__assign">
            <div class="role-manage__assign-head">
              <span class="role-manage__assign-title">可答问卷</span>
              <span class="role-manage__assign-tip">勾选后立即写库；漏挂问卷，登录页就看不到这套卷。</span>
            </div>
            <el-checkbox-group v-permission="'survey:role:assign'" v-model="checkedQnIds"
              v-loading="questionnaireLoading" class="role-manage__checkboxes" @change="saveAssign">
              <el-checkbox
                v-for="qn in questionnaires"
                :key="qn.id"
                :label="qn.id"
                class="role-manage__checkbox"
              >
                {{ qn.name }}
                <el-tag v-if="qn.status === 0" size="mini" type="info">草稿</el-tag>
              </el-checkbox>
            </el-checkbox-group>
          </div>
        </section-card>
      </div>
    </div>

    <!-- 新增 / 编辑角色 -->
    <form-dialog
      :visible.sync="formOpen"
      :title="isEdit ? '编辑角色' : '新增角色'"
      :model="form"
      :rules="rules"
      :loading="saving"
      width="520px"
      @submit="save"
    >
      <el-form label-width="96px" size="small" @submit.native.prevent>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" :disabled="isEdit" placeholder="如 student_primary（受众_学段）" />
        </el-form-item>
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" placeholder="如 小学学生（登录页一级选项显示的就是它）" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="form.sortNo" :min="0" :controls="false" style="width: 120px" />
          <span class="role-manage__hint">登录页一级选项的顺序，越小越靠前。</span>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
    </form-dialog>
  </div>
</template>

<script>
/**
 * 角色管理（exam_role + exam_role_questionnaire 两表同框）
 *
 * 为什么两表合一个页面：分配问卷是角色的首要操作，
 * 拆成两个菜单项就要在「角色管理」和「角色问卷分配」之间来回跳。
 * 这里左侧选角色、右侧直接勾选可答问卷，一行 exam_role_questionnaire
 * 对应一个勾选状态。
 *
 * ⚠️ 数据是示例值（auth 服务未实现）。真实接口规划：
 *    GET  /api/role/list                          （exam_role）
 *    POST /api/role   PUT /api/role/{id}   DELETE /api/role/{id}
 *    GET  /api/role/{id}/questionnaires           （exam_role_questionnaire）
 *    PUT  /api/role/{id}/questionnaires           （整包覆盖分配）
 *    GET  /api/user/page?roleId=                  （统计名单人数）
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SideNav from '@/components/base/SideNav.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import StatusTag from '@/components/base/StatusTag.vue'
import FormDialog from '@/components/base/FormDialog.vue'

// 角色字典 + 角色×问卷映射都归 auth 服务；问卷列表归 question 服务
import {
  listRoles,
  createRole,
  updateRole,
  deleteRole,
  getRoleQuestionnaires,
  saveRoleQuestionnaires,
  listRoleUserCounts
} from '@/api/role'
import { listQuestionnaireOptions } from '@/api/question'

export default {
  name: 'RoleManageView',

  components: { PageHeader, SideNav, SectionCard, StatusTag, FormDialog },

  data () {
    return {
      currentId: null,
      roleLoading: false,
      questionnaireLoading: false,
      countLoading: false,
      saving: false,
      formOpen: false,
      isEdit: false,

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      /** GET /api/role/list 的结果（含停用角色），按 sortNo 升序 */
      roles: [],
      /** GET /api/questionnaire/options 的结果（含草稿；草稿挂了也不会出现在考生登录页） */
      questionnaires: [],
      /** 当前角色已挂的问卷 id：保存时整包发回，后端按"全量替换"处理 */
      assignments: [],
      /** { roleId: 人数 }，来自一次角色人数聚合 */
      userCounts: {},

      form: this.emptyForm(),
      rules: {
        code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
        name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
      }
    }
  },

  created () {
    this.loadRoles()
    this.loadQuestionnaires()
    this.loadUserCounts()
  },

  watch: {
    /**
     * 切换角色就重新拉这一角色的挂卷。
     *
     * 接口是按 roleId 查的，不能用"先把全量映射拉回来再按 roleId 过滤"——
     * 那是本地假数据时代的写法，真实场景下会把所有角色的映射都搬一遍。
     */
    currentId () {
      this.loadAssignments()
    }
  },

  computed: {
    roleNav () {
      return this.roles.map(item => ({
        key: String(item.id),
        label: item.name,
        icon: 'el-icon-user',
        badge: this.assignCount(item.id)
      }))
    },

    currentRole () {
      return this.roles.find(item => item.id === this.currentId) || {}
    },

    /** 当前角色挂的问卷 id（双向绑定到勾选框，保存时整包 PUT） */
    checkedQnIds: {
      get () {
        return this.assignments
      },
      set (ids) {
        this.assignments = ids
      }
    }
  },

  methods: {
    emptyForm () {
      return { id: null, code: '', name: '', sortNo: 0, status: 1 }
    },

    async loadRoles () {
      this.roleLoading = true
      try {
        const roles = await listRoles()
        this.roles = roles || []
        if (this.roles.length && !this.roles.some(role => role.id === this.currentId)) {
          this.currentId = this.roles[0].id
        }
      } catch (e) {
        // request.js 的响应拦截器已经弹过错误提示，这里只保证页面不崩
        this.roles = []
      } finally {
        this.roleLoading = false
      }
    },

    async loadQuestionnaires () {
      this.questionnaireLoading = true
      try {
        const rows = await listQuestionnaireOptions()
        this.questionnaires = Array.isArray(rows) ? rows : []
      } catch (e) {
        this.questionnaires = []
      } finally {
        this.questionnaireLoading = false
      }
    },

    /** 当前角色挂了哪些问卷（接口按 roleId 查，切换角色要重拉） */
    async loadAssignments () {
      if (!this.currentId) {
        this.assignments = []
        return
      }
      try {
        const rows = await getRoleQuestionnaires(this.currentId)
        this.assignments = (rows || []).map(item => item.questionnaireId)
      } catch (e) {
        this.assignments = []
      }
    },

    /**
     * 每个角色有多少人。
     *
     * 后端一次 GROUP BY 返回全部角色人数，并复用当前账号的数据范围。
     */
    async loadUserCounts () {
      this.countLoading = true
      try {
        const rows = await listRoleUserCounts()
        this.userCounts = Object.fromEntries(
          (rows || []).map(row => [row.roleId, Number(row.userCount) || 0])
        )
      } catch (e) {
        this.userCounts = {}
      } finally {
        this.countLoading = false
      }
    },

    assignCount (roleId) {
      // 只有当前角色知道精确值（挂卷接口按角色查），其余角色徽标留空
      return roleId === this.currentId ? this.assignments.length : null
    },

    userCountOf (roleId) {
      return this.userCounts[roleId] || 0
    },

    selectRole (key) {
      this.currentId = Number(key)
    },

    openCreate () {
      this.isEdit = false
      this.form = this.emptyForm()
      this.formOpen = true
    },

    openEdit () {
      this.isEdit = true
      this.form = {
        id: this.currentRole.id,
        code: this.currentRole.code,
        name: this.currentRole.name,
        sortNo: this.currentRole.sortNo,
        status: this.currentRole.status
      }
      this.formOpen = true
    },

    async removeRole () {
      if (!this.currentRole.id) return
      const userCount = this.userCountOf(this.currentRole.id)
      if (userCount > 0) {
        this.$message.warning(`该角色下还有 ${userCount} 名答卷者，请先调整或删除名单`)
        return
      }
      try {
        await this.$confirm(
          `删除角色“${this.currentRole.name}”后，其问卷分配也会一并删除，且不可恢复。确认继续？`,
          '删除角色', { type: 'warning', confirmButtonText: '删除' })
      } catch (e) {
        return
      }
      await deleteRole(this.currentRole.id)
      this.currentId = null
      await Promise.all([this.loadRoles(), this.loadUserCounts()])
      this.$message.success('角色已删除')
    },

    async save () {
      this.saving = true
      try {
        // 编辑时 code 也原样传：后端拿它做"编码不可改"的一致性校验，
        // 传空或改值都会被拒，所以不能因为 disabled 就漏传
        if (this.isEdit) {
          await updateRole(this.form.id, this.form)
          this.currentId = this.form.id
          this.$message.success('已保存修改')
        } else {
          this.currentId = await createRole(this.form)
          this.$message.success('已新增角色')
        }
        this.formOpen = false
        await Promise.all([this.loadRoles(), this.loadUserCounts()])
      } finally {
        this.saving = false
      }
    },

    async saveAssign () {
      if (!this.currentId) {
        return
      }
      this.saving = true
      try {
        // 全量替换：发上来的就是勾选后的完整快照，传空数组等于「一套都不挂」
        await saveRoleQuestionnaires(this.currentId, this.checkedQnIds)
        this.$message.success('分配已保存')
      } finally {
        this.saving = false
      }
    }
  }
}
</script>

<style scoped>
.role-manage__delete {
  color: #f56c6c;
}

.role-manage__body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.role-manage__aside {
  width: 208px;
  flex: none;
  position: sticky;
  top: 16px;
}

.role-manage__main {
  flex: 1;
  min-width: 0;
}

.role-manage__meta {
  display: flex;
  gap: 36px;
  padding: 4px 0 16px;
}

.role-manage__meta-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.role-manage__meta-label {
  font-size: 12px;
  color: #909399;
}

.role-manage__meta-value {
  font-size: 15px;
  color: #303133;
  font-variant-numeric: tabular-nums;
}

.role-manage__assign {
  border-top: 1px solid #f0f2f5;
  padding-top: 14px;
}

.role-manage__assign-head {
  margin-bottom: 10px;
}

.role-manage__assign-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-right: 10px;
}

.role-manage__assign-tip {
  font-size: 12px;
  color: #c0c4cc;
}

.role-manage__checkboxes {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 24px;
}

.role-manage__checkbox {
  flex: none;
  min-width: 200px;
  margin-right: 0;
}

.role-manage__hint {
  margin-left: 10px;
  font-size: 12px;
  color: #c0c4cc;
}

@media (max-width: 1100px) {
  .role-manage__body {
    flex-direction: column;
  }

  .role-manage__aside {
    width: 100%;
    position: static;
  }
}
</style>
