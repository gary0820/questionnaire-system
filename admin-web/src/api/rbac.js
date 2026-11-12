import request from '@/utils/request'

export const listSystemRoles = () => request.get('/system/role/list')
export const listEnabledRoles = () => request.get('/system/role/enabled')
export const createSystemRole = data => request.post('/system/role', data)
export const updateSystemRole = (id, data) => request.put(`/system/role/${id}`, data)
export const deleteSystemRole = id => request.delete(`/system/role/${id}`)
export const getRoleMenus = id => request.get(`/system/role/${id}/menus`)
export const saveRoleMenus = (id, menuIds) => request.put(`/system/role/${id}/menus`, menuIds)
export const getRoleOrgs = id => request.get(`/system/role/${id}/orgs`)
export const saveRoleOrgs = (id, orgIds) => request.put(`/system/role/${id}/orgs`, orgIds)

export const listSystemMenus = () => request.get('/system/menu/tree')
export const createSystemMenu = data => request.post('/system/menu', data)
export const updateSystemMenu = (id, data) => request.put(`/system/menu/${id}`, data)
export const deleteSystemMenu = id => request.delete(`/system/menu/${id}`)
