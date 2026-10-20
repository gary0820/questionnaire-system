<template>
  <page-placeholder
    title="数据看板"
    phase="阶段 4"
    desc="全局一眼看清「谁交了、谁没交、交得怎么样」。数据实时聚合 answer 表，不建汇总表。"
    :points="[
      '提交进度：应填 / 已提交 / 完成率，按市州与区县下钻',
      '质量预警：选项全同一项、注意力检测题命中、提交时间异常集中',
      '大屏式 ECharts 图表（首页指标卡 + 趋势折线 + 区域排行）',
      '数据来源是实时聚合 answer（无汇总表、无缓存延迟）'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'DashboardView',
  components: { PagePlaceholder }
}
</script>
