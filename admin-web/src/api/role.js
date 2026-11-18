import request from '@/utils/request'

/**
 * 角色字典与「角色 × 问卷」映射（auth 服务 /api/role/**）
 *
 * 响应拦截器已经拆过 Result 外壳，这里拿到的就是 data。
 */

/**
 * 全部角色（含停用），按 sortNo 升序。
 *
 * 后端不过滤 status：角色管理页要能看到停用的角色才能启用回来。
 * 名单页那种「只要启用」的场景使用独立的 /role/options。
 *
 * @returns {Promise<Array<{id:number,code:string,name:string,sortNo:number,status:number}>>}
 */
export function listRoles () {
  return request.get('/role/list')
}

/** 名单页角色选项：只返回启用角色，名单查看权限即可访问。 */
export function listRoleOptions () {
  return request.get('/role/options')
}

/** 答卷身份页面角色人数：后端按当前账号数据范围一次聚合。 */
export function listRoleUserCounts () {
  return request.get('/role/user-counts')
}

/**
 * 新增角色。
 *
 * code 创建后不可修改（学段判断靠它的 _primary / _junior 后缀），
 * 所以表单里的编码框在编辑态应禁用。
 *
 * @param {{code:string,name:string,sortNo?:number,status?:number}} data
 * @returns {Promise<number>} 新建角色的 id
 */
export function createRole (data) {
  return request.post('/role', data)
}

/** 编辑角色：只改 name / sortNo / status，code 传原值（改了会被后端拒绝） */
export function updateRole (id, data) {
  return request.put(`/role/${id}`, data)
}

/** 删除角色及其问卷分配；角色下仍有名单时后端拒绝。 */
export function deleteRole (id) {
  return request.delete(`/role/${id}`)
}

/**
 * 某个角色当前挂的问卷 id 列表。
 *
 * @param {number} roleId
 * @returns {Promise<Array<{roleId:number,questionnaireId:number,roleCode:string,roleName:string}>>}
 */
export function getRoleQuestionnaires (roleId) {
  return request.get(`/role/${roleId}/questionnaires`)
}

/**
 * 保存角色挂卷（**全量替换**：发上来的是勾选后的完整 id 列表）。
 *
 * 传空数组表示「一套都不挂」。后端在同一事务里删旧插新，
 * 中途失败会整批回滚，不会出现「旧的全删了、新的没插进去」。
 *
 * @param {number} roleId
 * @param {Array<number>} questionnaireIds
 */
export function saveRoleQuestionnaires (roleId, questionnaireIds) {
  return request.put(`/role/${roleId}/questionnaires`, questionnaireIds)
}
