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

test('后台账号提供管理员 Excel 导入和受保护模板下载', () => {
  const api = source('api/sysUser.js')
  const page = source('views/sysuser/SysUserManage.vue')

  assert.match(page, /v-permission="'system:user:import'"/)
  assert.match(page, /title="导入后台管理员"/)
  assert.match(page, /@download-template="downloadImportTemplate"/)
  assert.match(page, /@upload="doImport"/)
  assert.match(page, /roleOrgType[\s\S]*city_admin[\s\S]*county_admin[\s\S]*school_admin/)
  assert.match(api, /request\.post\('\/user\/admin\/import'/)
  assert.match(api, /sysUserImportTemplateUrl = '\/user\/admin\/import-template'/)
})
