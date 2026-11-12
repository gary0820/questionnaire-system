import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { shouldLoadUnsubmittedTotal } from '../src/utils/unsubmittedQuery.mjs'

const TEST_DIR = resolve(fileURLToPath(new URL('.', import.meta.url)))
const panel = readFileSync(
  resolve(TEST_DIR, '../src/views/answer/UnsubmittedPanel.vue'),
  'utf8'
)

test('超级管理员浏览全部问卷时不自动触发全量统计', () => {
  assert.equal(shouldLoadUnsubmittedTotal({
    schoolScoped: false,
    questionnaireIds: []
  }), false)
})

test('选中问卷或学校管理员范围时加载精确总数', () => {
  assert.equal(shouldLoadUnsubmittedTotal({
    schoolScoped: false,
    questionnaireIds: [1]
  }), true)
  assert.equal(shouldLoadUnsubmittedTotal({
    schoolScoped: true,
    questionnaireIds: []
  }), true)
})

test('页面先加载当前页再启动总数请求，并用分页序号丢弃旧响应', () => {
  assert.match(panel, /async refresh \(\) \{\s*await this\.loadPage\(\)\s*this\.loadTotal\(\)/)
  assert.match(panel, /pageSequence/)
  assert.match(panel, /result\.hasNext/)
  assert.match(panel, /@click="previousPage"/)
  assert.match(panel, /@click="nextPage"/)
})
