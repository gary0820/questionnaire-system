<template>
  <base-chart :option="option" :height="height" :empty="!list.length" />
</template>

<script>
/**
 * 单题选项分布（横向条形）
 *
 * 为什么横着放：选项文字通常很长（"完全不符合""比较符合"…），
 * 竖排柱状图的 x 轴标签会挤成一团或者被旋转 45°，可读性差。
 *
 * 入参是**已聚合好的数据**：组件不做取数、不算比例。
 * 这样同一份组件既能给"整卷每题的分布"用，也能给"某题按地区对比"用。
 */
import BaseChart from './BaseChart.vue'

export default {
  name: 'OptionBarChart',

  components: { BaseChart },

  props: {
    /** [{ label: '完全不符合', count: 12, ratio: 8.5 }] */
    options: { type: Array, default: () => [] },
    height: { type: [String, Number], default: 280 },
    /** 条形颜色，按题型可换（如注意力检测题用橙色提示异常） */
    color: { type: String, default: '#409eff' }
  },

  computed: {
    list () {
      return (this.options || []).filter(item => item && item.label !== undefined)
    },

    option () {
      return {
        grid: { left: 8, right: 96, top: 12, bottom: 8, containLabel: true },
        tooltip: {
          trigger: 'axis',
          axisPointer: { type: 'shadow' },
          formatter: params => {
            const p = params[0]
            return p.name + '<br/>' + p.value + ' 人（' + (p.data.ratio || 0) + '%）'
          }
        },
        xAxis: {
          type: 'value',
          show: false
        },
        yAxis: {
          type: 'category',
          // inverse: 让第一个选项显示在最上面，与纸质问卷顺序一致
          inverse: true,
          data: this.list.map(item => item.label),
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: {
            color: '#606266',
            fontSize: 12,
            width: 180,
            overflow: 'truncate'
          }
        },
        series: [
          {
            type: 'bar',
            barMaxWidth: 18,
            data: this.list.map(item => ({
              value: item.count,
              ratio: item.ratio
            })),
            itemStyle: {
              color: this.color,
              borderRadius: [0, 3, 3, 0]
            },
            label: {
              show: true,
              position: 'right',
              fontSize: 12,
              color: '#606266',
              formatter: p => p.value + ' 人 ' + (p.data.ratio || 0) + '%'
            }
          }
        ]
      }
    }
  }
}
</script>
