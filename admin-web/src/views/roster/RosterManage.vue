<template>
  <page-placeholder
    title="名单管理"
    phase="阶段 4"
    desc="谁能填哪套问卷，全由 exam_user 表决定（原 roster 表）。名单是答题端登录的依据，也是完成率统计的分母。"
    :points="[
      'Excel / CSV 批量导入（先预览校验，再落库）',
      '给名单分配角色（role_id），角色决定这个人能答哪几套问卷',
      '启用 / 停用：停用的人不能再登录答题，但已提交数据保留',
      '导入失败要能逐行报告原因，不能整批静默失败'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'RosterManageView',
  components: { PagePlaceholder }
}
</script>
