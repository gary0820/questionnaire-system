import request from '@/utils/request'

/**
 * 报表统计接口（report 服务）
 *
 * 首页使用 dashboard 一次返回三块已经拼装好的数据，前端不再做二次聚合：
 *   overview → { total, submitted, rate, repeat, firstSubmitTime, lastSubmitTime }
 *   regions  → [{ area, submitted, total, children: [{ area, submitted, total }] }]
 *   trend    → [{ time, count }]，每人取最新一次提交，count 为去重人数
 *
 * ⚠️ 字段名是后端按图表组件的入参定的，别自作主张改名：
 *   region 用 area 不是 city，trend 用 time 不是 bucket。
 */

export function getReportOverview (questionnaireId) {
  return request.get('/report/overview', { params: { questionnaireId } })
}

/** 各市州进度；每行带 children 为下属区县，市州行数据 = 其区县之和 */
export function getReportRegion (questionnaireId) {
  return request.get('/report/region', { params: { questionnaireId } })
}

export function getReportTrend (questionnaireId, params = {}) {
  // 返回提交人数趋势：每人每卷只按最新一次提交时间计数。
  return request.get('/report/trend', { params: { questionnaireId, ...params } })
}

/** 首页一次取齐指标、地区和趋势，后端只执行一次范围聚合。 */
export function getReportDashboard (questionnaireId, params = {}) {
  return request.get('/report/dashboard', { params: { questionnaireId, ...params } })
}

/** 当前账号数据范围内、存在应填人员的已发布问卷。 */
export function getScopedQuestionnaires () {
  return request.get('/org/questionnaires')
}
