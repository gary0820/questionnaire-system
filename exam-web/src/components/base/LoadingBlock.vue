<template>
  <div class="loading-block">
    <div v-for="i in rows" :key="i" class="loading-block__row">
      <span class="loading-block__bar" :style="{ width: widths[i % widths.length] }"></span>
      <span class="loading-block__option"></span>
      <span class="loading-block__option"></span>
    </div>
    <p v-if="text" class="loading-block__text">{{ text }}</p>
  </div>
</template>

<script>
/**
 * 加载占位（骨架屏）
 *
 * 为什么不用 el-skeleton：当前 Element UI 是 2.15.14，
 * el-skeleton 是 2.15.6 之后才补齐的稳定组件，跨小版本用有风险。
 * 这里只用纯 CSS 做三条灰条 + 呼吸动画，零依赖、不会因升级踩坑。
 */
export default {
  name: 'LoadingBlock',

  props: {
    rows: { type: Number, default: 4 },
    text: { type: String, default: '正在加载题目…' }
  },

  data () {
    return {
      // 宽度轮换，避免每行一样长看着像表格
      widths: ['92%', '78%', '85%', '70%']
    }
  }
}
</script>

<style scoped>
.loading-block {
  padding: 8px 4px;
}

.loading-block__row {
  margin-bottom: 22px;
}

.loading-block__bar,
.loading-block__option {
  display: block;
  height: 14px;
  border-radius: 4px;
  background: linear-gradient(90deg, #f2f4f7 25%, #e9edf2 37%, #f2f4f7 63%);
  background-size: 400% 100%;
  animation: lb-shimmer 1.4s ease infinite;
}

.loading-block__bar {
  margin-bottom: 12px;
}

.loading-block__option {
  width: 60%;
  height: 12px;
  margin-bottom: 8px;
  margin-left: 28px;
}

.loading-block__option:last-child {
  width: 48%;
}

.loading-block__text {
  text-align: center;
  font-size: 12px;
  color: #c0c4cc;
}

@keyframes lb-shimmer {
  0% {
    background-position: 100% 50%;
  }

  100% {
    background-position: 0 50%;
  }
}

/* 关掉动画偏好（部分考场设备/系统会开）时不要闪，保持静态灰条 */
@media (prefers-reduced-motion: reduce) {
  .loading-block__bar,
  .loading-block__option {
    animation: none;
  }
}
</style>
