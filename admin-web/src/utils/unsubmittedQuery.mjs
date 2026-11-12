/** 全量未答卷统计成本高；超级管理员未选问卷时只分页浏览，选中问卷后再统计。 */
export function shouldLoadUnsubmittedTotal ({ schoolScoped, questionnaireIds }) {
  if (schoolScoped) return true
  return Array.isArray(questionnaireIds) && questionnaireIds.length > 0
}
