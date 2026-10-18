<template>
  <page-placeholder
    title="题库管理"
    phase="阶段 3"
    desc="问卷、题目、选项与跳转规则的管理中心。题库由后端下发，前端不再硬编码题干。"
    :points="[
      'docx 半自动解析导入 + 人工逐题校验（不追求全自动）',
      '题目 / 选项编辑，题型与分值配置',
      '跳转规则配置（question_rule：条件展开、条件追问）',
      '版本发布：一次发布生成不可变版本，避免录入过程中题目被改动'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'QuestionManageView',
  components: { PagePlaceholder }
}
</script>
