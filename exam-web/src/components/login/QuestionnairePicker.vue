<template>
  <div class="q-picker">
    <!-- 第一级：身份类别。选项来自后端（exam_role），后台加角色这里自动多一项 -->
    <el-form-item prop="groupValue">
      <el-select
        :value="groupValue"
        placeholder="请选择身份"
        class="q-picker__full"
        @change="onGroupChange"
      >
        <el-option v-for="g in groups" :key="g.value" :label="g.label" :value="g.value" />
      </el-select>
    </el-form-item>

    <!-- 第二级：该身份下已发布的问卷。value 是问卷 id 的字符串形式 -->
    <el-form-item prop="questionnaireId">
      <el-select
        :value="questionnaireId"
        placeholder="请选择问卷"
        class="q-picker__full"
        :disabled="!groupValue"
        no-data-text="该身份下暂无已发布的问卷"
        @change="$emit('update:questionnaireId', $event)"
      >
        <el-option
          v-for="q in currentQuestionnaires"
          :key="q.value"
          :label="q.label"
          :value="q.value"
        />
      </el-select>
    </el-form-item>
  </div>
</template>

<script>
/**
 * 身份 + 问卷 两级联动选择
 *
 * 从 Login.vue 里抽出来，行为与原实现完全一致，只做两件事的权责分离：
 * 组件负责"级联规则"，页面负责"校验和提交"。
 *
 * ⚠️ 换身份必须清掉已选问卷，这一条不能省：
 * 若不清，"小学老师"下选了教师卷、再切到"小学生"，下拉看着是空的
 * （选项不在列表里），但父组件的 questionnaireId 还留着旧 id，
 * 提交时就成了"以学生身份答老师的卷"——后端会拒，但用户完全不知道自己错在哪。
 *
 * 校验靠外层 el-form-item 的 prop="groupValue" / "questionnaireId"，
 * 所以父组件 form 模型的字段名必须是这两个，不能改名。
 */
export default {
  name: 'QuestionnairePicker',

  props: {
    /** [{ value: 'student_primary', label: '小学学生', children: [{value,label}] }] */
    groups: { type: Array, default: () => [] },
    groupValue: { type: String, default: '' },
    questionnaireId: { type: String, default: '' }
  },

  computed: {
    currentQuestionnaires () {
      const group = this.groups.find(item => item.value === this.groupValue)
      return group && Array.isArray(group.children) ? group.children : []
    }
  },

  methods: {
    onGroupChange (value) {
      this.$emit('update:groupValue', value)
      this.$emit('update:questionnaireId', '')

      // ⚠️ 这里必须用新传进来的 value 现算，不能读 this.currentQuestionnaires ——
      // emit 出去的 .sync 要等父组件重新渲染才会回流到 props，
      // 此刻 this.groupValue 还是旧值，读计算属性会拿到上一个身份的问卷列表。
      const group = this.groups.find(item => item.value === value)
      const children = group && Array.isArray(group.children) ? group.children : []

      // 只有一套卷的身份（如"小学校长"）直接选中，省一次点击，
      // 也避免考生以为"选了身份却没问卷可选"
      if (children.length === 1) {
        this.$emit('update:questionnaireId', children[0].value)
      }

      this.$emit('change', value)
    }
  }
}
</script>

<style scoped>
.q-picker__full {
  width: 100%;
}
</style>
