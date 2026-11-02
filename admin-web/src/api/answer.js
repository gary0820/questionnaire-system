import request from '@/utils/request'
/**
 * 查询管理端已提交的答卷
 * @param {{page:number,size:number,userId?:number,realName?:string,city?:string,county?:string,questionnaireId?:number}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getAnswerPage (params) {
    return request.get('/exam/answer/page', { params })
}

/**
 * 查询某套问卷的未答卷人员（应答名单 − 已交答卷，后端待做）
 * @param {{page:number,size:number,questionnaireId:number,city:string,county?:string,realName?:string}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getUnsubmittedPage (params) {
    return request.get('/exam/answer/unsubmitted', { params })
}

/**
 * 查看答卷详情
 * @param {number} id 答卷 ID
 * @returns {Promise<Object>}
 */
export function getAnswerDetail (id) {
    return request.get(`/exam/answer/${id}`)
}
