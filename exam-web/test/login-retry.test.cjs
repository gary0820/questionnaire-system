const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const Vue = require('vue')
const compiler = require('vue-template-compiler')
const { transformSync } = require('@babel/core')

const loginSource = readFileSync(path.join(__dirname, '../src/views/Login.vue'), 'utf8')

function loadLoginComponent () {
  const descriptor = compiler.parseComponent(loginSource)
  const { code } = transformSync(descriptor.script.content, {
    babelrc: false,
    configFile: false,
    plugins: ['@babel/plugin-transform-modules-commonjs']
  })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', code)(name => {
    if (name === '@/components/GradientButton.vue' || name === '@/components/BrowserWarning.vue') return {}
    throw new Error('未声明的测试依赖：' + name)
  }, module, module.exports)
  return module.exports.default
}

function createView (dispatch) {
  const messages = { warning: [], error: [] }
  const vm = new Vue({ ...loadLoginComponent(), created () {} })
  vm.$store = { dispatch }
  vm.$router = { replace: () => {} }
  vm.$message = {
    warning: message => messages.warning.push(message),
    error: message => messages.error.push(message)
  }
  return { vm, messages }
}

test('自动重试耗尽后停止 loading 并明确提示最终限流', async () => {
  let dispatches = 0
  const rateLimited = new Error('请求过于频繁')
  rateLimited.code = 429
  const { vm, messages } = createView(async () => {
    dispatches += 1
    throw rateLimited
  })

  await vm.doLogin(9)

  assert.equal(dispatches, 1)
  assert.deepEqual(messages.warning, ['当前登录人数过多，请稍后重试'])
  assert.equal(vm.loading, false)
  assert.equal(vm.retryTimer, null)
  vm.$destroy()
})
