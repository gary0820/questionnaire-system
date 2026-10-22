<template>
  <div class="chart-panel">
    <div class="chart-panel__head">
      <div class="chart-panel__titles">
        <span class="chart-panel__title">{{ title }}</span>
        <span v-if="desc" class="chart-panel__desc">{{ desc }}</span>
      </div>

      <div class="chart-panel__actions">
        <slot name="actions"></slot>
        <el-tooltip v-if="exportable" content="下载为图片" placement="top">
          <el-button type="text" icon="el-icon-download" @click="download" />
        </el-tooltip>
      </div>
    </div>

    <!--
      两种用法：
        ① 传 option，组件自己画（简单图，option 在页面拼）
        ② 插槽里放具体图表组件（ProgressRing / TrendLineChart…），
           由它们自己拼 option —— 推荐，业务图逻辑不外泄到页面
      默认插槽有内容时优先用插槽。
    -->
    <div class="chart-panel__body">
      <slot>
        <base-chart
          ref="chart"
          :option="option"
          :height="height"
          :loading="loading"
          :empty="empty"
          :empty-text="emptyText"
          @click="$emit('chart-click', $event)"
        />
      </slot>
    </div>
  </div>
</template>

<script>
/**
 * 图表卡片：标题 + 说明 + 下载图片 + 图表本体
 *
 * 后台汇报场景的刚需是"把图摘出来贴进材料"，
 * 所以每个图都自带导出，而不是让用户去截图（截图会带上页面边框和滚动条）。
 */
import BaseChart from './BaseChart.vue'

export default {
  name: 'ChartPanel',

  components: { BaseChart },

  props: {
    title: { type: String, required: true },
    desc: { type: String, default: '' },
    option: { type: Object, default: null },
    height: { type: [String, Number], default: 300 },
    loading: { type: Boolean, default: false },
    empty: { type: Boolean, default: false },
    emptyText: { type: String, default: '暂无数据' },
    exportable: { type: Boolean, default: true }
  },

  methods: {
    /**
     * 找到真正持有 echarts 实例的 BaseChart。
     *
     * option 模式：本组件的 $refs.chart 就是它。
     * 插槽模式：插槽里的 TrendLineChart 等组件内部各有一个 BaseChart，
     *          必须往下找一层，否则「下载图片」按钮点了没反应。
     */
    findChart () {
      if (this.$refs.chart) return this.$refs.chart

      const walk = vm => {
        if (!vm) return null
        if (vm.$options.name === 'BaseChart') return vm
        for (let i = 0; i < vm.$children.length; i++) {
          const hit = walk(vm.$children[i])
          if (hit) return hit
        }
        return null
      }

      const vnode = this.$slots.default && this.$slots.default[0]
      return walk(vnode && vnode.componentInstance)
    },

    download () {
      const chart = this.findChart()
      if (!chart) return
      const url = chart.getDataURL()
      if (!url) {
        this.$message.warning('图表尚未渲染完成')
        return
      }
      const link = document.createElement('a')
      link.href = url
      // 文件名带上时间，避免连续下载几次全都叫"下载(1).png"
      const stamp = new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')
      link.download = this.title + '-' + stamp + '.png'
      link.click()
    },

    /** 侧栏折叠后父级布局变了，部分浏览器不会触发 ResizeObserver，手动补一次 */
    resize () {
      const chart = this.findChart()
      if (chart) chart.resize()
    }
  }
}
</script>

<style scoped>
.chart-panel {
  background: #fff;
  border-radius: 8px;
  padding: 14px 16px 8px;
}

.chart-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}

.chart-panel__titles {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.chart-panel__title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  white-space: nowrap;
}

.chart-panel__desc {
  font-size: 12px;
  color: #909399;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.chart-panel__actions {
  flex: none;
  display: flex;
  align-items: center;
  gap: 4px;
}
</style>
