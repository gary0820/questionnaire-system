<template>
  <div class="dashboard">
    <!-- 欢迎条：身份信息直接来自 store，和顶栏是同一个来源 -->
    <div class="welcome">
      <div class="hello">你好，{{ displayName || '—' }}</div>
      <div class="sub">
        {{ identityText }} ｜ 当前账号可查看全部数据（2026-10-19 起取消按辖区限权）
      </div>
    </div>

    <el-card shadow="never">
      <div slot="header">提交量（示例数据，验证 ECharts 可用）</div>
      <div ref="chart" style="width: 100%; height: 260px;"></div>
    </el-card>

    <el-card shadow="never" class="roadmap">
      <div slot="header">当前进度</div>
      <p>阶段 1（打地基）已完成：统一返回体、参数校验、登录认证（JWT + Redis）、后台管理框架（菜单按角色渲染，admin / viewer 两级）。</p>
      <p>答卷端登录已完成：选身份 → 选问卷 → 账号 + 密码，能答哪些卷由角色 × 问卷映射表决定。</p>
      <p>下一步：阶段 2 题库 —— 后台录题与题库 JSON 契约。</p>
    </el-card>
  </div>
</template>

<script>
import * as echarts from 'echarts'

export default {
  name: 'HomeView',

  data() {
    return {
      chart: null
    }
  },

  computed: {
    displayName() {
      return this.$store.getters.displayName
    },
    identityText() {
      return this.$store.getters.identityText
    }
  },

  mounted() {
    this.initChart()
  },

  beforeDestroy() {
    if (this.chart) {
      this.chart.dispose()
      this.chart = null
    }
  },

  methods: {
    initChart() {
      this.chart = echarts.init(this.$refs.chart)
      this.chart.setOption({
        title: { text: '提交量（示例）', textStyle: { fontSize: 14 } },
        tooltip: { trigger: 'axis' },
        grid: { left: 40, right: 20, top: 50, bottom: 30 },
        xAxis: { type: 'category', data: ['小学', '初中'] },
        yAxis: { type: 'value' },
        series: [
          {
            name: '已提交',
            type: 'bar',
            barWidth: 48,
            data: [120, 90],
            itemStyle: { color: '#c0392b' }
          }
        ]
      })
    }
  }
}
</script>

<style scoped>
.welcome {
  margin-bottom: 16px;
}

.hello {
  font-size: 20px;
  color: #303133;
  margin-bottom: 6px;
}

.sub {
  font-size: 13px;
  color: #909399;
}

.roadmap {
  margin-top: 16px;
}

.roadmap p {
  margin: 6px 0;
  font-size: 14px;
  color: #606266;
  line-height: 1.7;
}
</style>
