<template>
  <page-placeholder
    title="数据看板"
    phase="阶段 4"
    desc="全局一眼看清「谁交了、谁没交、交得怎么样」。数据全部读 stat_summary 预聚合表，不扫明细。"
    :points="[
      '提交进度：应填 / 已提交 / 完成率，按市州与区县下钻',
      '质量预警：答题时长过短、选项全同一项、空缺率异常',
      '大屏式 ECharts 图表（首页指标卡 + 趋势折线 + 区域排行）',
      '数据来源只读 stat_summary，刷新间隔由聚合任务的周期决定'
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
