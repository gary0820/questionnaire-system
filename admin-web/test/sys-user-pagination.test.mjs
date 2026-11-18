import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

function source (path) {
  return readFileSync(resolve(SRC, path), 'utf8')
}

test('后台账号使用服务端分页接口并启用分页器', () => {
  const api = source('api/sysUser.js')
  const page = source('views/sysuser/SysUserManage.vue')

  assert.match(api, /request\.get\('\/user\/admin\/page'/)
  assert.match(page, /pageSysUsers\(this\.pageParams\(\)\)/)
  assert.match(page, /:total="total"/)
  assert.match(page, /:page\.sync="page"/)
  assert.match(page, /:page-size\.sync="pageSize"/)
  assert.match(page, /@page-change="handlePageChange"/)
  assert.doesNotMatch(page, /filteredRows|:show-pager="false"/)
})

test('机构与关键字筛选进入分页查询参数', () => {
  const page = source('views/sysuser/SysUserManage.vue')

  assert.match(page, /if \(this\.selectedOrg\) params\.orgId = this\.selectedOrg/)
  assert.match(page, /params\.keyword = this\.accountFilter\.trim\(\)/)
  assert.match(page, /selectOrg \(node\)[\s\S]*this\.page = 1[\s\S]*this\.loadPage\(\)/)
})

test('后台账号提供学校、区县和市账号导出入口', () => {
  const api = source('api/sysUser.js')
  const page = source('views/sysuser/SysUserManage.vue')

  assert.match(api, /cityAccountExportUrl = '\/user\/admin\/city-export'/)
  assert.match(api, /countyAccountExportUrl = '\/user\/admin\/county-export'/)
  assert.match(page, /@click="exportSchoolAccounts">导出学校账号/)
  assert.match(page, /@click="exportCountyAccounts">导出区县账号/)
  assert.match(page, /@click="exportCityAccounts">导出市账号/)
  assert.match(page, /exportSchoolAccounts \(\)[\s\S]*schoolAccountExportUrl/)
  assert.match(page, /exportCountyAccounts \(\)[\s\S]*countyAccountExportUrl/)
  assert.match(page, /exportCityAccounts \(\)[\s\S]*cityAccountExportUrl/)
  assert.doesNotMatch(page, /@click="exportAccounts\(/)
})

test('同步按钮明确同步全部后台账号', () => {
  const page = source('views/sysuser/SysUserManage.vue')
  assert.match(page, /return '同步全部账号'/)
  assert.match(page, /全部后台账号同步完成/)
  assert.match(page, /将全部后台账号同步到 Redis/)
})
