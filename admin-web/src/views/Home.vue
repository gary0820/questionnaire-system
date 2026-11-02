<template>
  <div class="home">
    <!-- 页头的灰字说明按团队统一规范已去掉；业务说明留在下面组件注释里 -->
    <page-header title="首页" />

    <overview-panel />
  </div>
</template>

<script>
/**
 * 首页（数据分析）
 *
 * 只剩「总览」一个面板。原来的「单题分析」「数据导出」两个页签已按产品决定去掉：
 *   · 单题分析 —— 不做（后端 distributions 已随之下线）
 *   · 数据导出 —— 由 exam 侧自理，不在这里出
 * 以后再要加页签，把 el-tabs 加回来即可。
 *
 * 原「数据查询」本来就没并进来：它与 answer 表一一对应，按「一表一页」
 * 落在独立的「答卷管理」页，避免两处维护同一张表。
 */
import PageHeader from '@/components/base/PageHeader.vue'
import OverviewPanel from './home/OverviewPanel.vue'

export default {
  name: 'HomeView',

  components: { PageHeader, OverviewPanel }
}
</script>

<style scoped>
.home {
  padding-bottom: 8px;
}
</style>
