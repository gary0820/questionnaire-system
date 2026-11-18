import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

function source (path) {
  return readFileSync(resolve(SRC, path), 'utf8')
}

test('首页首屏始终渲染问卷、统计的加载或失败状态', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.match(home, /questionnairesLoading:\s*true/)
  assert.match(home, /v-loading="loading \|\| questionnairesLoading"/)
  assert.match(home, /正在加载问卷/)
  assert.match(home, /问卷加载失败/)
  assert.match(home, /正在加载统计数据/)
  assert.match(home, /统计数据加载失败/)
  assert.match(home, /@click="loadQuestionnaires"/)
})

test('首页只请求范围问卷和报表总览，不拉取答卷分页', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.match(home, /getScopedQuestionnaires\(\)/)
  assert.match(home, /getReportDashboard\(/)
  assert.doesNotMatch(home, /getAnswerPage|getUnsubmittedPage|answer\/page/)
})

test('首页刷新会重建问卷范围，并用请求序号防止旧响应覆盖', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.match(home, /async refresh \(\)[\s\S]*loadQuestionnaires\(true\)/)
  assert.match(home, /questionnaireRequestSequence/)
  assert.match(home, /dashboardRequestSequence/)
  assert.match(home, /beforeDestroy \(\)[\s\S]*dashboardRequestSequence \+= 1/)
})

test('首页明确按当前有效名单去重，并把趋势标为人数趋势', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.match(home, /当前有效名单内按人去重/)
  assert.match(home, /提交人数趋势/)
  assert.match(home, /每人取最新一次提交时间/)
})

test('辖区明细不展示无应填学校核对开关', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.doesNotMatch(home, /显示无应填学校/)
  assert.doesNotMatch(home, /showEmptyExpected/)
  assert.doesNotMatch(home, /includeEmptyExpected/)
  assert.match(home, /empty-text="该问卷还没有应填学校"/)
})

test('首页不再定时自动刷新，只保留手动刷新', () => {
  const home = source('views/home/OverviewPanel.vue')

  assert.doesNotMatch(home, /setInterval|autoRefreshTimer|refreshQuietly/)
  assert.match(home, /@click="refresh"/)
  assert.match(home, /forceRefresh/)
  assert.match(home, /重新生成最新辖区统计/)
})
