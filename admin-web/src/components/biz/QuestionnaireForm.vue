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
        允许多次：同一人每次提交都会新增一条记录，统计默认取最后一次作答；<br>
        仅一次：重复提交会被接口直接拒绝（返回 409）。
      </div>
    </el-form-item>

    <el-form-item label="排序号">
      <el-input-number
        :value="value.sortNo"
        :min="0"
        :controls="false"
        class="q-form__sort"
        @change="patch('sortNo', $event)"
      />
      <span class="q-form__hint q-form__hint--inline">登录页里问卷的显示顺序，越小越靠前。</span>
    </el-form-item>

    <el-form-item label="状态">
      <el-radio-group :value="value.status" @input="patch('status', $event)">
        <el-radio :label="0">草稿</el-radio>
        <el-radio :label="1">已发布</el-radio>
        <el-radio :label="2">已归档</el-radio>
      </el-radio-group>
      <div class="q-form__hint">
        只有「已发布」的问卷会出现在考生登录页；归档后不能再作答，但历史答卷仍在。
      </div>
    </el-form-item>
  </el-form>
</template>

<script>
/**
 * 问卷表单（questionnaire 表）
 *
 * ⚠️ 关于 allowMultiple 的一个业务事实，界面上已经写明：
 *    允许多次提交时，统计默认只取每人每卷"最后一次"（attempt_no 最大那行），
 *    否则同一个孩子做三遍，学校的完成率会被算成 300%。
 *
 * 状态用单选而不是开关：草稿/已发布/已归档是三态，开关只能表达两态，
 * 硬套开关的结果是"归档"永远做不到。
 */
export default {
  name: 'QuestionnaireForm',

  props: {
    value: { type: Object, required: true }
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
