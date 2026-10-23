import request from '@/utils/request'
/**
 * 查询管理端已提交的答卷
 * @param {{page:number,size:number,userId?:number,realName?:string,city?:string,county?:string,questionnaireId?:number}} params
 * @returns {Promise<{total:number,rows:Array}>}
 */
export function getAnswerPage (params) {
    return request.get('/exam/answer/page', { params })
}
