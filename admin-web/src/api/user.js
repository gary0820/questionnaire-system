import request from '@/utils/request'

/**
 * 答卷者名单（auth 服务 /api/user/**）
 *
 * 后端已实现：page / create / import。
 * updateStatus / update / syncCache 还没做 —— 对应按钮只弹提示，不假装成功。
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

/**
 * 批量导入（POST /api/user/import，**收 JSON 行数组**）。
 *
 * 为什么不是 multipart 传文件：27 万人由浏览器流式读完、按 ≤2000 行一批上送，
 * 服务端不用接文件、不用写 Excel 解析，内存只压在一批上。
 *
 * @param {Array} rows 一批行：lineNo / username / password / realName / roleCode /
 *                     schoolName / grade / city / county
 * @param {{skipExisting?: boolean}} [options]
 *        skipExisting 只给断点续传重试用：库内已存在的账号直接跳过、一个字段都不动，
 *        防止"上一批服务端已提交、但响应丢了"时又覆盖一遍
 * @returns {Promise<{imported:number, updated:number, skipped:number, failed:number,
 *                    errors:Array<{lineNo:number, username:string, reason:string}>}>}
 */
export function importRows (rows, options = {}) {
  return request.post('/user/import', rows, {
    // 一批 2000 行要写库，默认 15s 不够（与网关/nginx 的 120s 对齐）
    timeout: 120000,
    params: options.skipExisting ? { skipExisting: true } : undefined
  })
}

/** 凭证缓存同步（后端待做：POST /api/user/sync-redis） */
export function syncUserCache () {
  return request.post('/user/sync-redis')
}
