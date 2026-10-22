<template>
  <base-chart :option="option" :height="height" :empty="!list.length" />
</template>

<script>
/**
 * 区域对比（按市州 / 区县）
 *
 * 两条柱：灰柱是应填人数（分母），蓝柱是已提交，柱顶标完成率。
 * 只画完成率一条线会看不出"人少的地区"和"人多的地区"的差别 ——
 * 一个 120 人完成 90% 的县，和一个 2 万人完成 88% 的市，催报优先级完全不同。
 *
 * 区域超过 8 个时自动旋转 x 轴标签；超过 15 个建议改用"表格 + 排序"，
 * 柱状图在这个量级已经很难读了（这不是组件的问题，是图形本身的极限）。
 */
import BaseChart from './BaseChart.vue'

export default {
  name: 'RegionCompareChart',

  components: { BaseChart },

  props: {
    /** [{ area: '贵阳市', submitted: 1200, total: 1350 }] */
    rows: { type: Array, default: () => [] },
    height: { type: [String, Number], default: 320 }
  },

  computed: {
    list () {
      return (this.rows || []).filter(row => row && row.area !== undefined)
    },

    rates () {
      return this.list.map(row => {
        if (!row.total) return 0
        return Math.round((row.submitted / row.total) * 1000) / 10
      })
    },

    option () {
      const areas = this.list.map(row => row.area)
      const rotate = areas.length > 8 ? 32 : 0

      return {
        grid: { left: 8, right: 16, top: 44, bottom: 8, containLabel: true },
        legend: {
          top: 6,
          itemWidth: 10,
          itemHeight: 10,
          textStyle: { fontSize: 12, color: '#606266' },
          data: ['应填', '已提交']
        },
        tooltip: {
          trigger: 'axis',
          axisPointer: { type: 'shadow' },
          formatter: params => {
            const index = params[0].dataIndex
            const row = this.list[index]
            return [
              row.area,
              '应填：' + row.total + ' 人',
              '已提交：' + row.submitted + ' 人',
              '完成率：' + this.rates[index] + '%'
            ].join('<br/>')
          }
        },
        xAxis: {
          type: 'category',
          data: areas,
          axisLine: { lineStyle: { color: '#e4e7ed' } },
          axisTick: { show: false },
          axisLabel: {
            color: '#606266',
            fontSize: 12,
            interval: 0,
            rotate,
            formatter: value => (value.length > 8 ? value.slice(0, 7) + '…' : value)
          }
        },
        yAxis: {
          type: 'value',
          name: '人数',
          nameTextStyle: { color: '#909399', fontSize: 12 },
          axisLine: { show: false },
          axisTick: { show: false },
          splitLine: { lineStyle: { color: '#f2f6fc' } },
          axisLabel: { color: '#909399', fontSize: 12 }
        },
        series: [
          {
            name: '应填',
            type: 'bar',
            barMaxWidth: 20,
            barGap: '10%',
            itemStyle: { color: '#e4e7ed', borderRadius: [2, 2, 0, 0] },
            data: this.list.map(row => row.total)
          },
          {
            name: '已提交',
            type: 'bar',
            barMaxWidth: 20,
            itemStyle: { color: '#409eff', borderRadius: [2, 2, 0, 0] },
            data: this.list.map(row => row.submitted),
            label: {
              show: true,
              position: 'top',
              fontSize: 11,
              color: '#409eff',
              formatter: p => this.rates[p.dataIndex] + '%'
            }
          }
        ]
      }
    }
  }
}
</script>
