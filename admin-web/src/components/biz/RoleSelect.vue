<template>
  <el-select
    :value="value"
    :placeholder="placeholder"
    :disabled="disabled"
    :loading="loading"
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
 * 角色下拉（名单页数据来自 auth 服务的 /api/role/options）
 *
 * 两个细节：
 * 1. 数据源如果包含停用角色，组件会显示但禁用；名单选项接口当前只返回启用角色。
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
    loading: { type: Boolean, default: false },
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
