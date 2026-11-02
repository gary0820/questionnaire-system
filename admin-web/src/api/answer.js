import request from '@/utils/request'
/**
 * 查询管理端已提交的答卷
 * @param {{page:number,size:number,userId?:number,realName?:string,schoolName?:string,city?:string,county?:string,questionnaireId?:number}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getAnswerPage (params) {
    return request.get('/exam/answer/page', { params })
}

/**
 * 查询某套问卷的未答卷人员（应答名单 − 已交答卷，后端待做）
 * @param {{page:number,size:number,questionnaireIds:number[],city?:string,county?:string,realName?:string,schoolName?:string}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getUnsubmittedPage (params) {
    return request.get('/exam/answer/unsubmitted', {
      params,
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

/**
 * 导出当前筛选条件下的全部已答卷 Excel。
 * @param {{userId?:number,realName?:string,schoolName?:string,city?:string,county?:string,questionnaireId?:number}} params
 * @returns {Promise<Blob>}
 */
export function exportAnswerExcel (params) {
    return request.get('/exam/answer/export/xlsx', {
      params,
      responseType: 'blob',
      timeout: 120000
    })
}

/**
 * 导出当前筛选条件下的全部未答卷人员 Excel。
 * @param {{questionnaireIds:number[],city?:string,county?:string,realName?:string,schoolName?:string}} params
 * @returns {Promise<Blob>}
 */
export function exportUnsubmittedExcel (params) {
    return request.get('/exam/answer/unsubmitted/export/xlsx', {
      params,
      paramsSerializer: { indexes: null },
      responseType: 'blob',
      timeout: 120000
    })
}
