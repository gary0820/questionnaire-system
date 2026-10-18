<template>
  <div class="dashboard">
    <!-- 欢迎条：身份信息直接来自 store，和顶栏是同一个来源 -->
    <div class="welcome">
      <div class="hello">你好，{{ displayName || '—' }}</div>
      <div class="sub">
        {{ identityText }} ｜ 你能看到的数据范围由后端会话决定，前端改参数也扩大不了
      </div>
    </div>

    <el-row :gutter="16">
      <el-col :span="8">
        <el-card shadow="never">
          <div slot="header">环境自检</div>
          <el-button type="primary" size="small" :loading="loading" @click="ping">
            测试后端连通
          </el-button>
          <p v-if="result" class="result">后端返回：{{ result }}</p>
          <p v-if="error" class="error">失败：{{ error }}</p>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card shadow="never">
          <div slot="header">提交量（示例数据，验证 ECharts 可用）</div>
          <div ref="chart" style="width: 100%; height: 260px;"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="roadmap">
      <div slot="header">当前进度</div>
      <p>阶段 1（打地基）已完成：统一返回体、参数校验、登录认证、数据范围过滤、前端登录态。</p>
      <p>阶段 1.6 后台框架已就绪：左侧菜单按角色渲染，省 / 市 / 区账号会自动少几项（题库、名单、系统管理）。</p>
      <p>下一步：阶段 2 答题端 —— 学生 / 教师登录与答题流程。</p>
    </el-card>
  </div>
</template>

<script>
import request from '@/utils/request'
import * as echarts from 'echarts'

export default {
  name: 'HomeView',

  data() {
    return {
      loading: false,
      result: '',
      error: '',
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
    async ping() {
      this.loading = true
      this.result = ''
      this.error = ''
      try {
        // 后端 PingController: GET /api/ping -> "OK"
        this.result = await request.get('/ping')
      } catch (e) {
        this.error = e.message
      } finally {
        this.loading = false
      }
    },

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

.result {
  color: #67c23a;
  font-weight: 500;
}

.error {
  color: #f56c6c;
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
