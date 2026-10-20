<template>
  <page-placeholder
    title="可视化分析"
    phase="阶段 4"
    desc="把统计结果画出来：题目分布、量表均值、区域横向对比、作答质量。图全部实时聚合 answer 表。"
    :points="[
      '单选题：选项分布饼图 / 条形图',
      '量表题：均值、标准差，按区县横向对比',
      '跨问卷 / 跨年度趋势对比',
      '作答质量：直线作答（全选同一项）、注意力题命中识别'
    ]"
  />
</template>

<script>
import PagePlaceholder from '@/components/PagePlaceholder.vue'

export default {
  name: 'VisualAnalysisView',
  components: { PagePlaceholder }
}
</script>
