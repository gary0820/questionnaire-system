<template>
  <el-form label-width="96px" size="small" @submit.native.prevent>
    <el-form-item label="问卷名称">
      <el-input
        :value="value.name"
        maxlength="120"
        show-word-limit
        placeholder="如 小学学生问卷"
        class="full"
        @input="patch('name', $event)"
      />
    </el-form-item>

    <el-form-item label="提交次数">
      <el-switch
        :value="value.allowMultiple"
        :active-value="1"
        :inactive-value="0"
        active-text="允许多次"
        inactive-text="仅一次"
        @change="patch('allowMultiple', $event)"
      />
      <div class="q-form__hint">
        本页维护提交策略；实际重复提交限制由答题服务执行。
      </div>
    </el-form-item>

    <el-form-item label="排序号">
      <el-input-number
        :value="value.sortNo"
        :min="0"
        :precision="0"
        :controls="false"
        class="q-form__sort"
        @change="patch('sortNo', $event)"
      />
      <span class="q-form__hint q-form__hint--inline">登录页里问卷的显示顺序，越小越靠前。</span>
    </el-form-item>

    <el-form-item v-if="editing" label="状态">
      <el-radio-group :value="value.status" @input="patch('status', $event)">
        <el-radio :label="0">草稿</el-radio>
        <el-radio :label="1" :disabled="initialStatus !== 1">保持已发布</el-radio>
        <el-radio :label="2">已归档</el-radio>
      </el-radio-group>
      <div class="q-form__hint">
        草稿/归档不能在此直接发布，请保存后使用列表的「发布」按钮。修改已发布问卷名称或提交策略会回草稿。
      </div>
    </el-form-item>
    <el-form-item v-else label="状态"><el-tag size="small" type="info">新建为草稿</el-tag></el-form-item>
  </el-form>
</template>

<script>
/**
 * 问卷表单（questionnaire 表）
 *
 * 发布必须走独立接口；普通编辑只能保持发布、转草稿或归档。
 */
export default {
  name: 'QuestionnaireForm',

  props: {
    value: { type: Object, required: true },
    editing: { type: Boolean, default: false },
    initialStatus: { type: Number, default: 0 }
  },

  methods: {
    patch (field, val) {
      this.$emit('input', Object.assign({}, this.value, { [field]: val }))
    }
  }
}
</script>

<style scoped>
.full {
  width: 100%;
}

.q-form__sort {
  width: 120px;
}

.q-form__hint {
  font-size: 12px;
  color: #c0c4cc;
  line-height: 1.6;
  margin-top: 2px;
}

.q-form__hint--inline {
  margin-left: 10px;
  margin-top: 0;
}
</style>
