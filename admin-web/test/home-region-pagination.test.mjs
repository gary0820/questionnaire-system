import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')

test('首页辖区图表限量和明细表分页', () => {
  const page = readFileSync(resolve(SRC, 'views/home/OverviewPanel.vue'), 'utf8')

  assert.match(page, /regionChartRows/)
  assert.match(page, /slice\(0, 12\)/)
  assert.match(page, /pagedRegions/)
  assert.match(page, /:page\.sync="regionPage"/)
  assert.match(page, /:page-size\.sync="regionPageSize"/)
  assert.doesNotMatch(page, /:show-pager="false"/)
})
