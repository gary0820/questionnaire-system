import assert from 'node:assert/strict'
import test from 'node:test'
import { buildScopedAreaOptions, resolveScopedOrgLevel } from '../src/utils/scopedAreas.mjs'

test('市管理员只生成本市及下属区县选项', () => {
  const orgs = [
    { id: '1', parentId: null, type: 'city', name: '六盘水市' },
    { id: '2', parentId: '1', type: 'county', name: '钟山区' },
    { id: '3', parentId: '1', type: 'county', name: '水城区' },
    { id: '4', parentId: '2', type: 'school', name: '第一中学' }
  ]
  assert.deepEqual(buildScopedAreaOptions(orgs), [{
    value: '六盘水市',
    label: '六盘水市',
    children: [
      { value: '钟山区', label: '钟山区' },
      { value: '水城区', label: '水城区' }
    ]
  }])
  assert.equal(resolveScopedOrgLevel(orgs), 'city')
})

test('区县和学校范围不生成市州地区选项', () => {
  const countyOrgs = [
    { id: '2', parentId: '1', type: 'county', name: '钟山区' },
    { id: '4', parentId: '2', type: 'school', name: '第一中学' }
  ]
  assert.deepEqual(buildScopedAreaOptions(countyOrgs), [])
  assert.equal(resolveScopedOrgLevel(countyOrgs), 'county')
  assert.equal(resolveScopedOrgLevel([{ id: '4', type: 'school' }]), 'school')
})

test('多市或省级范围保留完整地区筛选', () => {
  const orgs = [
    { id: '1', type: 'province' },
    { id: '2', type: 'city' },
    { id: '3', type: 'city' }
  ]
  assert.equal(resolveScopedOrgLevel(orgs), 'province')
})

test('答卷管理地区筛选使用后端授权机构树', async () => {
  const { readFileSync } = await import('node:fs')
  const { resolve } = await import('node:path')
  const { fileURLToPath } = await import('node:url')
  const dir = resolve(fileURLToPath(new URL('.', import.meta.url)))
  const page = readFileSync(resolve(dir, '../src/views/answer/AnswerManage.vue'), 'utf8')
  assert.match(page, /listScopedOrgs/)
  assert.match(page, /buildScopedAreaOptions/)
  assert.doesNotMatch(page, /AREA_OPTIONS/)
})
