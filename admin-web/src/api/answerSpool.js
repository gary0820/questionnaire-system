import request from '@/utils/request'

/** 交卷补投列表（GET /api/exam/answer-spool） */
export function fetchSpoolList (params) {
  return request.get('/exam/answer-spool', { params })
}

/** 手动重新投递：原子认领到 processing 后立即补投，失败会重新排队 */
export function redeliverSpool (spoolId) {
  return request.post(`/exam/answer-spool/${spoolId}/redeliver`)
}

/** 手动转死信 */
export function moveSpoolToDead (spoolId) {
  return request.post(`/exam/answer-spool/${spoolId}/dead`)
}
