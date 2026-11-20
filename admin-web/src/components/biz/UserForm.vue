<template>
  <el-form label-width="96px" size="small" @submit.native.prevent>
    <el-form-item label="账号" required>
      <el-input
        :value="value.username"
        :disabled="isEdit"
        maxlength="255"
        placeholder="学号 / 教师编号 / 学校账号"
        @input="patch('username', $event)"
      />
      <div class="u-form__hint">
        {{ isEdit ? '账号是登录凭据与唯一键，创建后不可修改。' : '账号全局唯一，重复导入会覆盖同账号的记录。' }}
      </div>
    </el-form-item>

    <el-form-item label="姓名">
      <el-input
        :value="value.realName"
        maxlength="64"
        placeholder="仅登录后展示，登录时不校验"
        @input="patch('realName', $event)"
      />
    </el-form-item>

    <el-form-item label="角色" required>
      <role-select :value="value.roleId" :roles="roles" @input="patch('roleId', $event)" />
      <div class="u-form__hint">角色决定这个人能答哪些问卷（exam_role_questionnaire 映射）。</div>
    </el-form-item>

    <el-form-item label="学校">
      <el-input
        :value="value.schoolName"
        maxlength="120"
        placeholder="学校全称"
        @input="patch('schoolName', $event)"
      />
    </el-form-item>

    <el-form-item label="学校ID" required>
      <el-input :value="value.schoolId" maxlength="64" placeholder="原始名单中的学校编码"
        @input="patch('schoolId', $event)" />
      <div class="u-form__hint">请按原名单填写，保留前导零。</div>
    </el-form-item>

    <el-form-item label="市 / 区县">
      <!-- ⚠️ 必须一次收 {city, county}，不能分两个事件各自 patch：
           patch() 是基于 this.value 重建整个对象，同一 tick 内连调两次时
           props 还没更新，第二次会把第一次写的 city 覆盖回旧值 ——
           表现为「选黔东南州/凯里市，存进去却是贵阳市/凯里市」 -->
      <area-cascader
        :city="value.city"
        :county="value.county"
        :options="areas"
        @change="patchArea"
      />
    </el-form-item>

    <el-form-item label="年级">
      <!-- 不放开 allow-create：手输才能塞进「初中学生 + 二年级」这种组合。
           选项由角色学段决定，换角色时 patch() 会顺手清掉不匹配的年级 -->
      <el-select
        :value="value.grade"
        :disabled="!stage"
        filterable
        clearable
        :placeholder="gradePlaceholder"
        class="u-form__full"
        @change="patch('grade', $event)"
      >
        <el-option v-for="g in gradeOptions" :key="g" :label="g" :value="g" />
      </el-select>
      <div v-if="stage" class="u-form__hint">
        年级由角色学段决定：{{ stage === 'primary' ? '小学只能一~六年级' : '初中只能七~九年级' }}。
      </div>
    </el-form-item>

    <el-form-item v-if="!isEdit" label="初始密码">
      <el-input
        :value="value.password"
        placeholder="留空则使用 123456"
        maxlength="255"
        @input="patch('password', $event)"
      />
      <div class="u-form__hint">
        导入阶段存明文，本人首次登录成功后服务端自动升级为 BCrypt 密文。
      </div>
    </el-form-item>

  </el-form>
</template>

<script>
/**
 * 答卷者表单（新增 / 编辑）
 *
 * 三条业务约束在界面上就要说明白，不然管理员一定会踩：
 *
 * 1. **账号不可改**：username 是登录凭据 + uk_username 唯一键，
 *    改了等于换了一个人，历史答卷的 user_id 关系还在旧账号上。
 *    真要"改名"就停用旧的、新建一个。
 *
 * 2. **密码留空 = 123456**：导入阶段故意不预加密（27 万条 × BCrypt 100ms ≈ 7 小时），
 *    首次登录成功后服务端自动升级成密文。所以这里不需要"确认密码"。
 *
 * 3. **状态不放在表单里**：新增固定启用，改状态走列表操作列的「启用 / 停用」按钮。
 *    表单里摆个开关会误导 —— ExamUserSaveDTO 没有 status 字段，改了保存也不生效。
 *    状态本身是软删：⛔ 永远不要提供"删除用户"按钮 ——
 *    answer.user_id 会变成孤儿，统计按人分组时直接漏数。
 */
import RoleSelect from './RoleSelect.vue'
import AreaCascader from './AreaCascader.vue'

const PRIMARY_GRADES = ['一年级', '二年级', '三年级', '四年级', '五年级', '六年级']
const JUNIOR_GRADES = ['七年级', '八年级', '九年级']

/** 角色 code → 学段。和 ExamUserServiceImpl.gradeMismatchReason 同一套规则 */
function stageOf (role) {
  if (!role || !role.code) return ''
  // 只有学生有年级：教师/校长/学校的身份已经含学段，再挂个「二年级」既无统计意义，
  // 还会让人以为教师卷按年级分发。后端也会拒
  if (!role.code.startsWith('student_')) return ''
  if (role.code.endsWith('_primary')) return 'primary'
  if (role.code.endsWith('_junior')) return 'junior'
  return ''
}

function gradesOf (stage) {
  if (stage === 'primary') return PRIMARY_GRADES
  if (stage === 'junior') return JUNIOR_GRADES
  return []
}

export default {
  name: 'UserForm',

  components: { RoleSelect, AreaCascader },

  props: {
    value: { type: Object, required: true },
    /** [{ id, code, name, status }] */
    roles: { type: Array, default: () => [] },
    /** 市/区县级联数据 */
    areas: { type: Array, default: () => [] },
    isEdit: { type: Boolean, default: false }
  },

  computed: {
    currentRole () {
      return this.roles.find(r => String(r.id) === String(this.value.roleId)) || null
    },

    /** primary / junior / ''（学校或未选角色 —— 这两种情况不带年级） */
    stage () {
      return stageOf(this.currentRole)
    },

    gradeOptions () {
      return gradesOf(this.stage)
    },

    gradePlaceholder () {
      if (!this.value.roleId) return '请先选择角色'
      return this.stage ? '如 ' + gradesOf(this.stage)[0] : '该角色不填写年级'
    }
  },

  methods: {
    patch (field, val) {
      const next = Object.assign({}, this.value, { [field]: val })
      if (field === 'schoolName' && val !== this.value.schoolName) next.schoolId = ''
      // 换角色时清掉不属于新学段的年级 —— "初中学生 + 二年级"就是没这一步造成的。
      // 后端还会再挡一次（改包/直接调接口也过不去）
      if (field === 'roleId') {
        const target = this.roles.find(r => String(r.id) === String(val)) || null
        const allowed = gradesOf(stageOf(target))
        if (!allowed.length || !allowed.includes(next.grade)) {
          next.grade = ''
        }
      }
      this.$emit('input', next)
    },

    /**
     * 市 / 区县一次写两个字段。
     *
     * <p>不能拆成 patch('city') + patch('county')：patch 以 this.value 为底重建对象，
     * 而同一个 tick 里父组件还没把新的 props 回传下来，第二次重建会把第一次的结果覆盖掉。
     * AreaCascader 的 change 事件已经把 {city, county} 备好了，直接整体合并。
     */
    patchArea ({ city, county }) {
      const schoolId = city !== this.value.city || county !== this.value.county ? '' : this.value.schoolId
      this.$emit('input', Object.assign({}, this.value, { city, county, schoolId }))
    }
  }
}
</script>

<style scoped>
.u-form__full {
  width: 100%;
}

.u-form__hint {
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.6;
  margin-top: 2px;
}
</style>
