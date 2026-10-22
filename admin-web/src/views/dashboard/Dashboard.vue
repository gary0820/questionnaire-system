<template>
  <div class="dashboard">
    <page-header
      title="数据看板"
      desc="一眼看清「谁交了、谁没交、交得怎么样」。数据实时聚合 answer，不建汇总表。"
    >
      <template #actions>
        <el-select v-model="questionnaireId" size="small" class="dashboard__select" placeholder="选择问卷">
          <el-option
            v-for="item in questionnaires"
            :key="item.id"
            :label="item.name"
            :value="item.id"
          />
        </el-select>
        <el-button size="small" icon="el-icon-refresh" @click="reload">刷新</el-button>
      </template>
    </page-header>

    <!-- 指标卡 -->
    <div class="dashboard__stats">
      <stat-card label="应填人数" :value="overview.total" unit="人" desc="该卷挂的角色下的启用账号" icon="el-icon-user" />
      <stat-card label="已提交" :value="overview.submitted" unit="份" :delta="12" delta-unit="%" tone="success" icon="el-icon-document-checked" />
      <stat-card label="完成率" :value="overview.rate + '%'" desc="已提交 / 应填" tone="warning" icon="el-icon-pie-chart" />
      <stat-card label="多次提交" :value="overview.repeat" unit="人" desc="只算最新一次" tone="info" icon="el-icon-refresh-left" />
    </div>

    <el-row :gutter="16">
      <el-col :span="8">
        <chart-panel title="整体完成率" desc="含未提交部分">
          <progress-ring :submitted="overview.submitted" :total="overview.total" :height="272" />
        </chart-panel>
      </el-col>

      <el-col :span="16">
        <chart-panel title="各市州进度" desc="灰柱应填、蓝柱已提交、柱顶完成率">
          <region-compare-chart :rows="regions" :height="272" />
        </chart-panel>
      </el-col>
    </el-row>

    <chart-panel title="提交趋势" desc="按小时聚合，垂直陡升通常是统一组织填报">
      <trend-line-chart :points="trend" :height="260" />
    </chart-panel>

    <section-card title="市州明细" desc="完成率低于 60% 的会标红，便于催报">
      <pro-table :data="regions" :total="regions.length" :show-pager="false" :page-size="regions.length">
        <el-table-column prop="area" label="市州" min-width="120" />
        <el-table-column prop="total" label="应填" width="110" align="right" />
        <el-table-column prop="submitted" label="已提交" width="110" align="right" />
        <el-table-column label="完成率" min-width="220">
          <template #default="{ row }">
            <div class="dashboard__rate">
              <el-progress
                :percentage="rateOf(row)"
                :stroke-width="8"
                :color="rateOf(row) < 60 ? '#f56c6c' : '#409eff'"
                :show-text="false"
              />
              <span class="dashboard__rate-text" :class="{ 'is-low': rateOf(row) < 60 }">
                {{ rateOf(row) }}%
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="未提交" width="110" align="right">
          <template #default="{ row }">{{ Math.max(row.total - row.submitted, 0) }}</template>
        </el-table-column>
      </pro-table>
    </section-card>
  </div>
</template>

<script>
/**
 * 数据看板
 *
 * 结构：筛选 → 指标卡 → 两张主图 → 趋势 → 明细表（可下钻）。
 * 图表全部走 ChartPanel 插槽 + 业务图组件，页面里没有一行 echarts 配置。
 *
 * ⚠️ 数据是示例值（report 服务未实现）。真实接口规划：
 *    GET /api/report/overview?questionnaireId=
 *    GET /api/report/region?questionnaireId=
 *    GET /api/report/trend?questionnaireId=
 */
import PageHeader from '@/components/base/PageHeader.vue'
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import StatCard from '@/components/chart/StatCard.vue'
import ChartPanel from '@/components/chart/ChartPanel.vue'
import ProgressRing from '@/components/chart/ProgressRing.vue'
import RegionCompareChart from '@/components/chart/RegionCompareChart.vue'
import TrendLineChart from '@/components/chart/TrendLineChart.vue'

export default {
  name: 'DashboardView',

  components: {
    PageHeader, SectionCard, ProTable,
    StatCard, ChartPanel, ProgressRing, RegionCompareChart, TrendLineChart
  },

  data () {
    return {
      questionnaireId: 1,

      // TODO 接 GET /api/question/list（question 服务）
      questionnaires: [
        { id: 1, name: '小学学生问卷' },
        { id: 2, name: '初中学生问卷' },
        { id: 3, name: '小学教师问卷' }
      ],

      overview: { total: 270000, submitted: 183542, rate: 68.0, repeat: 3120 },

      regions: [
        { area: '贵阳市', submitted: 42000, total: 51000 },
        { area: '遵义市', submitted: 38000, total: 62000 },
        { area: '六盘水市', submitted: 21000, total: 33000 },
        { area: '安顺市', submitted: 15000, total: 24000 },
        { area: '毕节市', submitted: 26000, total: 45000 },
        { area: '铜仁市', submitted: 18000, total: 28000 },
        { area: '黔西南州', submitted: 12000, total: 15000 },
        { area: '黔东南州', submitted: 6000, total: 8000 },
        { area: '黔南州', submitted: 5542, total: 4000 }
      ],

      trend: [
        { time: '08:00', count: 1200 },
        { time: '09:00', count: 18600 },
        { time: '10:00', count: 24300 },
        { time: '11:00', count: 12800 },
        { time: '12:00', count: 4200 },
        { time: '13:00', count: 9600 },
        { time: '14:00', count: 21000 },
        { time: '15:00', count: 17400 }
      ]
    }
  },

  methods: {
    rateOf (row) {
      if (!row.total) return 0
      return Math.min(100, Math.round((row.submitted / row.total) * 1000) / 10)
    },

    reload () {
      // TODO 这里换成真实请求；现在只是给个反馈，避免"点了没反应"
      this.$message.success('已刷新（示例数据）')
    }
  }
}
</script>

<style scoped>
.dashboard__select {
  width: 180px;
}

.dashboard__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.dashboard__rate {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dashboard__rate ::v-deep .el-progress {
  flex: 1;
  min-width: 80px;
}

.dashboard__rate-text {
  flex: none;
  width: 46px;
  text-align: right;
  font-size: 12px;
  color: #606266;
  font-variant-numeric: tabular-nums;
}

.dashboard__rate-text.is-low {
  color: #f56c6c;
  font-weight: 600;
}

@media (max-width: 1100px) {
  .dashboard__stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
