<template>
  <div class="role-manage">
    <page-header
      title="角色管理"
      desc="exam_role 决定「参加监测的是谁」，exam_role_questionnaire 决定「这个角色能答哪些卷」。左侧选角色，右侧维护分配。"
    >
      <template #actions>
        <el-button size="small" type="primary" icon="el-icon-plus" @click="openCreate">新增角色</el-button>
      </template>
    </page-header>

    <div class="role-manage__body">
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
        <section-card :title="currentRole.name || '—'" :desc="roleDesc">
          <template #extra>
            <el-button type="text" size="mini" @click="openEdit">编辑角色</el-button>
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
              <span class="role-manage__meta-value">{{ userCountOf(currentRole.id) }} 人</span>
            </div>
          </div>

          <!-- 问卷分配：勾选 = exam_role_questionnaire 里有这一行 -->
          <div class="role-manage__assign">
            <div class="role-manage__assign-head">
              <span class="role-manage__assign-title">可答问卷</span>
              <span class="role-manage__assign-tip">勾选后立即写库（示例里是本地保存）；漏挂问卷，登录页就看不到这套卷。</span>
            </div>
            <el-checkbox-group v-model="checkedQnIds" class="role-manage__checkboxes" @change="saveAssign">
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

export default {
  name: 'RoleManageView',

  components: { PageHeader, SideNav, SectionCard, StatusTag, FormDialog },

  data () {
    return {
      currentId: 1,
      saving: false,
      formOpen: false,
      isEdit: false,

      statusMap: { 1: ['启用', 'success'], 0: ['停用', 'info'] },

      // TODO 接 GET /api/role/list（与 survey_auth.sql 初始 7 角色对齐）
      roles: [
        { id: 1, code: 'student_primary', name: '小学学生', sortNo: 10, status: 1 },
        { id: 2, code: 'student_junior', name: '初中学生', sortNo: 20, status: 1 },
        { id: 3, code: 'teacher_primary', name: '小学教师', sortNo: 30, status: 1 },
        { id: 4, code: 'teacher_junior', name: '初中教师', sortNo: 40, status: 1 },
        { id: 5, code: 'principal_primary', name: '小学校长', sortNo: 50, status: 1 },
        { id: 6, code: 'principal_junior', name: '初中校长', sortNo: 60, status: 1 },
        { id: 7, code: 'school_all', name: '学校', sortNo: 70, status: 1 }
      ],

      // TODO 接 GET /api/questionnaire/list（question 服务）
      questionnaires: [
        { id: 1, name: '小学学生问卷', status: 1 },
        { id: 2, name: '小学体育与心理问卷', status: 1 },
        { id: 3, name: '初中学生问卷', status: 1 },
        { id: 5, name: '小学数学教师问卷', status: 1 },
        { id: 11, name: '小学校长问卷', status: 1 },
        { id: 14, name: '【草稿】测试问卷', status: 0 }
      ],

      // TODO 接 GET /api/role/{id}/questionnaires —— exam_role_questionnaire 全量
      assignments: [
        { id: 1, roleId: 1, questionnaireId: 1 },
        { id: 2, roleId: 1, questionnaireId: 2 },
        { id: 3, roleId: 2, questionnaireId: 3 },
        { id: 4, roleId: 3, questionnaireId: 5 },
        { id: 5, roleId: 5, questionnaireId: 11 },
        // 草稿卷也挂上了：验证「挂了但没发布」仍不出现在登录页
        { id: 6, roleId: 1, questionnaireId: 14 }
      ],

      // TODO 接 GET /api/user/page 统计（这里只演示人数展示）
      userCounts: { 1: 5, 2: 3, 3: 2, 4: 1, 5: 1, 6: 1, 7: 1 },

      form: this.emptyForm(),
      rules: {
        code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
        name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
      }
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

    roleDesc () {
      return '编码 ' + (this.currentRole.code || '—') + ' · 勾选的问卷组成该角色登录后可见的列表'
    },

    /** 当前角色已分配的问卷 id 集合（双向绑定到勾选框） */
    checkedQnIds: {
      get () {
        return this.assignments
          .filter(item => item.roleId === this.currentId)
          .map(item => item.questionnaireId)
      },
      set (qnIds) {
        const others = this.assignments.filter(item => item.roleId !== this.currentId)
        const nextId = Math.max.apply(null, [0].concat(this.assignments.map(item => item.id))) + 1
        const fresh = qnIds.map((qnId, i) => ({
          id: nextId + i,
          roleId: this.currentId,
          questionnaireId: qnId
        }))
        this.assignments = others.concat(fresh)
      }
    }
  },

  methods: {
    emptyForm () {
      return { id: null, code: '', name: '', sortNo: 0, status: 1 }
    },

    assignCount (roleId) {
      return this.assignments.filter(item => item.roleId === roleId).length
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
      this.form = JSON.parse(JSON.stringify(this.currentRole))
      this.formOpen = true
    },

    save () {
      this.saving = true
      setTimeout(() => {
        this.saving = false
        if (this.isEdit) {
          const index = this.roles.findIndex(item => item.id === this.form.id)
          if (index > -1) this.roles.splice(index, 1, Object.assign({}, this.form))
        } else {
          const nextId = Math.max.apply(null, this.roles.map(item => item.id)) + 1
          this.roles.push(Object.assign({}, this.form, { id: nextId }))
          this.currentId = nextId
        }
        this.formOpen = false
        this.$message.success('已保存（本地示例数据，未落库）')
      }, 400)
    },

    saveAssign () {
      // 真实实现是 PUT /api/role/{id}/questionnaires 整包覆盖
      this.$message.success('分配已保存（本地示例数据，未落库）')
    }
  }
}
</script>

<style scoped>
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
