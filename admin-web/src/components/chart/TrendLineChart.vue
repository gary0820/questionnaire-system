<template>
  <base-chart :option="option" :height="height" :empty="!list.length" />
</template>

<script>
/**
 * 提交人数趋势（折线 + 面积）
 *
 * 用途不是"好看"，而是**发现异常**：
 *   · 正常曲线是开考后 30 分钟陡升、之后缓慢爬升；
 *   · 如果某一小时突然垂直上去，通常是"老师统一代填"；
 *   · 如果全天几乎为零，说明通知没到位或账号发错了。
 * 调用方会按时间跨度选择小时/天/周/月粒度；本组件保留时间顺序原样展示。
 */
import BaseChart from './BaseChart.vue'

export default {
  name: 'TrendLineChart',

  components: { BaseChart },

  props: {
    /** [{ time: '10-20 09:00', count: 120 }] */
    points: { type: Array, default: () => [] },
    height: { type: [String, Number], default: 300 },
    name: { type: String, default: '提交人数' }
  },

  computed: {
    list () {
      return (this.points || []).filter(p => p && p.time !== undefined)
    },

    labelInterval () {
      return Math.max(0, Math.ceil(this.list.length / 8) - 1)
    },

    option () {
      return {
        grid: { left: 8, right: 20, top: 24, bottom: 8, containLabel: true },
        tooltip: {
          trigger: 'axis',
          formatter: params => {
            const p = params[0]
            return p.name + '<br/>' + this.name + '：' + p.value + ' 人'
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
            // 最多保留约 8 个时间标签，避免长周期文字重叠。
            interval: this.labelInterval,
            hideOverlap: true
          }
        },
        yAxis: {
          type: 'value',
          name: '人',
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
