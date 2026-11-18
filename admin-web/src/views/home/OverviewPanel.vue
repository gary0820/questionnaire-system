<template>
  <div v-loading="loading || questionnairesLoading" class="dashboard">
    <!-- 问卷切换 + 刷新 -->
    <div class="panel-toolbar">
      <span v-if="questionnaires.length === 1" class="dashboard__single-questionnaire">
        {{ questionnaires[0].name }}
      </span>
      <el-select v-else v-model="questionnaireId" size="small" class="dashboard__select"
        placeholder="选择问卷" :disabled="!questionnaires.length">
        <el-option
          v-for="item in questionnaires"
          :key="item.id"
          :label="item.name"
          :value="item.id"
        />
      </el-select>
      <el-button size="small" icon="el-icon-refresh" :loading="questionnairesLoading"
        @click="refresh">刷新</el-button>
      <el-button v-permission="'survey:report:export'" size="small" :disabled="!questionnaireId"
        :loading="exporting" @click="exportSummary">导出辖区汇总</el-button>
      <span v-if="overview.lastSubmitTime" class="dashboard__hint">
        最后一次提交：{{ overview.lastSubmitTime }}
      </span>
    </div>

    <template v-if="questionnaires.length">
      <section-card v-if="dashboardError" title="统计数据加载失败">
        <empty-state icon="el-icon-warning-outline" :text="dashboardError">
          <el-button type="primary" size="small" icon="el-icon-refresh" @click="load">重新加载</el-button>
        </empty-state>
      </section-card>

      <section-card v-else-if="!dashboardLoaded" title="正在加载统计数据">
        <empty-state icon="el-icon-loading" text="正在统计当前问卷的提交情况，请稍候。" />
      </section-card>

      <template v-else>
        <!-- 指标卡 -->
        <div class="dashboard__stats">
          <stat-card label="应填人数" :value="overview.total" unit="人" desc="该卷挂的角色下的启用账号" icon="el-icon-user" />
          <stat-card label="已提交" :value="overview.submitted" unit="人" desc="当前有效名单内按人去重，一人多交只算一次" tone="success" icon="el-icon-document-checked" />
          <stat-card label="完成率" :value="overviewRateText" desc="已提交 / 应填" tone="warning" icon="el-icon-pie-chart" />
          <stat-card label="多次提交" :value="overview.repeat" unit="人" desc="提交次数 ≥2 的人，取最新一次" tone="info" icon="el-icon-refresh-left" />
        </div>

        <el-row :gutter="16">
          <el-col :xs="24" :sm="24" :md="8">
            <chart-panel title="整体完成率" desc="含未提交部分">
              <progress-ring :submitted="overview.submitted" :total="overview.total" :height="272" />
            </chart-panel>
          </el-col>

          <el-col :xs="24" :sm="24" :md="16">
            <chart-panel title="辖区进度" :desc="regionChartDescription">
              <region-compare-chart :rows="regionChartRows" :height="272" />
            </chart-panel>
          </el-col>
        </el-row>

        <chart-panel title="提交人数趋势" :desc="trendDescription">
          <trend-line-chart :points="trendView.points" :height="260" />
        </chart-panel>

        <section-card title="辖区明细">
          <pro-table
            :data="pagedRegions"
            :total="regions.length"
            :page.sync="regionPage"
            :page-size.sync="regionPageSize"
            :show-pager="regions.length > regionPageSize"
            :index="false"
            row-key="_key"
            empty-text="该问卷还没有应填学校"
            @size-change="regionPage = 1"
          >
            <el-table-column prop="area" label="地区 / 学校" min-width="200" />
            <el-table-column prop="total" label="应填" width="110" align="right" />
            <el-table-column prop="submitted" label="已提交" width="110" align="right" />
            <el-table-column label="完成率" min-width="220">
              <template #default="{ row }">
                <div class="dashboard__rate">
                  <el-progress
                    :percentage="barRateOf(row)"
                    :stroke-width="8"
                    :color="rateOf(row) < 60 ? '#f56c6c' : '#409eff'"
                    :show-text="false"
                  />
                  <span class="dashboard__rate-text" :class="{ 'is-low': rateOf(row) < 60 }">
                    {{ rateTextOf(row) }}
                  </span>
                </div>
              </template>
            </el-table-column>
            <el-table-column v-if="!narrowScreen" label="未提交" width="110" align="right">
              <template #default="{ row }">{{ Math.max((row.total || 0) - (row.submitted || 0), 0) }}</template>
            </el-table-column>
          </pro-table>
        </section-card>
      </template>
    </template>

    <section-card v-else-if="questionnairesLoading" title="正在加载问卷">
      <empty-state icon="el-icon-loading" text="正在获取当前账号可查看的问卷，请稍候。" />
    </section-card>

    <section-card v-else-if="questionnairesError" title="问卷加载失败">
      <empty-state icon="el-icon-warning-outline" :text="questionnairesError">
        <el-button type="primary" size="small" icon="el-icon-refresh" @click="loadQuestionnaires">重新加载</el-button>
      </empty-state>
    </section-card>

    <section-card v-else-if="questionnairesLoaded" title="暂无可查看问卷">
      <empty-state text="当前授权机构内没有已发布问卷及应填人员，请确认机构范围、答卷身份和问卷发布状态。">
        <el-button size="small" icon="el-icon-refresh" @click="loadQuestionnaires">重新加载</el-button>
      </empty-state>
    </section-card>
  </div>
</template>

<script>
/**
 * 总览面板（首页唯一的页签）
 *
 * 一眼看清「谁交了、谁没交、交得怎么样」。数据由 report 服务实时聚合，不建汇总表。
 * 结构：问卷切换 → 指标卡 → 两张主图 → 趋势 → 市州明细（可展开区县）。
 * 图表全部走 ChartPanel 插槽 + 业务图组件，页面里没有一行 echarts 配置。
 *
 * dashboard 一次返回三块数据（详见 api/report.js）：
 *   overview → 指标卡 + 完成率环
 *   regions  → 各市州柱状图 + 明细表（每行带 children 即下属区县）
 *   trend    → 趋势折线
 *
 * ⚠️ 口径提醒：region 的市州行数字 = 其 children 区县之和，两者在明细表里上下并排显示。
 * 如果哪天发现对不上，先查后端两条 SQL 是不是同一套 JOIN/WHERE，别在这里做补偿。
 */
import SectionCard from '@/components/base/SectionCard.vue'
import ProTable from '@/components/base/ProTable.vue'
import StatCard from '@/components/chart/StatCard.vue'
import ChartPanel from '@/components/chart/ChartPanel.vue'
import ProgressRing from '@/components/chart/ProgressRing.vue'
import RegionCompareChart from '@/components/chart/RegionCompareChart.vue'
import TrendLineChart from '@/components/chart/TrendLineChart.vue'
import { getReportDashboard, getScopedQuestionnaires } from '@/api/report'
import { protectedDownload } from '@/utils/protectedDownload'
import { displayErrorMessage } from '@shared/errorMessages.mjs'
import { withReportRowKeys } from '@/utils/reportRows.mjs'
import { buildAdaptiveTrend } from '@/utils/trendBuckets.mjs'
import { completionRate, completionRateText } from '@/utils/reportRate.mjs'
import EmptyState from '@/components/base/EmptyState.vue'

export default {
  name: 'OverviewPanel',

  components: {
    SectionCard, ProTable, EmptyState,
    StatCard, ChartPanel, ProgressRing, RegionCompareChart, TrendLineChart
  },

  data () {
    return {
      loading: false,
      questionnairesLoading: true,
      exporting: false,
      questionnaireId: null,
      questionnaires: [],
      questionnairesLoaded: false,
      questionnairesError: '',
      dashboardLoaded: false,
      dashboardError: '',
      questionnaireRequestSequence: 0,
      dashboardRequestSequence: 0,

      overview: { total: 0, submitted: 0, rate: 0, repeat: 0 },
      regions: [],
      regionPage: 1,
      regionPageSize: 10,
      trend: []
    }
  },

  computed: {
    /** 先取最细的小时数据，再由 trendView 按实际跨度自适应聚合。 */
    bucket () {
      return 'hour'
    },

    /** 长周期自动收敛到天/周/月，避免几千个小时点挤在坐标轴上。 */
    trendView () {
      return buildAdaptiveTrend(this.trend)
    },

    trendDescription () {
      return `${this.trendView.unitLabel}聚合，每人取最新一次提交时间`
    },

    /** 图表只展示应填人数前 12 项，避免区县/学校过多时横轴不可读。 */
    regionChartRows () {
      return [...this.regions]
        .sort((a, b) => (Number(b.total) || 0) - (Number(a.total) || 0))
        .slice(0, 12)
    },

    regionChartDescription () {
      return this.regions.length > 12
        ? `按应填人数展示前 12 项，共 ${this.regions.length} 项；全部数据见下方分页明细`
        : '灰柱应填、蓝柱已提交、柱顶完成率'
    },

    pagedRegions () {
      const start = (this.regionPage - 1) * this.regionPageSize
      return this.regions.slice(start, start + this.regionPageSize)
    },

    /**
     * 顶部指标卡的完成率。
     *
     * 开考初期只交了几份，相对十几万的应填基数是万分之几，四舍五入就是 0%，
     * 看着像"一份都没交"。真有提交时写 <0.1%，只有确实为 0 才写 0%。
     * 与环形图、辖区进度柱共用同一口径，三处数字不能互相打架。
     */
    overviewRateText () {
      // 百分比是进度指标，最多显示 100%；原始已提交/应填人数仍照实展示。
      return completionRateText(this.overview.submitted, this.overview.total)
    }
  },

  watch: {
    questionnaireId (value) {
      if (value) {
        this.load()
        return
      }
      this.dashboardRequestSequence += 1
      this.loading = false
      this.dashboardLoaded = false
      this.dashboardError = ''
    }
  },

  created () {
    this.loadQuestionnaires()
    // 开考当天这个页面会常驻在大屏上，靠静默轮询把新提交带出来；
    // 切到后台标签页时 refreshQuietly 自己会跳过，不空转。
    this.autoRefreshTimer = window.setInterval(() => this.refreshQuietly(), 60000)
  },

  methods: {
    async refresh () {
      if (this.questionnairesLoading || this.loading) return
      await this.loadQuestionnaires()
    },

    /**
     * 静默刷新：只换数据，不动 loading / dashboardLoaded。
     *
     * 不直接调 load()：它会置 loading 并把整块内容换成「正在统计当前问卷」，
     * 每 60 秒闪一次没法看。失败也不清屏 —— 用户没主动操作，
     * 不该因为一次网络抖动把屏上已有的数字全抹掉。
     */
    async refreshQuietly () {
      if (document.hidden || this.loading || !this.dashboardLoaded || !this.questionnaireId) return
      const questionnaireId = this.questionnaireId
      const sequence = ++this.dashboardRequestSequence
      try {
        const dashboard = await getReportDashboard(questionnaireId, { bucket: this.bucket })
        if (sequence !== this.dashboardRequestSequence || questionnaireId !== this.questionnaireId) return
        this.overview = dashboard.overview || { total: 0, submitted: 0, rate: 0, repeat: 0 }
        this.regions = this.withRowKey(dashboard.regions || [])
        this.clampRegionPage()
        this.trend = dashboard.trend || []
      } catch (e) {
        // 静默失败，保留屏上数据，等下一轮
      }
    },

    async exportSummary () {
      this.exporting = true
      try {
        await protectedDownload('/report/export?questionnaireId=' + this.questionnaireId, '辖区汇总.csv')
      } catch (error) { this.$message.error(displayErrorMessage(error, '下载失败，请稍后重试')) } finally { this.exporting = false }
    },
    async loadQuestionnaires () {
      const sequence = ++this.questionnaireRequestSequence
      this.questionnairesLoading = true
      this.questionnairesLoaded = false
      this.questionnairesError = ''
      try {
        const list = await getScopedQuestionnaires()
        if (sequence !== this.questionnaireRequestSequence) return
        this.questionnaires = (list || [])
          .filter((q) => q && q.status === 1)
          .sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0))
      } catch (e) {
        if (sequence !== this.questionnaireRequestSequence) return
        this.questionnaires = []
        this.questionnairesError = '问卷加载失败，请稍后点击刷新重试。'
      } finally {
        if (sequence === this.questionnaireRequestSequence) {
          this.questionnairesLoading = false
          this.questionnairesLoaded = true
        }
      }
      if (sequence !== this.questionnaireRequestSequence) return
      if (this.questionnaires.length) {
        const stillVisible = this.questionnaires.some(item => item.id === this.questionnaireId)
        if (!stillVisible) this.questionnaireId = this.questionnaires[0].id
        else await this.load()
      } else {
        this.questionnaireId = null
        this.dashboardLoaded = false
        this.dashboardError = ''
      }
    },

    async load () {
      if (!this.questionnaireId) return
      const sequence = ++this.dashboardRequestSequence
      const questionnaireId = this.questionnaireId
      this.loading = true
      this.dashboardLoaded = false
      this.dashboardError = ''
      try {
        const dashboard = await getReportDashboard(questionnaireId, { bucket: this.bucket })
        if (sequence !== this.dashboardRequestSequence || questionnaireId !== this.questionnaireId) return
        this.overview = dashboard.overview || { total: 0, submitted: 0, rate: 0, repeat: 0 }
        this.regions = this.withRowKey(dashboard.regions || [])
        this.regionPage = 1
        this.trend = dashboard.trend || []
        this.dashboardLoaded = true
      } catch (e) {
        if (sequence !== this.dashboardRequestSequence || questionnaireId !== this.questionnaireId) return
        // 错误提示由 request 拦截器统一弹出，这里只把数据清空，避免旧数字留在屏上
        this.overview = { total: 0, submitted: 0, rate: 0, repeat: 0 }
        this.regions = []
        this.trend = []
        this.dashboardError = '统计数据暂时无法加载，请稍后重试。'
      } finally {
        if (sequence === this.dashboardRequestSequence && questionnaireId === this.questionnaireId) {
          this.loading = false
        }
      }
    },

    /**
     * el-table 的树形展开靠两件事：row-key 唯一 + 行上有 children 数组（默认 tree-props 就认它）。
     *
     * 后端已经按「市州 → 区县」两级返回，这里只补一个唯一 key：
     * 区县名会跨市重名（好几个市都有城关区），只拿 area 当 key 会让两行串到一起。
     */
    withRowKey (rows) {
      return withReportRowKeys(rows)
    },

    clampRegionPage () {
      const pages = Math.max(1, Math.ceil(this.regions.length / this.regionPageSize))
      if (this.regionPage > pages) this.regionPage = pages
    },

    rateOf (row) {
      return completionRate(row.submitted, row.total)
    },

    /**
     * 进度条只认 0~100，超出就画满，不参与文案。
     * 数字本身不封顶：已提交按人数去重后正常不会超过应填，真超了说明名单缩水，照实显示比藏起来好。
     */
    barRateOf (row) {
      return Math.min(100, this.rateOf(row))
    },

    /** 明细表的完成率文案，口径同顶部指标卡：非零但不足 0.1% 写 <0.1% */
    rateTextOf (row) {
      if ((row.total || 0) <= 0) return '—'
      return completionRateText(row.submitted, row.total)
    }
  },

  beforeDestroy () {
    if (this.autoRefreshTimer) {
      window.clearInterval(this.autoRefreshTimer)
      this.autoRefreshTimer = null
    }
    this.questionnaireRequestSequence += 1
    this.dashboardRequestSequence += 1
  }
}
</script>

<style scoped>
.panel-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.dashboard__select {
  width: 200px;
  max-width: 100%;
}

.dashboard__single-questionnaire {
  min-width: 200px;
  height: 32px;
  line-height: 32px;
  padding: 0 12px;
  border: 1px solid #dfe6ef;
  border-radius: 4px;
  background: #fff;
  color: #303133;
  font-size: 13px;
  box-sizing: border-box;
}

.dashboard__hint {
  margin-left: 4px;
  font-size: 12px;
  color: #909399;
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

@media (max-width: 700px) {
  .panel-toolbar {
    align-items: stretch;
  }

  .dashboard__select,
  .dashboard__single-questionnaire,
  .dashboard__hint {
    width: 100%;
    box-sizing: border-box;
  }
}

@media (max-width: 520px) {
  .dashboard__stats {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
