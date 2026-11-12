<template>
  <div class="ring">
    <base-chart :option="option" :height="height" :empty="!total" empty-text="暂无提交数据" />
    <p v-if="overflow" class="ring__warn">
      已提交 {{ submitted }} 人，多于应填的 {{ total }} 人，请检查应签名单
    </p>
  </div>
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
      if (!this.total) return 0
      // 封顶 100：分子是库里交过卷的人，分母是当前启用的应签名单，
      // 有人交完卷被停用或移出名单时分子会大于分母，不封顶会显示 >100%，
      // 而环本身最多画满一圈，字和图形自相矛盾。
      return Math.min(100, Math.round((this.submitted / this.total) * 1000) / 10)
    },

    /** 已提交多于应填：两个数不是同一批人，提示去查名单 */
    overflow () {
      return this.total > 0 && this.submitted > this.total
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
                value: this.submitted,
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

<style scoped>
/* 异常提示：橙色而非红色 —— 不是算错，是分子分母口径不一致，需要人去查名单 */
.ring__warn {
  margin: -6px 0 0;
  font-size: 12px;
  line-height: 1.5;
  color: #e6a23c;
  text-align: center;
}
</style>
