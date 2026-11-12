import test from 'node:test'
import assert from 'node:assert/strict'
import { hasPermission, canAccess, isSchoolAdmin } from '../src/utils/permissions.mjs'

test('权限只来自后端清单，admin也不能凭角色猜测权限', () => {
  assert.equal(hasPermission({ role: 'admin' }, 'system:user:manage'), false)
  assert.equal(hasPermission({ permissions: ['survey:report:view'] }, 'survey:report:view'), true)
  assert.equal(hasPermission({ permissions: ['survey:report:view'] }, 'system:user:manage'), false)
})
test('菜单和直接路由使用同一角色与权限交集', () => {
  const viewer = { role: 'viewer', permissions: ['survey:report:view'] }
  assert.equal(canAccess(viewer, { permission: 'survey:report:view' }), true)
  assert.equal(canAccess(viewer, { permission: 'system:user:manage', roles: ['admin'] }), false)
  assert.equal(canAccess(null, {}), false)
})
test('首次改密前没有业务权限', () => {
  const pending = { role: 'viewer', permissions: ['survey:report:view'], mustChangePassword: true }
  assert.equal(hasPermission(pending, 'survey:report:view'), false)
  assert.equal(canAccess(pending, { permission: 'survey:report:view' }), false)
})
test('超级管理员通配权限来自后端清单', () => {
  assert.equal(hasPermission({ permissions: ['*:*:*'] }, 'system:menu:remove'), true)
  assert.equal(hasPermission({}, 'system:menu:remove'), false)
})
test('只有学校管理员使用固定学校范围筛选', () => {
  assert.equal(isSchoolAdmin({ roleKey: 'school_admin' }), true)
  assert.equal(isSchoolAdmin({ roleKey: 'normal_admin' }), false)
  assert.equal(isSchoolAdmin(null), false)
})
