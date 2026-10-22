<template>
  <base-chart :option="option" :height="height" :empty="!list.length" />
</template>

<script>
/**
 * 提交趋势（折线 + 面积）
 *
 * 用途不是"好看"，而是**发现异常**：
 *   · 正常曲线是开考后 30 分钟陡升、之后缓慢爬升；
 *   · 如果某一小时突然垂直上去，通常是"老师统一代填"；
 *   · 如果全天几乎为零，说明通知没到位或账号发错了。
 * 所以 x 轴按时间顺序原样铺，不做聚合、不排序 —— 排序会把这个信号抹掉。
 */
import BaseChart from './BaseChart.vue'

export default {
  name: 'TrendLineChart',

  components: { BaseChart },

  props: {
    /** [{ time: '10-20 09:00', count: 120 }] */
    points: { type: Array, default: () => [] },
    height: { type: [String, Number], default: 300 },
    name: { type: String, default: '提交量' }
  },

  computed: {
    list () {
      return (this.points || []).filter(p => p && p.time !== undefined)
    },

    option () {
      return {
        grid: { left: 8, right: 20, top: 24, bottom: 8, containLabel: true },
        tooltip: {
          trigger: 'axis',
          formatter: params => {
            const p = params[0]
            return p.name + '<br/>' + this.name + '：' + p.value + ' 份'
          }
        },
        xAxis: {
          type: 'category',
          boundaryGap: false,
          data: this.list.map(p => p.time),
          axisLine: { lineStyle: { color: '#e4e7ed' } },
          axisTick: { show: false },
          axisLabel: {
            color: '#909399',
            fontSize: 11,
            // 时间点多时自动隔几个标一个，避免标签重叠成黑块
            interval: 'auto'
          }
        },
        yAxis: {
          type: 'value',
          name: '份',
          nameTextStyle: { color: '#909399', fontSize: 12 },
          axisLine: { show: false },
          axisTick: { show: false },
          splitLine: { lineStyle: { color: '#f2f6fc' } },
          axisLabel: { color: '#909399', fontSize: 12 }
        },
        series: [
          {
            name: this.name,
            type: 'line',
            smooth: true,
            showSymbol: this.list.length <= 30,
            symbolSize: 5,
            lineStyle: { width: 2, color: '#409eff' },
            itemStyle: { color: '#409eff' },
            areaStyle: {
              color: {
                type: 'linear',
                x: 0,
                y: 0,
                x2: 0,
                y2: 1,
                colorStops: [
                  { offset: 0, color: 'rgba(64,158,255,0.28)' },
                  { offset: 1, color: 'rgba(64,158,255,0.02)' }
                ]
              }
            },
            data: this.list.map(p => p.count)
          }
        ]
      }
    }
  }
}
</script>
