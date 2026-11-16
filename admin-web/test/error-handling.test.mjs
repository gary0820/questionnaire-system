import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import { resolve } from 'node:path'
import test from 'node:test'
import { fileURLToPath } from 'node:url'
import * as errorMessages from '../../web-shared/errorMessages.mjs'

const require = createRequire(import.meta.url)
const babel = require('@babel/core')
const root = resolve(fileURLToPath(new URL('.', import.meta.url)), '../..')

function loadModule (path, dependencies, globals = {}) {
  const source = readFileSync(resolve(root, path), 'utf8')
  const compiled = babel.transformSync(source, {
    babelrc: false,
    configFile: false,
    plugins: [require.resolve('@babel/plugin-transform-modules-commonjs')]
  }).code
  const module = { exports: {} }
  new Function('require', 'module', 'exports', 'window', 'document', 'fetch', 'setTimeout', 'clearTimeout', compiled)(id => {
    assert.ok(Object.prototype.hasOwnProperty.call(dependencies, id), '未声明的测试依赖：' + id)
    return dependencies[id]
  }, module, module.exports, globals.window, globals.document, globals.fetch,
  globals.setTimeout || setTimeout, globals.clearTimeout || clearTimeout)
  return module.exports
}

function loadRequest (app) {
  const handlers = {}
  const messages = []
  const redirects = []
  let removals = 0
  const message = value => messages.push(value.message)
  message.error = value => messages.push(value)
  message.warning = value => messages.push(value)
  message.closeAll = () => {}
  const service = { interceptors: {
    request: { use () {} },
    response: { use: (success, failure) => { handlers.success = success; handlers.failure = failure } }
  } }
  loadModule(`${app}/src/utils/request.js`, {
    axios: { create: () => service },
    'element-ui': { Message: message },
    'element-ui/lib/message': message,
    './auth': { getToken: () => null, removeToken: () => { removals++ } },
    './deployment': { apiBase: '/api', loginUrl: '/login' },
    '@shared/errorMessages.mjs': errorMessages
  }, { window: { location: { replace: value => redirects.push(value) } } })
  return { handlers, messages, redirects, removals: () => removals }
}

function transportError (message, status, config = {}) {
  const error = new Error(message)
  error.config = config
  if (status) error.response = { status, headers: { 'retry-after': '2' } }
  return error
}

for (const app of ['admin-web', 'exam-web']) {
  test(`${app}：超时、网络错误和服务端状态显示友好文案，并保留诊断信息`, async () => {
    const scenarios = [
      [transportError('timeout of 30000ms exceeded'), '请求超时，请稍后重试'],
      [transportError('Network Error'), '网络连接异常，请检查网络后重试'],
      [transportError('Request aborted'), '请求已中断，请稍后重试'],
      [transportError('Request failed with status code 502', 502), '服务暂时不可用，请稍后重试'],
      [transportError('Request failed with status code 504', 504), '请求超时，请稍后重试'],
      [transportError('Request failed with status code 403', 403), '没有权限执行此操作']
    ]
    for (const [error, expected] of scenarios) {
      const { handlers, messages } = loadRequest(app)
      const original = error.message
      await assert.rejects(handlers.failure(error), actual => {
        assert.equal(actual.message, expected)
        assert.equal(actual.diagnosticMessage, original)
        return true
      })
      assert.deepEqual(messages, [expected])
    }
  })

  test(`${app}：保留正常业务提示，过滤业务消息中的技术异常`, async () => {
    const { handlers, messages } = loadRequest(app)
    await assert.rejects(handlers.success({
      data: { code: 1000, message: '该账号已停用，请联系学校' }, config: {}, status: 200
    }), /该账号已停用/)
    await assert.rejects(handlers.success({
      data: { code: 1000, message: '写入失败：SQL 数据库异常' }, config: {}, status: 200
    }), /请求未能完成，请稍后重试/)
    assert.deepEqual(messages, ['该账号已停用，请联系学校', '请求未能完成，请稍后重试'])
  })

  test(`${app}：只显示标记过或兼容列表中的业务提示，保留原消息用于诊断`, async () => {
    const { handlers } = loadRequest(app)
    for (const [res, expected] of [
      [{ code: 1000, messageSafe: true, message: '单批最多 500 行，请分批提交' }, '单批最多 500 行，请分批提交'],
      [{ code: 1000, messageSafe: true, message: '账号已存在：error' }, '账号已存在：error'],
      [{ code: 1000, messageSafe: true, message: '账号已存在：status' }, '账号已存在：status'],
      [{ code: 1000, messageSafe: true, message: '账号已存在：张status' }, '账号已存在：张status'],
      [{ code: 1000, messageSafe: true, message: '角色编码已存在：status' }, '角色编码已存在：status'],
      [{ code: 1000, messageSafe: true, message: '必答题未完成：请填写 HTTP 协议了解程度' }, '必答题未完成：请填写 HTTP 协议了解程度'],
      [{ code: 1000, message: '处理失败：未知底层故障 ABC123' }, '请求未能完成，请稍后重试'],
      [{ code: 1000, messageSafe: true, message: '错误码：E1001' }, '请求未能完成，请稍后重试'],
      [{ code: 1000, messageSafe: true, message: '接口返回502，请稍后重试' }, '请求未能完成，请稍后重试'],
      [{ code: 1000, messageSafe: true, message: '处理失败（错误码【10086】）' }, '请求未能完成，请稍后重试']
    ]) {
      await assert.rejects(handlers.success({ data: res, config: {}, status: 200 }), error => {
        assert.equal(error.message, expected)
        assert.equal(error.diagnosticMessage, res.message)
        assert.equal(error.code, res.code)
        return true
      })
    }
  })

  test(`${app}：HTTP 未登录会跳转，登录请求不会被强制跳转`, async () => {
    const normal = loadRequest(app)
    await assert.rejects(normal.handlers.failure(transportError('Request failed with status code 401', 401)))
    assert.deepEqual(normal.redirects, ['/login'])
    assert.equal(normal.removals(), 1)
    const login = loadRequest(app)
    await assert.rejects(login.handlers.failure(transportError('Request failed with status code 401', 401, { skipAuthRedirect: true })), /身份验证失败/)
    assert.deepEqual(login.redirects, [])
    const probe = loadRequest(app)
    await assert.rejects(probe.handlers.failure(transportError('Request failed with status code 401', 401, { skipAuthRedirect: true, authProbe: true })), /登录状态已失效/)
    assert.deepEqual(probe.redirects, [])
    await assert.rejects(probe.handlers.success({ data: { code: 401, message: 'untrusted 401' }, config: { skipAuthRedirect: true, authProbe: true }, status: 200 }), /登录状态已失效/)
  })
}

test('管理端关闭全局提示时，抛给页面的错误仍是友好文案', async () => {
  const { handlers, messages } = loadRequest('admin-web')
  await assert.rejects(handlers.failure(transportError('timeout of 120000ms exceeded', 0, { skipErrorMessage: true })), /请求超时/)
  assert.deepEqual(messages, [])
})

test('答卷端 HTTP 和业务限流都保留重试码和等待时间，不提前弹错', async () => {
  const http = loadRequest('exam-web')
  const error = transportError('Request failed with status code 429', 429, { retryOn429: true, skipAuthRedirect: true })
  error.code = 'ERR_BAD_REQUEST'
  await assert.rejects(http.handlers.failure(error), actual => {
    assert.equal(actual.code, 429)
    assert.equal(actual.axiosCode, 'ERR_BAD_REQUEST')
    assert.equal(actual.retryAfterMs, 2000)
    assert.equal(actual.message, '请求过于频繁，请稍后重试')
    return true
  })
  assert.deepEqual(http.messages, [])
  const business = loadRequest('exam-web')
  await assert.rejects(business.handlers.success({
    data: { code: 429, message: '请求过于频繁' }, config: { retryOn429: true }, headers: { 'retry-after': '3' }, status: 200
  }), actual => actual.code === 429 && actual.retryAfterMs === 3000)
  assert.deepEqual(business.messages, [])
})

test('业务提示过滤状态码、异常和 HTML，同时保留普通中文业务信息', () => {
  for (const message of ['服务异常：502', '服务器错误 502', '状态码502', '请求失败（502）', '服务器发生502错误', '写入失败：java.sql.SQLException', '<html>502 Bad Gateway</html>', '数据库异常：Connection refused',
    '错误码：10086', '错误代码 40001', '业务码：E1001', '10086 错误码', '错误编号 E-1001', '导入失败：error_code=50001', '接口返回502，请稍后重试', '处理失败（错误码【10086】）', '错误编码：ERR-A1001', "Duplicate entry '张三' for key 'exam_user.uk_username'",
    '导入失败：Cannot invoke "String.length()" because "s" is null', '文件解析失败：Unexpected token , in JSON at position 5', '同步任务提交失败：Redis 暂不可用', '同步失败：MySQL 连接中断', '处理失败：Error: secret']) {
    assert.equal(errorMessages.safeUserMessage(message, '请重试'), '请重试')
  }
  assert.equal(errorMessages.safeUserMessage('单批最多 500 行，请分批提交'), '单批最多 500 行，请分批提交')
  assert.equal(errorMessages.safeUserMessage('账号已存在：error'), '账号已存在：error')
  assert.equal(errorMessages.safeUserMessage('账号已存在：status'), '账号已存在：status')
  assert.equal(errorMessages.safeUserMessage('账号已存在：张status'), '账号已存在：张status')
  assert.equal(errorMessages.safeUserMessage('角色编码已存在：status'), '角色编码已存在：status')
  assert.equal(errorMessages.safeUserMessage('必答题未完成：请填写 HTTP 协议了解程度'), '必答题未完成：请填写 HTTP 协议了解程度')
  assert.equal(errorMessages.safeUserMessage('同步结束，但部分账号未写入 Redis；请重新执行同步'), '同步结束，但部分账号未写入 Redis；请重新执行同步')
})

test('受保护下载的网络故障和服务端异常不会原样显示', async () => {
  const deps = {
    './auth': { getToken: () => 'token' },
    './deployment': { apiBase: '/api' },
    '@shared/errorMessages.mjs': errorMessages
  }
  const network = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    fetch: async () => { throw new TypeError('Failed to fetch') }
  })
  await assert.rejects(network.protectedDownload('/file', 'x.csv'), /网络连接异常/)
  const server = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    fetch: async () => ({ ok: false, status: 502, headers: { get: () => 'application/json' }, json: async () => ({ message: 'SQL exception' }) })
  })
  await assert.rejects(server.protectedDownload('/file', 'x.csv'), /服务暂时不可用/)
  const business = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    fetch: async () => ({ ok: true, status: 200, headers: { get: () => 'application/json' }, json: async () => ({ message: '密码错误' }) })
  })
  await assert.rejects(business.protectedDownload('/file', 'x.csv'), /密码错误/)
  for (const [result, expected] of [
    [{ code: 500 }, /下载失败，请稍后重试/],
    [{ code: 401 }, /登录已过期，请重新登录/],
    [{ code: 500, messageSafe: true, message: '错误码：10086' }, /下载失败，请稍后重试/]
  ]) {
    const download = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
      fetch: async () => ({ ok: true, status: 200, headers: { get: () => 'application/json' }, json: async () => result })
    })
    await assert.rejects(download.protectedDownload('/file', 'x.csv'), expected)
  }
})

test('大文件预检查成功后启动原生下载，空白框架不误报，错误页只提示一次', async () => {
  let frame
  let removed = false
  let callbackCount = 0
  let timer
  const document = { createElement: type => {
    assert.equal(type, 'iframe')
    frame = { style: {}, setAttribute () {} }
    return frame
  }, body: {
    appendChild (child) { child.parentNode = this },
    removeChild () { removed = true }
  } }
  const window = { setTimeout: callback => { timer = callback; return 1 }, clearTimeout () {} }
  const { triggerUrlDownload } = loadModule('admin-web/src/utils/download.js', {
    '@shared/errorMessages.mjs': errorMessages, './protectedDownload': {}
  }, { document, window, fetch: async (url, options) => {
    assert.equal(url, '/api/export')
    assert.equal(options.method, 'HEAD')
    return { ok: true, headers: { get: () => 'application/zip' } }
  } })
  await triggerUrlDownload('/api/export', () => { callbackCount++ })
  assert.equal(frame.src, '/api/export')
  assert.equal(frame.style.display, 'none')
  frame.contentWindow = { location: { href: 'about:blank' } }
  frame.onload()
  assert.equal(callbackCount, 0)
  frame.contentWindow.location.href = 'http://localhost/api/export'
  frame.contentDocument = { body: { textContent: '' } }
  frame.onload()
  assert.equal(callbackCount, 0)
  frame.contentWindow = { location: { get href () { throw new Error('SecurityError') } } }
  frame.onload()
  assert.equal(callbackCount, 0, 'Edge 下载后可能加载无法读取的内部页面，不能误报失败')
  frame.contentWindow = { location: { href: 'http://localhost/api/export' } }
  frame.contentDocument.body.textContent = '{"code":502,"message":"exception"}'
  frame.onload()
  assert.equal(callbackCount, 1)
  assert.equal(removed, true)
  timer()
  assert.equal(callbackCount, 1)
})

test('下载预检查拒绝过期票据、服务故障和断网，不创建框架', async () => {
  let frames = 0
  const document = { createElement () { frames++; throw new Error('unexpected frame') } }
  const window = {}
  for (const [fetch, expected] of [
    [async () => ({ ok: true, headers: { get: () => 'application/json' } }), /下载链接无效或已失效/],
    [async () => ({ ok: false, status: 502 }), /服务暂时不可用/],
    [async () => { throw new TypeError('Failed to fetch') }, /网络连接异常/]
  ]) {
    const { triggerUrlDownload } = loadModule('admin-web/src/utils/download.js', { '@shared/errorMessages.mjs': errorMessages, './protectedDownload': {} }, { document, window, fetch })
    await assert.rejects(triggerUrlDownload('/api/export'), expected)
  }
  assert.equal(frames, 0)
})

test('下载预检查超时显示友好提示', async () => {
  const window = { AbortController, setTimeout: callback => setImmediate(callback), clearTimeout: clearImmediate }
  const fetch = (url, options) => new Promise((resolve, reject) => {
    options.signal.addEventListener('abort', () => reject(new Error('AbortError')))
  })
  const { triggerUrlDownload } = loadModule('admin-web/src/utils/download.js', { '@shared/errorMessages.mjs': errorMessages, './protectedDownload': {} }, { window, fetch })
  await assert.rejects(triggerUrlDownload('/api/export'), /请求超时，请稍后重试/)
})

test('小 ZIP 监测完整传输，大 ZIP 继续使用浏览器原生下载', async () => {
  const buffered = []
  let frames = 0
  const deps = { '@shared/errorMessages.mjs': errorMessages, './protectedDownload': {
    protectedDownload: async (...args) => buffered.push(args)
  } }
  const document = { createElement: () => { frames++; return { style: {}, setAttribute () {} } }, body: { appendChild () {} } }
  const window = { setTimeout: () => 1, clearTimeout () {} }
  function headers (length) { return { get: name => name === 'content-type' ? 'application/zip' : length } }
  const small = loadModule('admin-web/src/utils/download.js', deps, {
    window, document, fetch: async () => ({ ok: true, headers: headers('1024') })
  })
  await small.triggerUrlDownload('/zip?token=1', () => {}, '结果.zip')
  assert.deepEqual(buffered, [['/zip?token=1', '结果.zip', undefined, { directUrl: true, withoutAuth: true }]])
  assert.equal(frames, 0)
  const large = loadModule('admin-web/src/utils/download.js', deps, {
    window, document, fetch: async () => ({ ok: true, headers: headers(String(64 * 1024 * 1024)) })
  })
  await large.triggerUrlDownload('/large', () => {}, '结果.zip')
  assert.equal(frames, 1)
  assert.equal(buffered.length, 1)
})

test('小 ZIP 传输中断时显示友好提示并保留诊断，不保存残缺文件', async () => {
  let links = 0
  const requests = []
  const fetch = async (url, options) => {
    requests.push({ url, options })
    if (options.method === 'HEAD') return { ok: true, headers: { get: name => name === 'content-type' ? 'application/zip' : '1024' } }
    return { ok: true, headers: { get: () => 'application/zip' }, blob: async () => { throw new TypeError('network failure: 502') } }
  }
  const document = { createElement () { links++; throw new Error('不应创建下载链接') } }
  const window = { setTimeout, clearTimeout }
  const protectedModule = loadModule('admin-web/src/utils/protectedDownload.js', {
    './auth': { getToken: () => 'sensitive-token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages
  }, { window, document, fetch })
  const { triggerUrlDownload } = loadModule('admin-web/src/utils/download.js', {
    '@shared/errorMessages.mjs': errorMessages, './protectedDownload': protectedModule
  }, { window, document, fetch })
  await assert.rejects(triggerUrlDownload('/api/export?token=test', () => {}, '结果.zip'), error => {
    assert.equal(error.message, '网络连接异常，请检查网络后重试')
    assert.equal(error.diagnosticMessage, 'network failure: 502')
    return true
  })
  assert.equal(requests[1].url, '/api/export?token=test')
  assert.equal(requests[1].options.headers.Authorization, undefined)
  assert.equal(links, 0)
})

test('受保护下载响应超时会中止请求并显示中文提示', async () => {
  let timer
  let signal
  const deps = { './auth': { getToken: () => 'token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages }
  const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    setTimeout: (callback, ms) => { assert.equal(ms, 30000); timer = callback; return 1 }, clearTimeout () {},
    fetch: (url, options) => {
      signal = options.signal
      return new Promise((resolve, reject) => signal.addEventListener('abort', () => reject(new Error('AbortError'))))
    }
  })
  const pending = mod.protectedDownload('/file', 'x.csv')
  assert.ok(signal)
  timer()
  await assert.rejects(pending, error => {
    assert.equal(error.message, '请求超时，请稍后重试')
    assert.ok(error.diagnosticMessage)
    return true
  })
  assert.equal(signal.aborted, true)
})

test('受保护下载响应体停滞也会超时，读取中断保留诊断信息', async () => {
  let currentTimer
  let signal
  const deps = { './auth': { getToken: () => 'token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages }
  const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    setTimeout: callback => { currentTimer = callback; return 1 }, clearTimeout () {},
    fetch: async (url, options) => {
      signal = options.signal
      return { ok: true, headers: { get: () => 'text/csv' }, blob: () => new Promise((resolve, reject) => {
        signal.addEventListener('abort', () => reject(new Error('stream interrupted')))
      }) }
    }
  })
  const pending = mod.protectedDownload('/file', 'x.csv')
  await new Promise(resolve => setImmediate(resolve))
  currentTimer()
  await assert.rejects(pending, /请求超时，请稍后重试/)
  assert.equal(signal.aborted, true)
})

test('流式响应长时间没有新数据时中止读取', async () => {
  let currentTimer
  let signal
  const deps = { './auth': { getToken: () => 'token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages }
  const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    setTimeout: callback => { currentTimer = callback; return 1 }, clearTimeout () {},
    fetch: async (url, options) => {
      signal = options.signal
      return { ok: true, headers: { get: () => 'text/csv' }, body: { getReader: () => ({
        read: () => new Promise((resolve, reject) => signal.addEventListener('abort', () => reject(new Error('stream aborted')))),
        cancel () {}
      }) } }
    }
  })
  const pending = mod.protectedDownload('/file', 'x.csv')
  await new Promise(resolve => setImmediate(resolve))
  currentTimer()
  await assert.rejects(pending, /请求超时，请稍后重试/)
  assert.equal(signal.aborted, true)
})

test('受保护下载传输中断显示网络提示并保留原始异常供诊断', async () => {
  const deps = { './auth': { getToken: () => 'token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages }
  const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    fetch: async () => ({ ok: true, headers: { get: () => 'text/csv' }, blob: async () => { throw new Error('socket hang up: 502') } })
  })
  await assert.rejects(mod.protectedDownload('/file', 'x.csv'), error => {
    assert.equal(error.message, '网络连接异常，请检查网络后重试')
    assert.equal(error.diagnosticMessage, 'socket hang up: 502')
    return true
  })
})

test('受保护下载持续收到数据时刷新超时，不截断正常文件', async () => {
  const timers = []
  const reads = []
  const saved = []
  const deps = { './auth': { getToken: () => 'token' }, './deployment': { apiBase: '/api' }, '@shared/errorMessages.mjs': errorMessages }
  const reader = { read: () => new Promise(resolve => reads.push(resolve)), cancel () {} }
  const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
    setTimeout: (callback, ms) => { const timer = { callback, ms, cleared: false }; timers.push(timer); return timer },
    clearTimeout: timer => { timer.cleared = true },
    document: { createElement: () => ({ click () { saved.push(this.download) }, remove () {} }), body: { appendChild () {} } },
    fetch: async () => ({ ok: true, headers: { get: () => 'text/csv' }, body: { getReader: () => reader } })
  })
  const pending = mod.protectedDownload('/file', 'x.csv')
  await new Promise(resolve => setImmediate(resolve))
  const beforeChunk = timers.filter(timer => timer.ms === 30000).at(-1)
  reads.shift()({ done: false, value: new TextEncoder().encode('姓名,学校\n') })
  await new Promise(resolve => setImmediate(resolve))
  assert.equal(beforeChunk.cleared, true)
  assert.notEqual(timers.filter(timer => timer.ms === 30000).at(-1), beforeChunk)
  reads.shift()({ done: true })
  await pending
  assert.deepEqual(saved, ['x.csv'])
  assert.equal(timers.filter(timer => timer.ms === 30000).at(-1).cleared, true)
})

test('导出完成后保存可重试任务，刷新恢复不会丢失或串用账号', () => {
  const values = new Map()
  const window = { localStorage: {
    getItem: key => values.get(key) || null,
    setItem: (key, value) => values.set(key, value),
    removeItem: key => values.delete(key)
  } }
  const store = loadModule('admin-web/src/utils/answerExportTask.js', {}, { window })
  store.saveAnswerExportTask('submitted', 'owner-1', 'task-1')
  const initial = store.loadAnswerExportState('submitted', 'owner-1')
  assert.equal(initial.ready, false)
  store.markAnswerExportReady('submitted', 'owner-1', 'task-1')
  const ready = store.loadAnswerExportState('submitted', 'owner-1')
  assert.deepEqual(ready, { ...initial, ready: true })
  assert.equal(store.loadAnswerExportTask('submitted', 'owner-1'), 'task-1')
  assert.equal(store.loadAnswerExportState('submitted', 'owner-2'), null)
  store.markAnswerExportReady('submitted', 'owner-1', 'other-task')
  assert.equal(store.loadAnswerExportTask('submitted', 'owner-1'), 'task-1')
  store.clearAnswerExportTask('submitted', 'owner-1')
  assert.equal(store.loadAnswerExportState('submitted', 'owner-1'), null)
})

test('受保护下载保存 CSV 和 XLSX，拒绝 HTML 错误页', async () => {
  const deps = {
    './auth': { getToken: () => 'token' },
    './deployment': { apiBase: '/api' },
    '@shared/errorMessages.mjs': errorMessages
  }
  const saved = []
  const document = { createElement: () => ({ click () { saved.push(this.download) }, remove () {} }), body: { appendChild () {} } }
  async function download (filename, type, body) {
    const mod = loadModule('admin-web/src/utils/protectedDownload.js', deps, {
      document, fetch: async () => ({ ok: true, headers: { get: () => type }, blob: async () => new Blob([body], { type }) })
    })
    return mod.protectedDownload('/file', filename)
  }
  await download('report.csv', 'text/csv; charset=utf-8', '姓名,学校\n张三,一小')
  await download('account.xlsx', 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet', 'PK')
  await assert.rejects(download('report.csv', 'text/html', '<html>502 Bad Gateway</html>'), /下载失败/)
  await assert.rejects(download('report.csv', 'application/octet-stream', '<!doctype html><html>Bad Gateway</html>'), /下载失败/)
  assert.deepEqual(saved, ['report.csv', 'account.xlsx'])
})
