<template>
  <page-placeholder
    title="数据导出"
    phase="阶段 4"
    desc="明细与统计报表导出。数据量大，走异步任务，不阻塞浏览器。"
    :points="[
      '明细导出（answer_sheet + answer_item 拼成宽表）',
      '统计报表导出（stat_summary 直接出汇总表）',
      '异步任务：提交后生成下载任务，前端轮询进度',
      '导出同样受数据范围约束 —— 区县账号导不出别区县的明细'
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
