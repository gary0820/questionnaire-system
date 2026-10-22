<template>
  <el-select
    :value="value"
    :placeholder="placeholder"
    :disabled="disabled"
    :clearable="clearable"
    filterable
    class="role-select"
    @change="$emit('input', $event)"
  >
    <el-option
      v-for="role in roles"
      :key="role.id"
      :label="role.name"
      :value="role.id"
      :disabled="Number(role.status) === 0"
    >
      <span class="role-select__name">{{ role.name }}</span>
      <span v-if="Number(role.status) === 0" class="role-select__off">已停用</span>
      <span v-else-if="role.code" class="role-select__code">{{ role.code }}</span>
    </el-option>
  </el-select>
</template>

<script>
/**
 * 角色下拉（数据来自 auth 服务的 /api/role/list）
 *
 * 两个细节：
 * 1. **停用的角色要显示但不可选** —— 直接过滤掉会让"这个人的角色怎么没了"变成悬案，
 *    显示出来并标注"已停用"，管理员才知道要先去启用角色。
 * 2. 中文名一律取后端的 exam_role.name，前端不维护任何 code→中文 的映射表。
 *    之前那套前端映射改一次角色名要发一版前端，已经删掉了。
 */
export default {
  name: 'RoleSelect',

  props: {
    value: { type: [Number, String], default: null },
    /** [{ id, code, name, status }] */
    roles: { type: Array, default: () => [] },
    placeholder: { type: String, default: '请选择角色' },
    disabled: { type: Boolean, default: false },
    clearable: { type: Boolean, default: false }
  }
}
</script>

<style scoped>
.role-select {
  width: 100%;
}

.role-select__name {
  float: left;
}

.role-select__code {
  float: right;
  color: #c0c4cc;
  font-size: 12px;
}

.role-select__off {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}
</style>
