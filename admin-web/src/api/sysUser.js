import request from '@/utils/request'

/**
 * 后台账号（auth 服务 /api/user/admin/**，对应 sys_user 表）
 *
 * ⚠️ 别和 /api/user/** 混：那个是答卷者名单（exam_user，能登录答题的学生/教师/校长），
 * 这里是能进管理端的人（admin 全权 / viewer 只读）。
 *
 * 写操作后端只放 admin：viewer 调会被拒（"只读账号不能修改数据"）。
 */

/** 后台账号服务端分页；orgId 包含完整子树，keyword 匹配登录名、姓名和机构。 */
export function pageSysUsers (params) {
  return request.get('/user/admin/page', { params })
}

/**
 * 新增后台账号。密码按业务要求明文入库。
 *
 * 服务端生成10位随机账号，初始密码统一为 Aa123456。
 *
 * @param {{realName?:string,roleId:number|string,orgId?:number|string}} data
 * @returns {Promise<{id:string,username:string,initialPassword:string}>} 新账号及初始凭据
 */
export function createSysUser (data) {
  return request.post('/user/admin', data)
}

/** 编辑后台账号：只改姓名与角色（登录名、密码、状态各有自己的接口） */
export function updateSysUser (id, data) {
  return request.put(`/user/admin/${id}`, data)
}

/**
 * 启用 / 停用。
 *
 * 停用会立即吊销该账号的全部 Redis 会话（网关不查库，不删会话旧 token 仍可用）。
 * 不允许停用自己。
 */
export function updateSysUserStatus (id, status) {
  return request.put(`/user/admin/${id}/status`, null, { params: { status } })
}

/** 重置密码（明文入库；提交后刷新 Redis 并吊销已登录会话） */
export function resetSysUserPassword (id, password) {
  return request.put(`/user/admin/${id}/password`, { password })
}

export function batchDeleteSysUsers (ids) {
  return request.post('/user/admin/batch-delete', { ids })
}

/** 提交后台账号登录快照全量同步任务，立即返回 taskId。 */
export function startAdminLoginSnapshotSync () {
  return request.post('/user/admin/sync-login-snapshot')
}

/** 查询后台账号登录快照同步任务进度。 */
export function getAdminLoginSnapshotSyncTask (taskId) {
  return request.get(`/user/admin/sync-login-snapshot/${encodeURIComponent(taskId)}`)
}

export const listOrgs = () => request.get('/org/tree')
export const syncSchoolOrganizations = () => request.post('/org/sync-examinees', null, { timeout: 120000 })
export const previewAllocation = data => request.post('/user/admin/allocation/preview', data)
export const allocateAccounts = data => request.post('/user/admin/allocation', data, { timeout: 120000 })
export const allocationHistory = () => request.get('/user/admin/allocation')
export const schoolAccountExportUrl = '/user/admin/school-export'
export const cityAccountExportUrl = '/user/admin/city-export'
export const countyAccountExportUrl = '/user/admin/county-export'
