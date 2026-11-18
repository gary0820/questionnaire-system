import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, relative, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const ADMIN_SRC = resolve(TEST_DIR, '../src')
const AUTH_SQL = resolve(TEST_DIR, '../../sql/survey_auth.sql')
const PERMISSION_CODES_JAVA = resolve(
  TEST_DIR,
  '../../server/survey-common/src/main/java/com/guizhou/survey/common/auth/PermissionCodes.java'
)

function walkVueFiles (dir, out = []) {
  for (const name of readdirSync(dir)) {
    const file = join(dir, name)
    if (statSync(file).isDirectory()) walkVueFiles(file, out)
    else if (file.endsWith('.vue')) out.push(file)
  }
  return out
}

const sql = readFileSync(AUTH_SQL, 'utf8')
const buttonRows = [...sql.matchAll(
  /\((\d+),\s*(\d+),\s*'([^']+)',\s*'F',\s*NULL,\s*NULL,\s*'([^']+)'/g
)].map(match => ({
  id: Number(match[1]),
  parentId: Number(match[2]),
  name: match[3],
  permission: match[4]
}))
const seededPermissions = new Set(
  [...sql.matchAll(/'((?:survey|system):[^']+)'/g)].map(match => match[1])
)
const javaPermissions = new Set(
  [...readFileSync(PERMISSION_CODES_JAVA, 'utf8').matchAll(
    /String\s+\w+\s*=\s*"((?:survey|system):[^"]+)"/g
  )].map(match => match[1])
)

test('每个页面按钮都有菜单树记录', () => {
  const expectedByPage = {
    2: ['survey:questionnaire:add', 'survey:questionnaire:edit',
      'survey:questionnaire:remove', 'survey:questionnaire:publish', 'survey:questionnaire:sync'],
    3: ['survey:question:add', 'survey:question:edit', 'survey:question:remove'],
    4: ['survey:rule:add', 'survey:rule:edit', 'survey:rule:remove'],
    5: ['survey:role:add', 'survey:role:edit', 'survey:role:assign', 'survey:role:remove'],
    6: ['survey:roster:add', 'survey:roster:import', 'survey:roster:edit',
      'survey:roster:reset', 'survey:roster:status', 'survey:roster:sync'],
    7: ['survey:answer:export', 'survey:answer:detail', 'survey:answer:unsubmitted',
      'survey:answer:unsubmitted:export'],
    8: ['survey:spool:retry', 'survey:spool:dead'],
    9: ['system:user:add', 'system:user:edit', 'system:user:status',
      'system:user:reset', 'system:user:allocate', 'system:user:download',
      'system:user:history', 'system:org:view', 'system:user:remove',
      'system:org:sync', 'system:user:sync'],
    10: ['system:role:add', 'system:role:edit', 'system:role:remove', 'system:role:assign'],
    11: ['system:menu:add', 'system:menu:edit', 'system:menu:remove']
  }

  for (const [pageId, permissions] of Object.entries(expectedByPage)) {
    const actual = buttonRows
      .filter(row => row.parentId === Number(pageId))
      .map(row => row.permission)
      .sort()
    assert.deepEqual(actual, [...permissions].sort(), `页面 ${pageId} 的按钮权限不完整`)
  }
})

test('页面使用的 v-permission 全部能在菜单管理中配置', () => {
  const used = new Map()
  for (const file of walkVueFiles(ADMIN_SRC)) {
    const source = readFileSync(file, 'utf8')
    for (const match of source.matchAll(/v-permission="'([^']+)'"/g)) {
      used.set(match[1], relative(ADMIN_SRC, file))
    }
  }

  assert.ok(used.size > 0)
  for (const [permission, file] of used) {
    assert.ok(seededPermissions.has(permission),
      `${file} 使用的按钮权限未录入菜单管理：${permission}`)
    assert.ok(javaPermissions.has(permission),
      `${file} 使用的按钮权限未在后端 PermissionCodes 中定义：${permission}`)
  }
})

test('菜单中的业务权限都有后端权限常量', () => {
  for (const permission of seededPermissions) {
    assert.ok(javaPermissions.has(permission),
      `菜单权限未在后端 PermissionCodes 中定义：${permission}`)
  }
})
