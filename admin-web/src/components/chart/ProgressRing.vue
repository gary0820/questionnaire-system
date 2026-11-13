<template>
  <base-chart :option="option" :height="height" :empty="!total" empty-text="暂无提交数据" />
</template>

<script>
/**
 * 完成率环图
 *
 * 用环形而不是进度条：看板首屏要"一眼看清整体进度"，
 * 环图中间那块留白正好放百分比，比横条更省视线移动。
 *
 * 只画两段（已提交 / 未提交），不做按地区多段 —— 多段环图在 9 个市州时
 * 颜色分不清，那种场景应该用 RegionCompareChart。
 */
import BaseChart from './BaseChart.vue'
import { completionRate } from '@/utils/reportRate.mjs'

export default {
  name: 'ProgressRing',

  components: { BaseChart },

  props: {
    submitted: { type: Number, default: 0 },
    total: { type: Number, default: 0 },
    height: { type: [String, Number], default: 280 }
  },

  computed: {
    percent () {
      return completionRate(this.submitted, this.total)
    },

    /** 环图只画一圈；超出应填的部分不能在图形上再绕一圈。 */
    submittedValue () {
      return Math.min(this.submitted, this.total)
    },

    /** 中心文案：真交了几份却写 0% 会让人以为完全没动，非零量化成 <0.1% */
    percentText () {
      if (this.submitted > 0 && this.percent < 0.1) return '<0.1'
      return String(this.percent)
    },

    pending () {
      return Math.max(this.total - this.submitted, 0)
    },

    option () {
      return {
        tooltip: {
          trigger: 'item',
          formatter: '{b}：{c} 人（{d}%）'
        },
        title: {
          text: this.percentText + '%',
          subtext: '完成率',
          left: 'center',
          top: 'center',
          itemGap: 4,
          textStyle: {
            fontSize: 30,
            fontWeight: 600,
            color: '#303133'
          },
          subtextStyle: {
            fontSize: 12,
            color: '#909399'
          }
        },
        series: [
          {
            type: 'pie',
            radius: ['62%', '82%'],
            center: ['50%', '50%'],
            avoidLabelOverlap: false,
            label: { show: false },
            labelLine: { show: false },
            data: [
              {
                value: this.submittedValue,
                name: '已提交',
                itemStyle: { color: '#409eff', borderRadius: 4 }
              },
              {
                value: this.pending,
                name: '未提交',
                itemStyle: { color: '#ebeef5', borderRadius: 4 }
              }
            ]
          }
        ]
      }
    }
  }
}
</script>
