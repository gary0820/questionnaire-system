import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import { runInNewContext } from 'node:vm'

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

function createView () {
  const module = { exports: {} }
  const dependencies = {
    '@/api/answerSpool': {
      fetchSpoolList: async () => ({ rows: [], total: 0 }),
      redeliverSpool: async () => {},
      moveSpoolToDead: async () => {}
    },
    '@/components/base/PageHeader.vue': {},
    '@/components/base/QueryBar.vue': {},
    '@/components/base/ProTable.vue': {},
    '@/components/base/EmptyState.vue': {}
  }
  runInNewContext(compiledScript, {
    module,
    exports: module.exports,
    require: id => dependencies[id] || {}
  })
  return new Vue({ ...module.exports.default, created () {} })
}

test('补投页区分待补投、处理中与死信', () => {
  const vm = createView()
  assert.equal(vm.statusText('spool'), '待补投')
  assert.equal(vm.statusText('processing'), '处理中')
  assert.equal(vm.statusText('dead'), '死信')
  assert.equal(vm.statusTagType('processing'), 'warning')
  assert.match(descriptor.template.content, /value="processing"/)
  assert.match(descriptor.template.content, /:disabled="row\.status === 'processing'"/)
  assert.match(descriptor.template.content, /v-if="row\.status === 'spool'"[\s\S]*转死信/)
  vm.$destroy()
})
