import request from '@/utils/request'

// request.js 已拆开 Result；所有浏览器请求经网关，不直接访问 /inner/**。
export function listQuestionnaires () {
  return request.get('/questionnaire/list')
}

/** 题目、规则和答卷身份页面共享的轻量问卷选项。 */
export function listQuestionnaireOptions () {
  return request.get('/questionnaire/options')
}

export function createQuestionnaire (data) {
  return request.post('/questionnaire', data)
}

export function updateQuestionnaire (id, data) {
  return request.put(`/questionnaire/${id}`, data)
}

export function deleteQuestionnaire (id) {
  return request.delete(`/questionnaire/${id}`)
}

export function publishQuestionnaire (id) {
  return request.post(`/questionnaire/${id}/publish`)
}

export function startQuestionnaireCacheSync () {
  return request.post('/system/questionnaire-cache-sync')
}

export function getQuestionnaireCacheSyncTask (taskId) {
  return request.get(`/system/questionnaire-cache-sync/${encodeURIComponent(taskId)}`)
}

export function listQuestions (questionnaireId) {
  return request.get('/question/list', { params: { questionnaireId } })
}

/** 规则管理使用的轻量题目选项，不要求题目管理页面权限。 */
export function listQuestionOptions (questionnaireId) {
  return request.get('/question/options', { params: { questionnaireId } })
}

export function createQuestion (data) {
  return request.post('/question', data)
}

export function updateQuestion (id, data) {
  return request.put(`/question/${id}`, data)
}

export function deleteQuestion (id) {
  return request.delete(`/question/${id}`)
}

export function listRules (questionnaireId) {
  return request.get('/rule/list', { params: { questionnaireId } })
}

export function createRule (data) {
  return request.post('/rule', data)
}

export function updateRule (id, data) {
  return request.put(`/rule/${id}`, data)
}

export function deleteRule (id) {
  return request.delete(`/rule/${id}`)
}
