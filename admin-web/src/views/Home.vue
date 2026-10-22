<template>
  <div class="home">
    <!-- 欢迎条：身份信息与顶栏同一个来源（store），不重复请求 -->
    <div class="home__welcome">
      <div class="home__hello">你好，{{ displayName || '—' }}</div>
      <div class="home__sub">
        {{ identityText }} ｜ 当前账号可查看全部数据（2026-10-19 起取消按辖区限权）
      </div>
    </div>

    <!-- 四个核心指标 -->
    <div class="home__stats">
      <stat-card
        label="应填人数"
        :value="overview.total"
        unit="人"
        desc="全部启用账号"
        icon="el-icon-user"
      />
      <stat-card
        label="已提交"
        :value="overview.submitted"
        unit="份"
        :delta="12"
        delta-unit="%"
        tone="success"
        icon="el-icon-document-checked"
      />
      <stat-card
        label="完成率"
        :value="overview.rate + '%'"
        desc="距截止还有 3 天"
        tone="warning"
        icon="el-icon-pie-chart"
      />
      <stat-card
        label="未提交"
        :value="overview.missing"
        unit="人"
        :delta="-8"
        delta-unit="%"
        :positive-is-good="false"
        tone="danger"
        icon="el-icon-warning-outline"
      />
    </div>

    <chart-panel
      title="近 7 天提交趋势"
      desc="按日聚合，用来发现「通知没到位」和「集中代填」两种异常"
    >
      <trend-line-chart :points="trend" :height="260" />
    </chart-panel>

    <el-row :gutter="16">
      <el-col :span="12">
        <section-card title="快捷入口" desc="按当前角色可进的页面">
          <div class="home__quick">
            <el-button
              v-for="link in quickLinks"
              :key="link.path"
              size="small"
              @click="$router.push(link.path)"
            >
              <i :class="link.icon"></i>
              {{ link.label }}
            </el-button>
          </div>
        </section-card>
      </el-col>

      <el-col :span="12">
        <section-card title="需要注意" desc="开工前必须处理的几件事">
          <ul class="home__todo">
            <li v-for="(item, i) in todos" :key="i">{{ item }}</li>
          </ul>
        </section-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
/**
 * 工作台
 *
 * 定位：登录后第一屏，只回答"整体怎么样、我该去哪儿"。
 * 详细下钻在「数据看板」，这里不堆图。
 *
 * 原来这一版把 echarts 直接写在页面里（自己 init / dispose / setOption），
 * 现在统一交给 ChartPanel + TrendLineChart —— 页面不再认识 echarts。
 *
 * ⚠️ 数据是示例值。report 服务的 GET /api/report/overview 与 /api/report/trend
 *    就绪后，把 data() 换成 created() 里的一次请求即可。
 */
import StatCard from '@/components/chart/StatCard.vue'
import ChartPanel from '@/components/chart/ChartPanel.vue'
import TrendLineChart from '@/components/chart/TrendLineChart.vue'
import SectionCard from '@/components/base/SectionCard.vue'

export default {
  name: 'HomeView',

  components: { StatCard, ChartPanel, TrendLineChart, SectionCard },

  data () {
    return {
      // TODO 接 GET /api/report/overview
      overview: {
        total: 270000,
        submitted: 183542,
        rate: 68.0,
        missing: 86458
      },

      // TODO 接 GET /api/report/trend?days=7
      trend: [
        { time: '10-16', count: 12400 },
        { time: '10-17', count: 21800 },
        { time: '10-18', count: 34600 },
        { time: '10-19', count: 41200 },
        { time: '10-20', count: 38500 },
        { time: '10-21', count: 26400 },
        { time: '10-22', count: 8642 }
      ],

      quickLinks: [
        { label: '数据看板', path: '/dashboard', icon: 'el-icon-s-data' },
        { label: '名单管理', path: '/roster', icon: 'el-icon-user' },
        { label: '数据查询', path: '/query', icon: 'el-icon-search' },
        { label: '数据导出', path: '/export', icon: 'el-icon-download' }
      ],

      todos: [
        'auth / question / exam / report 四个服务的业务代码还是空壳，页面数据暂时都是示例值',
        'Nacos 两个命名空间（survey-dev / survey-prod）建好并发布 9 份配置，服务才能起来',
        '上线前确认 Redis 是否开了 AOF —— 现在只有定时 RDB，崩了会丢最近会话'
      ]
    }
  },

  computed: {
    displayName () {
      return this.$store.getters.displayName
    },
    identityText () {
      return this.$store.getters.identityText
    }
  }
}
</script>

<style scoped>
.home__welcome {
  margin-bottom: 16px;
}

.home__hello {
  font-size: 20px;
  color: #303133;
  margin-bottom: 6px;
}

.home__sub {
  font-size: 13px;
  color: #909399;
}

.home__stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.home__quick {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.home__todo {
  margin: 0;
  padding-left: 18px;
  font-size: 13px;
  color: #606266;
  line-height: 2;
}

@media (max-width: 1100px) {
  .home__stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
