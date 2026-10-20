<template>
  <page-placeholder
    title="数据导出"
    phase="阶段 4"
    desc="明细与统计报表导出。数据量大，走异步任务，不阻塞浏览器。"
    :points="[
      '明细导出（answer 按用户转成宽表：一题一列）',
      '统计报表导出（实时聚合结果直接出汇总表）',
      '异步任务：提交后生成下载任务，前端轮询进度',
      '导出时按 city / county / school 筛选，管理员可导出全部'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'DataExportView',
  components: { PagePlaceholder }
}
</script>
