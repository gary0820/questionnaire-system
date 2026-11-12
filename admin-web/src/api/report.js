import request from '@/utils/request'

/**
 * 报表统计接口（report 服务）
 *
 * 三个接口都返回已经拼装好的形状，前端不再做二次聚合：
 *   overview → { total, submitted, rate, repeat, firstSubmitTime, lastSubmitTime }
 *   region   → [{ area, submitted, total, children: [{ area, submitted, total }] }]
 *   trend    → [{ time, count }]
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
  return request.get('/report/trend', { params: { questionnaireId, ...params } })
}

/** 当前账号数据范围内、存在应填人员的已发布问卷。 */
export function getScopedQuestionnaires () {
  return request.get('/org/questionnaires')
}
