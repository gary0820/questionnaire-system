import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { runInNewContext } from 'node:vm'
import * as errorMessages from '../../web-shared/errorMessages.mjs'

const require = createRequire(import.meta.url)
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const babel = require('@babel/core')
const componentPath = resolve(fileURLToPath(new URL('.', import.meta.url)), '../src/views/answer/AnswerSpool.vue')
const source = readFileSync(componentPath, 'utf8')
const descriptor = compiler.parseComponent(source)
const compiledScript = babel.transformSync(descriptor.script.content, {
  babelrc: false,
  configFile: false,
  plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
}).code

function createView (overrides = {}) {
  const module = { exports: {} }
  const calls = { fetch: 0, redeliver: 0, dead: 0 }
  const dependencies = {
    '@/api/answerSpool': {
      fetchSpoolList: async () => {
        calls.fetch += 1
        return { rows: [], total: 0 }
      },
      redeliverSpool: async () => {
        calls.redeliver += 1
        if (overrides.redeliverError) throw overrides.redeliverError
      },
      moveSpoolToDead: async () => {
        calls.dead += 1
        if (overrides.deadError) throw overrides.deadError
      }
    },
    '@/components/base/PageHeader.vue': {},
    '@/components/base/QueryBar.vue': {},
    '@/components/base/ProTable.vue': {},
    '@/components/base/EmptyState.vue': {},
    '@shared/errorMessages.mjs': errorMessages
  }
  runInNewContext(compiledScript, {
    module,
    exports: module.exports,
    require: id => dependencies[id] || {}
  })
  const messages = { success: [], error: [] }
  const vm = new Vue({ ...module.exports.default, created () {} })
  vm.$confirm = async () => {}
  vm.$message = {
    success: message => messages.success.push(message),
    error: message => messages.error.push(message)
  }
  return { vm, calls, messages }
}

test('补投页区分待补投、处理中与死信', () => {
  const { vm } = createView()
  assert.equal(vm.statusText('spool'), '待补投')
  assert.equal(vm.statusText('processing'), '处理中')
  assert.equal(vm.statusText('dead'), '死信')
  assert.equal(vm.statusTagType('processing'), 'warning')
  assert.match(descriptor.template.content, /value="processing"/)
  assert.match(descriptor.template.content, /:disabled="!!row\.errorMessage"/)
  assert.match(descriptor.template.content, /v-if="row\.status === 'spool'"[\s\S]*转死信/)
  vm.$destroy()
})

test('重新投递成功后提示成功并刷新列表', async () => {
  const { vm, calls, messages } = createView()

  await vm.redeliver({ spoolId: 'submission-1', userId: '1001' })

  assert.deepEqual(messages.success, ['重新投递成功'])
  assert.equal(messages.error.length, 0)
  assert.equal(calls.redeliver, 1)
  assert.equal(calls.fetch, 1)
  vm.$destroy()
})

test('重新投递失败后不提示成功，但刷新列表', async () => {
  const { vm, calls, messages } = createView({ redeliverError: new Error('补投失败') })

  await vm.redeliver({ spoolId: 'submission-2', userId: '1002' })

  assert.equal(messages.success.length, 0)
  assert.equal(messages.error.length, 0)
  assert.equal(calls.redeliver, 1)
  assert.equal(calls.fetch, 1)
  vm.$destroy()
})

test('转死信成功与失败使用对应提示', async () => {
  const success = createView()
  await success.vm.moveToDead({ spoolId: 'submission-3', userId: '1003' })
  assert.deepEqual(success.messages.success, ['已转入死信'])

  const failure = createView({ deadError: new Error('转死信失败') })
  await failure.vm.moveToDead({ spoolId: 'submission-4', userId: '1004' })
  assert.equal(failure.messages.success.length, 0)

  success.vm.$destroy()
  failure.vm.$destroy()
})

test('坏 payload 显示说明并禁用重新投递', () => {
  assert.match(descriptor.template.content, /row\.failureReason/)
  assert.match(descriptor.template.content, /spoolErrorMessage\(row\.errorMessage\)/)
  const styles = descriptor.styles.map(style => style.content).join('\n')
  assert.match(styles, /white-space:\s*normal/)
  assert.match(styles, /overflow-wrap:\s*anywhere/)
  const { vm } = createView()
  assert.equal(vm.spoolErrorMessage('暂存消息正文缺失或格式损坏'), '暂存消息正文缺失或格式损坏')
  assert.equal(vm.spoolErrorMessage('SQL internal error'), '暂存消息无法读取，请联系管理员')
  assert.equal(vm.failureTitle({ spoolId: 'record-1' }, '补投确认｜TimeoutException｜超时'),
    '补投确认｜TimeoutException｜超时\n记录 ID：record-1')
  vm.$destroy()
  assert.match(descriptor.template.content, /:disabled="!!row\.errorMessage"/)
  assert.match(descriptor.template.content, /row\.userId == null \? '—'/)
  assert.match(descriptor.template.content, /row\.questionnaireId == null \? '—'/)
})
