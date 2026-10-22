import request from '@/utils/request'

/**
 * 答卷者名单（auth 服务 /api/user/**）
 *
 * ⚠️ 后端当前只实现了 page / create 两个。
 * updateStatus / update / import / syncCache 是照 RosterManage.vue 里既定的接口契约先写好的，
 * 后端做出来以后前端改一行就能用（现在调会 404，页面上的按钮也还没接）。
 *
 * 响应拦截器已经拆过 Result 外壳，这里拿到的就是 data。
 */

/**
 * 分页查询。
 *
 * 后端支持的筛选只有四个：keyword / roleId / city / county。
 * keyword 会同时模糊匹配 username 和 real_name —— 所以页面上「姓名」和「账号」
 * 两个输入框最终都映射到 keyword（见 RosterManage.buildParams）。
 *
 * @param {{page:number,size:number,keyword?:string,roleId?:number,city?:string,county?:string}} params
 * @returns {Promise<{total:number,list:Array}>}
 */
export function pageUser (params) {
  return request.get('/user/page', { params })
}

/**
 * 新增答卷者。
 *
 * password 留空 = 后端给默认 123456（明文入库，本人首次登录后自动升级 BCrypt）。
 *
 * @param {{username:string,realName?:string,schoolName?:string,city?:string,
 *          county?:string,grade?:string,roleId:number,password?:string}} data
 * @returns {Promise<number>} 新建记录的主键 id
 */
export function createUser (data) {
  return request.post('/user', data)
}

/** 编辑答卷者（后端待做：PUT /api/user/{id}，username 不允许改） */
export function updateUser (id, data) {
  return request.put(`/user/${id}`, data)
}

/** 启用 / 停用（后端待做：PUT /api/user/{id}/status） */
export function updateUserStatus (id, status) {
  return request.put(`/user/${id}/status`, null, { params: { status } })
}

/** 批量导入（后端待做：POST /api/user/import，multipart） */
export function importUsers (formData) {
  return request.post('/user/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 60000
  })
}

/** 凭证缓存同步（后端待做：POST /api/user/sync-redis） */
export function syncUserCache () {
  return request.post('/user/sync-redis')
}
