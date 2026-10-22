<template>
  <div class="base-chart" :style="{ height: heightStyle }" v-loading="loading">
    <div ref="canvas" class="base-chart__canvas"></div>

    <div v-if="showEmpty" class="base-chart__empty">
      <i class="el-icon-data-line"></i>
      <p>{{ emptyText }}</p>
    </div>
  </div>
</template>

<script>
/**
 * ECharts 容器 —— 全后台**唯一** import echarts 的地方
 *
 * 封掉的三件麻烦事：
 * 1. **初始化时机**：容器宽度为 0（在隐藏页签 / v-if 未渲染 / 侧栏动画中）时
 *    echarts.init 会报 "Can't get DOM width or height"，图直接不显示。
 *    这里用 rAF 重试，最多 20 帧。
 * 2. **自适应**：侧栏折叠、窗口缩放、表格展开都要 resize。
 *    用 ResizeObserver 盯容器（比只听 window.resize 准），老浏览器退回 window 事件。
 * 3. **销毁**：不 dispose 会一直持有 canvas 与事件，切换页面十几次后明显卡顿。
 *
 * 约定：业务图组件（OptionBarChart 等）只拼 option，不碰 echarts API。
 */
import * as echarts from 'echarts'

export default {
  name: 'BaseChart',

  props: {
    option: { type: Object, default: null },
    /** 高度：数字按 px 处理 */
    height: { type: [String, Number], default: 300 },
    loading: { type: Boolean, default: false },
    /** 无数据时盖一层空态（option 为空时也要传 true，否则会露出空白画布） */
    empty: { type: Boolean, default: false },
    emptyText: { type: String, default: '暂无数据' },
    autoResize: { type: Boolean, default: true }
  },

  data () {
    return {
      canvasWidth: 0
    }
  },

  computed: {
    heightStyle () {
      return typeof this.height === 'number' ? this.height + 'px' : this.height
    },

    showEmpty () {
      return this.empty && !this.loading
    }
  },

  watch: {
    option: {
      deep: true,
      handler () {
        // notMerge = true：option 结构可能整个换掉（比如从饼图变柱图），
        // 合并模式会残留上一份配置的 series，出现"两根图叠着"
        this.render(true)
      }
    },

    height () {
      this.resize()
    }
  },

  mounted () {
    this.initWithRetry(20)
  },

  beforeDestroy () {
    this.destroy()
  },

  methods: {
    initWithRetry (retry) {
      const el = this.$refs.canvas
      if (!el) return

      // 容器还没撑开（隐藏页签 / 父级 v-if 未渲染）时不要初始化，否则图会 0 尺寸
      if (!el.clientWidth || !el.clientHeight) {
        if (retry > 0) {
          this.rafId = window.requestAnimationFrame(() => this.initWithRetry(retry - 1))
        }
        return
      }

      this.chart = echarts.init(el)
      this.chart.on('click', params => this.$emit('click', params))
      this.render(false)
      this.bindResize()
    },

    render (notMerge) {
      if (!this.chart || !this.option) return
      this.chart.setOption(this.option, notMerge === true)
    },

    bindResize () {
      const el = this.$refs.canvas
      if (!el) return

      if (this.autoResize && typeof window.ResizeObserver !== 'undefined') {
        this.observer = new window.ResizeObserver(() => this.resize())
        this.observer.observe(el)
      }

      // window.resize 兜底：ResizeObserver 不支持的旧内核，以及侧栏折叠这类
      // 由父级布局变化引起的尺寸变化（部分情况下 ResizeObserver 会漏）
      this.onWindowResize = () => this.resize()
      window.addEventListener('resize', this.onWindowResize)
    },

    resize () {
      if (!this.chart) {
        // 还没初始化成功（容器一直是隐藏的），等它显示时的下一帧再试
        if (!this.rafId) this.initWithRetry(10)
        return
      }
      this.chart.resize()
    },

    /** 导出图片（ChartPanel 的"下载"按钮用） */
    getDataURL () {
      if (!this.chart) return ''
      return this.chart.getDataURL({ pixelRatio: 2, backgroundColor: '#fff' })
    },

    /** 想直接操作 echarts 实例时的逃生口（例如 dispatchAction 高亮） */
    getInstance () {
      return this.chart
    },

    destroy () {
      if (this.rafId) {
        window.cancelAnimationFrame(this.rafId)
        this.rafId = null
      }
      if (this.observer) {
        this.observer.disconnect()
        this.observer = null
      }
      if (this.onWindowResize) {
        window.removeEventListener('resize', this.onWindowResize)
        this.onWindowResize = null
      }
      if (this.chart) {
        this.chart.dispose()
        this.chart = null
      }
    }
  }
}
</script>

<style scoped>
.base-chart {
  position: relative;
  width: 100%;
}

.base-chart__canvas {
  width: 100%;
  height: 100%;
}

.base-chart__empty {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: #fff;
  color: #c0c4cc;
}

.base-chart__empty i {
  font-size: 32px;
}

.base-chart__empty p {
  margin: 8px 0 0;
  font-size: 13px;
  color: #909399;
}
</style>
