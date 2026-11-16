import request from '@/utils/request'
import { apiBase } from '@/utils/deployment'
/**
 * 查询管理端已提交的答卷
 * @param {{page:number,size:number,userId?:number,realName?:string,schoolName?:string,city?:string,county?:string,questionnaireId?:number}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getAnswerPage (params) {
    return request.get('/exam/answer/page', { params })
}

/**
 * 查询某套问卷的未答卷人员（应答名单 − 已交答卷）
 * @param {{page:number,size:number,questionnaireIds:number[],city?:string,county?:string,realName?:string,schoolName?:string}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getUnsubmittedPage (params) {
    return request.get('/exam/answer/unsubmitted', {
      params,
      skipErrorMessage: true,
      paramsSerializer: { indexes: null }
    })
}

/** 精确统计未答卷人数；与分页接口使用相同筛选条件。 */
export function getUnsubmittedCount (params) {
  return request.get('/exam/answer/unsubmitted/count', {
    params,
    skipErrorMessage: true,
    paramsSerializer: { indexes: null }
  })
}

/**
 * 查看答卷详情
 * @param {string} id 答卷 ID（后端以字符串下发，避免超过 JS 安全整数范围）
 * @returns {Promise<Object>}
 */
export function getAnswerDetail (id) {
    return request.get(`/exam/answer/${id}`)
}

/** 创建已答卷异步导出任务。 */
export function createAnswerExportTask (data) {
  return request.post('/exam/answer/export/tasks', data)
}

/** 创建未答卷人员异步导出任务。 */
export function createUnsubmittedExportTask (data) {
  return request.post('/exam/answer/unsubmitted/export/tasks', data)
}

/** 查询导出任务进度。 */
export function getAnswerExportTask (taskId) {
  return request.get(`/exam/answer/export/tasks/${encodeURIComponent(taskId)}`, { skipErrorMessage: true })
}

/** 票据下载地址；不把登录 token 拼进 URL。 */
export function answerExportDownloadUrl (token) {
  return `${apiBase}/exam/answer/export/download?token=${encodeURIComponent(token)}`
}
