<template>
  <page-placeholder
    title="数据查询"
    phase="阶段 4"
    desc="按学校 / 区县 / 学段 / 问卷筛选明细，并直接看出「谁还没交」。筛选参数只影响查询结果，不再承担权限职责。"
    :points="[
      '组合筛选：市州 / 区县 / 学校 / 学段 / 问卷',
      '已提交列表与未提交名单（对着 exam_user 做差集）',
      '分页永远走 MyBatis-Plus 分页插件，单页上限 500 条',
      '排序字段写死在后端，不接受前端传 sortBy'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'DataQueryView',
  components: { PagePlaceholder }
}
</script>
