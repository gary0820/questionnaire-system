import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import {
  activeOrgIdsByType,
  allocationOrgTypeLabel,
  resolveAllocationOrgType
} from '../src/utils/allocationTargets.mjs'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

test('批量分配按角色识别学校、区县和市州层级', () => {
  assert.equal(resolveAllocationOrgType({ roleKey: 'school_admin', roleName: '学校管理员' }), 'school')
  assert.equal(resolveAllocationOrgType({ roleKey: 'county_admin', roleName: '区县管理员' }), 'county')
  assert.equal(resolveAllocationOrgType({ roleKey: 'city_admin', roleName: '市管理员' }), 'city')
  assert.equal(allocationOrgTypeLabel('county'), '区县')
})

test('一键全选只选择当前层级且过滤停用机构', () => {
  const orgs = [
    { id: '1', type: 'city', status: 1 },
    { id: '2', type: 'county', status: 1 },
    { id: '3', type: 'county', status: 0 },
    { id: '4', type: 'school', status: 1 }
  ]
  assert.deepEqual(activeOrgIdsByType(orgs, 'county'), ['2'])
  assert.deepEqual(activeOrgIdsByType(orgs, 'city'), ['1'])
})

test('后台账号批量分配机构树只勾选当前节点，不联动下级学校', () => {
  const page = readFileSync(resolve(SRC, 'views/sysuser/SysUserManage.vue'), 'utf8')
  assert.match(page, /ref="allocationTree"[\s\S]*?:check-strictly="true"/)
  assert.match(page, /selectAllAllocationOrgs/)
  assert.match(page, /全选\{\{ allocationOrgTypeLabel \}\}/)
})
