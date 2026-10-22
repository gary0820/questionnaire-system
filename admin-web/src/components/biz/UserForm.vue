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

    <el-form-item label="市 / 区县">
      <area-cascader
        :city="value.city"
        :county="value.county"
        :options="areas"
        @update:city="patch('city', $event)"
        @update:county="patch('county', $event)"
      />
    </el-form-item>

    <el-form-item label="年级">
      <el-select
        :value="value.grade"
        filterable
        allow-create
        default-first-option
        clearable
        placeholder="如 五年级（教师/校长可留空）"
        class="u-form__full"
        @change="patch('grade', $event)"
      >
        <el-option v-for="g in gradeOptions" :key="g" :label="g" :value="g" />
      </el-select>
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

    <el-form-item label="状态">
      <el-switch
        :value="value.status"
        :active-value="1"
        :inactive-value="0"
        active-text="启用"
        inactive-text="停用"
        @change="patch('status', $event)"
      />
      <div class="u-form__hint">
        停用后不能登录，但已提交的答卷全部保留。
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
 * 3. **状态是软删**：⛔ 永远不要提供"删除用户"按钮 ——
 *    answer.user_id 会变成孤儿，统计按人分组时直接漏数。
 */
import RoleSelect from './RoleSelect.vue'
import AreaCascader from './AreaCascader.vue'

const GRADES = [
  '一年级', '二年级', '三年级', '四年级', '五年级', '六年级',
  '七年级', '八年级', '九年级'
]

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

  data () {
    return {
      gradeOptions: GRADES
    }
  },

  methods: {
    patch (field, val) {
      this.$emit('input', Object.assign({}, this.value, { [field]: val }))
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
