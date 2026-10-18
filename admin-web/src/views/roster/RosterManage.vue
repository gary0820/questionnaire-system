<template>
  <page-placeholder
    title="名单管理"
    phase="阶段 4"
    desc="谁能填哪套问卷，全由 roster 决定。名单是答题端登录的依据，也是完成率统计的分母。"
    :points="[
      'Excel / CSV 批量导入（先预览校验，再落库）',
      '给名单分配问卷（quiz_code），支持按学校/年级批量分配',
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
