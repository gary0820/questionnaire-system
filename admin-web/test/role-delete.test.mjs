import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

test('答卷身份角色提供带权限保护的删除入口', () => {
  const api = readFileSync(resolve(SRC, 'api/role.js'), 'utf8')
  const page = readFileSync(resolve(SRC, 'views/role/RoleManage.vue'), 'utf8')

  assert.match(api, /request\.delete\(`\/role\/\$\{id\}`\)/)
  assert.match(page, /v-permission="'survey:role:remove'"/)
  assert.match(page, /async removeRole \(\)/)
  assert.match(page, /该角色下还有 \$\{userCount\} 名答卷者/)
  assert.match(page, /deleteRole\(this\.currentRole\.id\)/)
})
