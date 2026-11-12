const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const { transformSync } = require('@babel/core')

function loadSubmissionModule () {
  const source = readFileSync(path.join(__dirname, '../src/utils/submission.js'), 'utf8')
  const { code } = transformSync(source, {
    babelrc: false,
    configFile: false,
    plugins: ['@babel/plugin-transform-modules-commonjs']
  })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', code)(require, module, module.exports)
  return module.exports
}

function localStorageStub () {
  const data = new Map()
  return {
    getItem: key => data.has(key) ? data.get(key) : null,
    setItem: (key, value) => data.set(key, String(value)),
    removeItem: key => data.delete(key)
  }
}

test('submissionId 是合法 UUID，并跨页面实例复用同一答案意图', () => {
  global.window = { localStorage: localStorageStub() }
  const first = loadSubmissionModule()
  const payload = [{ questionId: 1, value: 'A' }]
  const id = first.getOrCreateSubmissionId('1001', 9, payload)
  assert.match(id, /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
  const stored = global.window.localStorage.getItem(first.SUBMISSION_INTENT_KEY_PREFIX + '1001_9')
  assert.doesNotMatch(stored, /questionId|value/)

  const reloaded = loadSubmissionModule()
  assert.equal(reloaded.getOrCreateSubmissionId('1001', 9, payload), id)
})

test('答案变化或提交成功后会生成新的 submissionId', () => {
  global.window = { localStorage: localStorageStub() }
  const api = loadSubmissionModule()
  const first = api.getOrCreateSubmissionId('1001', 9, [{ questionId: 1, value: 'A' }])
  const changed = api.getOrCreateSubmissionId('1001', 9, [{ questionId: 1, value: 'B' }])
  assert.notEqual(changed, first)

  api.clearSubmissionIntent('1001', 9)
  const nextIntent = api.getOrCreateSubmissionId('1001', 9, [{ questionId: 1, value: 'B' }])
  assert.notEqual(nextIntent, changed)
})
