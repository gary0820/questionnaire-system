import request from '@/utils/request'

/**
 * 答卷者名单（auth 服务 /api/user/**）
 *
 * 后端接口全部就绪：page / create / update / updateStatus / resetPassword / import。
 * 响应拦截器已经拆过 Result 外壳，这里拿到的就是 data。
 */

/** 完整名单导入模板由后端生成，前端只保存接口地址。 */
export const rosterImportTemplateUrl = '/user/import/template'

/** 学校ID补录模板由后端生成，前端只保存接口地址。 */
export const schoolIdImportTemplateUrl = '/user/school-id/import/template'

/**
 * 分页查询。
 *
 * 后端支持 username / realName / keyword / roleId / schoolName / status /
 * city / county。新前端分别传 username 和 realName 以前缀匹配；keyword
 * 仅保留给旧调用方兼容。
 *
 * @param {{page:number,size:number,username?:string,realName?:string,keyword?:string,
 *          roleId?:number,schoolName?:string,status?:number,city?:string,
 *          county?:string}} params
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

/**
 * 编辑答卷者。账号不可改（后端会忽略 username）。
 *
 * ⚠️ 整体覆盖语义：后端把没传的字段当成"要清空"，所以表单必须回填完整再提交。
 * 密码不在这里改 —— 走 resetUserPassword。
 */
export function updateUser (id, data) {
  return request.put(`/user/${id}`, data)
}

/**
 * 启用 / 停用。停用是软删：不能登录，答卷全部保留。
 *
 * 后端停用时会顺带吊销该账号的 Redis 会话，旧 token 立即失效。
 */
export function updateUserStatus (id, status) {
  return request.put(`/user/${id}/status`, null, { params: { status } })
}

/**
 * 重置密码。考生忘密码由管理员设一个新的，不需要旧密码。
 *
 * 后端明文入库（首次登录后升级 BCrypt），并吊销该账号的全部会话。
 *
 * @param {string|number} id 答卷者 id（字符串形式，后端主键超过 JS 安全整数）
 * @param {string} password 新密码，6~32 位
 */
export function resetUserPassword (id, password) {
  return request.put(`/user/${id}/password`, { password })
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

/** 按账号只补录原始学校编码。 */
export function importSchoolIds (rows) {
  return request.post('/user/school-id/import', rows, { timeout: 120000 })
}

/**
 * 提交登录快照异步同步任务。
 *
 * 接口只负责创建任务并立即返回；后台会分批扫描名单、写入 Redis。
 * 已有任务运行时返回原任务，重复点击不会重复清空快照。
 *
 * @returns {Promise<{taskId:string,status:string,total:number,scanned:number,
 *                    cached:number,progress:number,trusted:boolean|null,message:string}>}
 */
export function startLoginSnapshotSync () {
  return request.post('/user/sync-login-snapshot')
}

/**
 * 查询登录快照异步同步任务进度。
 *
 * @param {string} taskId 提交任务时返回的 id
 */
export function getLoginSnapshotSyncTask (taskId) {
  return request.get(`/user/sync-login-snapshot/${encodeURIComponent(taskId)}`)
}
