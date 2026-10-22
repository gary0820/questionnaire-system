<template>
  <div class="home">
    <page-header
      title="首页"
      desc="数据分析总入口：总览、单题分析、数据导出。答卷逐条查看在「答卷管理」。统计口径默认取每人每卷最后一次提交。"
    />

    <el-tabs v-model="activeTab" class="home__tabs">
      <el-tab-pane label="总览" name="overview" lazy>
        <overview-panel />
      </el-tab-pane>
      <el-tab-pane label="单题分析" name="analysis" lazy>
        <analysis-panel />
      </el-tab-pane>
      <el-tab-pane label="数据导出" name="export" lazy>
        <export-panel />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script>
/**
 * 首页（数据分析）
 *
 * 原「数据看板 / 可视化分析 / 数据导出」三个独立页面并入这里，
 * 一个页签一个面板，面板实现各自独立（views/home/ 下）。
 * 原「数据查询」没有并入：它与 answer 表一一对应，按「一表一页」
 * 落在独立的「答卷管理」页，避免两处维护同一张表。
 * 页签懒加载：不在当前页签的图表不初始化，避免隐藏容器里算不出尺寸。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import OverviewPanel from './home/OverviewPanel.vue'
import AnalysisPanel from './home/AnalysisPanel.vue'
import ExportPanel from './home/ExportPanel.vue'

export default {
  name: 'HomeView',

  components: { PageHeader, OverviewPanel, AnalysisPanel, ExportPanel },

  data () {
    return {
      activeTab: 'overview'
    }
  }
}
</script>

<style scoped>
.home__tabs {
  background: #fff;
  border-radius: 8px;
  padding: 8px 16px 16px;
}

/* 页签内容与面板自带的卡片间距统一 */
.home__tabs ::v-deep .el-tab-pane > :first-child {
  margin-top: 4px;
}
</style>
