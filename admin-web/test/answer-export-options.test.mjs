import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const SRC = resolve(TEST_DIR, '../src')
const page = readFileSync(
  resolve(SRC, 'views/answer/AnswerManage.vue'), 'utf8')

test('已答卷导出默认只导最新记录，可勾选包含重复历史', () => {
  assert.match(page, /includeDuplicateRecords:\s*false/)
  assert.match(page, /<el-checkbox v-model="includeDuplicateRecords">/)
  assert.match(page, /includeDuplicateRecords: this\.includeDuplicateRecords/)
  assert.match(page, /每人每卷仅导出最新一次提交/)
})

test('答卷翻页复用首屏总数，搜索时重新统计', () => {
  assert.match(page, /async loadPage \(reuseTotal = false\)/)
  assert.match(page, /params\.knownTotal = this\.total/)
  assert.match(page, /handlePageChange \(page\)[\s\S]*loadPage\(true\)/)
  assert.match(page, /search \(\)[\s\S]*loadPage\(\)/)
})

test('未答卷人数只保留顶部标签，工具栏不再重复入口', () => {
  assert.match(page, /v-if="canViewUnsubmitted" label="未答卷人数"/)
  assert.equal((page.match(/label="未答卷人数"/g) || []).length, 1)
  assert.doesNotMatch(page, /showUnsubmitted/)
  assert.doesNotMatch(page, />未答卷人数<\/el-button>/)
})
