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
        // 封顶 100：分子是库里交过卷的人，分母是当前应签名单，名单缩水时会 >100
        return Math.min(100, Math.round((row.submitted / row.total) * 1000) / 10)
      })
    },

    /**
     * 柱顶百分比文案。
     *
     * 开考初期一个市州可能只交了几份，相对 5 万量级的应填基数是万分之几，
     * 四舍五入后就是 0% —— 看着像"一份没交"。真有提交时写 <0.1%，
     * 只有确实为 0 才写 0%。
     */
    rateTexts () {
      return this.list.map((row, index) => {
        const submitted = Number(row.submitted) || 0
        if (submitted > 0 && this.rates[index] < 0.1) return '<0.1%'
        return this.rates[index] + '%'
      })
    },

    /**
     * 已提交柱的绘制数据。
     *
     * 同样的原因：几份提交换算成柱子高度不足 1 像素，图上完全看不见，
     * 和真的没人交一模一样。这里把非零值抬到约 2.5 像素的可视下限，
     * 0 仍然不画；tooltip 与柱顶标签一律取原始值，不会把人数读错。
     *
     * 本行应填本来就比下限还小（应填 3 交 1）时不抬：抬了会顶成满柱，
     * 和 33.3% 的文案打架，宁可照原比例画得细一点。
     */
    submittedSeries () {
      const maxTotal = Math.max(...this.list.map(row => Number(row.total) || 0), 0)
      const floor = maxTotal * 0.015
      return this.list.map(row => {
        const raw = Number(row.submitted) || 0
        const total = Number(row.total) || 0
        if (raw <= 0) return 0
        // 封顶到应填：交卷多于应填属名单问题，柱子顶到灰柱高度即可，
        // 超出部分没有业务含义（原因在 tooltip 与明细表的警示图标里给）
        const value = total > 0 ? Math.min(raw, total) : raw
        if (value >= floor) return value
        if (total > 0 && total < floor) return value
        return floor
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
            const lines = [
              row.area,
              '应填：' + row.total + ' 人',
              '已提交：' + row.submitted + ' 人',
              '完成率：' + this.rateTexts[index]
            ]
            // 柱子已封顶到灰柱高度，异常要靠这行文字露出来
            if (Number(row.total) > 0 && Number(row.submitted) > Number(row.total)) {
              lines.push('已提交多于应填，请检查该地区的应签名单')
            }
            return lines.join('<br/>')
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
            data: this.submittedSeries,
            label: {
              show: true,
              position: 'top',
              fontSize: 11,
              color: '#409eff',
              formatter: p => this.rateTexts[p.dataIndex]
            }
          }
        ]
      }
    }
  }
}
</script>
