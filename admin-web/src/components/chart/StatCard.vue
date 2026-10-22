<template>
  <div class="stat-card" :class="'stat-card--' + tone">
    <div class="stat-card__main">
      <div class="stat-card__label">{{ label }}</div>
      <div class="stat-card__value">
        <span class="stat-card__num">{{ displayValue }}</span>
        <span v-if="unit" class="stat-card__unit">{{ unit }}</span>
      </div>
      <div v-if="desc || delta !== null" class="stat-card__foot">
        <span
          v-if="delta !== null"
          class="stat-card__delta"
          :class="deltaClass"
        >
          <i :class="delta >= 0 ? 'el-icon-top' : 'el-icon-bottom'"></i>
          {{ Math.abs(delta) }}{{ deltaUnit }}
        </span>
        <span v-if="desc" class="stat-card__desc">{{ desc }}</span>
      </div>
    </div>

    <i v-if="icon" :class="icon" class="stat-card__icon"></i>
  </div>
</template>

<script>
/**
 * 指标卡（应填人数 / 已提交 / 完成率…）
 *
 * 数字统一走 toLocaleString 加千分位：
 * 27 万人的省级数据，写成 270000 和 270,000 的可读性差一个量级。
 *
 * ⚠️ delta 的配色由 positiveIsGood 决定，默认"涨了是好事"（绿色）。
 *    这套系统里的趋势都是完成率、参与率，涨确实代表好；
 *    将来若做"未提交人数"这类反向指标，传 positive-is-good="false"。
 */
export default {
  name: 'StatCard',

  props: {
    label: { type: String, required: true },
    value: { type: [Number, String], default: 0 },
    unit: { type: String, default: '' },
    desc: { type: String, default: '' },
    /** 环比变化值；null 表示不显示 */
    delta: { type: Number, default: null },
    deltaUnit: { type: String, default: '' },
    positiveIsGood: { type: Boolean, default: true },
    /** 主题色：primary / success / warning / danger / info */
    tone: { type: String, default: 'primary' },
    icon: { type: String, default: '' }
  },

  computed: {
    displayValue () {
      if (typeof this.value !== 'number') return this.value
      return this.value.toLocaleString('zh-CN')
    },

    deltaClass () {
      const isGood = this.delta >= 0 ? this.positiveIsGood : !this.positiveIsGood
      return isGood ? 'is-good' : 'is-bad'
    }
  }
}
</script>

<style scoped>
.stat-card {
  position: relative;
  background: #fff;
  border-radius: 8px;
  padding: 16px 18px;
  overflow: hidden;
  border-left: 3px solid #409eff;
}

.stat-card--success {
  border-left-color: #67c23a;
}

.stat-card--warning {
  border-left-color: #e6a23c;
}

.stat-card--danger {
  border-left-color: #f56c6c;
}

.stat-card--info {
  border-left-color: #909399;
}

.stat-card__label {
  font-size: 13px;
  color: #909399;
  line-height: 1.4;
}

.stat-card__value {
  display: flex;
  align-items: baseline;
  gap: 4px;
  margin-top: 8px;
}

.stat-card__num {
  font-size: 26px;
  font-weight: 600;
  color: #303133;
  font-variant-numeric: tabular-nums;
  line-height: 1.2;
}

.stat-card__unit {
  font-size: 13px;
  color: #909399;
}

.stat-card__foot {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 8px;
  font-size: 12px;
}

.stat-card__delta.is-good {
  color: #67c23a;
}

.stat-card__delta.is-bad {
  color: #f56c6c;
}

.stat-card__desc {
  color: #c0c4cc;
}

.stat-card__icon {
  position: absolute;
  right: 14px;
  bottom: 10px;
  font-size: 40px;
  color: #f2f6fc;
  pointer-events: none;
}
</style>
