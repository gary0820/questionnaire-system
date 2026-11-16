const assert = require('node:assert/strict')
const { readFileSync } = require('node:fs')
const path = require('node:path')
const test = require('node:test')
const { transformSync } = require('../exam-web/node_modules/@babel/core')

const root = path.resolve(__dirname, '..')
const shared = import('../web-shared/deployment.mjs')
const errorMessages = import('../web-shared/errorMessages.mjs')

// 加载真实模块；只替换浏览器与网络边界，不运行开发服务器或访问云资源。
function load (relativePath, { imports = {}, env = {}, localStorage, window, fetch, document } = {}) {
  const filename = path.join(root, relativePath)
  const { code } = transformSync(readFileSync(filename, 'utf8'), {
    babelrc: false,
    configFile: false,
    plugins: [require.resolve('../exam-web/node_modules/@babel/plugin-transform-modules-commonjs')]
  })
  const module = { exports: {} }
  new Function('require', 'module', 'exports', 'process', 'localStorage', 'window', 'fetch', 'document', '__dirname', code)(
    name => {
      if (name === 'path') return path
      assert.ok(Object.hasOwn(imports, name), '未声明的测试依赖：' + name)
      return imports[name]
    }, module, module.exports, { env }, localStorage, window, fetch, document, path.dirname(filename)
  )
  return module.exports
}

for (const [app, publicPath, tokenKey] of [
  ['exam-web', '/questionnaire/', 'survey_exam_token'],
  ['admin-web', '/questionnairemanager/', 'survey_admin_token']
]) {
  async function deployment (production) {
    const env = {
      NODE_ENV: production ? 'production' : 'development',
      BASE_URL: production ? publicPath : '/'
    }
    if (production) {
      const contents = readFileSync(path.join(root, app, '.env.production'), 'utf8')
      env.VUE_APP_API_BASE = contents.match(/^VUE_APP_API_BASE=(.+)$/m)[1]
    }
    return load(`${app}/src/utils/deployment.js`, {
      env,
      imports: { '@shared/deployment.mjs': await shared }
    })
  }

  test(`${app}：生产路径/hash路由/API前缀一致，本地保持原地址`, async () => {
    for (const production of [false, true]) {
      const actual = await deployment(production)
      const config = load(`${app}/vue.config.js`, {
        env: { NODE_ENV: production ? 'production' : 'development' }
      })
      assert.equal(config.publicPath, production ? publicPath : '/')
      assert.equal(config.productionSourceMap, false)
      assert.equal(actual.apiBase, production ? '/survey-api' : '/api')
      assert.equal(actual.routerMode, production ? 'hash' : 'history')
      assert.equal(actual.loginUrl, production ? `${publicPath}#/login` : '/login')
      const router = readFileSync(path.join(root, app, 'src/router/index.js'), 'utf8')
      assert.match(router, /mode: routerMode/)
      assert.match(router, /base: process\.env\.BASE_URL/)
    }
  })

  test(`${app}：请求使用部署前缀，401只清理本端并返回正确登录页`, async () => {
    for (const production of [false, true]) {
      let options
      let onResponse
      const requests = []
      const redirects = []
      let removals = 0
      const service = { interceptors: {
        request: { use: callback => requests.push(callback) },
        response: { use: callback => { onResponse = callback } }
      } }
      const config = await deployment(production)
      load(`${app}/src/utils/request.js`, {
        imports: {
          axios: { create: value => { options = value; return service } },
          'element-ui': { Message: { warning () {}, error () {} } },
          'element-ui/lib/message': () => {},
          './auth': { getToken: () => 'test-token', removeToken: () => removals++ },
          './deployment': config,
          '@shared/errorMessages.mjs': await errorMessages
        },
        window: { location: { replace: url => redirects.push(url) } }
      })
      assert.equal(options.baseURL, production ? '/survey-api' : '/api')
      assert.equal(requests[0]({ headers: {} }).headers.Authorization, 'Bearer test-token')
      const unauthorized = { data: { code: 401, message: '未登录' }, config: {} }
      await assert.rejects(onResponse(unauthorized), /未登录/)
      await assert.rejects(onResponse(unauthorized), /未登录/)
      assert.deepEqual(redirects, [config.loginUrl])
      assert.equal(removals, 1)
    }
  })

  test(`${app}：登录接口401不触发强制跳转`, async () => {
    let onResponse
    load(`${app}/src/utils/request.js`, {
      imports: {
        axios: { create: () => ({ interceptors: {
          request: { use () {} }, response: { use: callback => { onResponse = callback } }
        } }) },
        'element-ui': { Message: { warning () {}, error () {} } },
        'element-ui/lib/message': () => {},
        './auth': { removeToken: () => assert.fail('不应清除会话') },
        './deployment': await deployment(true),
        '@shared/errorMessages.mjs': await errorMessages
      },
      window: { location: { replace: () => assert.fail('不应跳转') } }
    })
    await assert.rejects(onResponse({
      data: { code: 401, message: '密码错误' }, config: { skipAuthRedirect: true }
    }), /密码错误/)
  })

  test(`${app}：不读取旧token、不覆盖其他端会话`, () => {
    const otherTokenKey = app === 'exam-web' ? 'survey_admin_token' : 'survey_exam_token'
    const data = new Map([
      ['survey_token', 'legacy'], ['unrelated_exam_token', 'old-exam'],
      [otherTokenKey, 'other-client-token']
    ])
    const auth = load(`${app}/src/utils/auth.js`, { localStorage: {
      getItem: key => data.get(key) || null,
      setItem: (key, value) => data.set(key, value),
      removeItem: key => data.delete(key)
    } })
    assert.equal(auth.hasToken(), false)
    auth.setToken('new-token')
    assert.equal(data.get(tokenKey), 'new-token')
    assert.equal(auth.getToken(), 'new-token')
    auth.removeToken()
    assert.equal(data.has(tokenKey), false)
    assert.equal(data.get('survey_token'), 'legacy')
    assert.equal(data.get('unrelated_exam_token'), 'old-exam')
    assert.equal(data.get(otherTokenKey), 'other-client-token')
  })
}

test('管理端下载：票据URL和fetch均使用问卷前缀，保留编码与Authorization', async () => {
  for (const apiBase of ['/api', '/survey-api']) {
    const answer = load('admin-web/src/api/answer.js', { imports: {
      '@/utils/request': {}, '@/utils/deployment': { apiBase }
    } })
    assert.equal(answer.answerExportDownloadUrl('a+b/c='),
      `${apiBase}/exam/answer/export/download?token=a%2Bb%2Fc%3D`)

    let actual
    const download = load('admin-web/src/utils/protectedDownload.js', {
      imports: { './auth': { getToken: () => 'admin-token' }, './deployment': { apiBase }, '@shared/errorMessages.mjs': await errorMessages },
      fetch: async (url, options) => {
        actual = { url, options }
        return {
          headers: { get: () => 'application/json' },
          json: async () => ({ message: '下载未授权' })
        }
      }
    })
    await assert.rejects(download.protectedDownload('/report/export?questionnaireId=1', 'report.csv'), /下载未授权/)
    assert.equal(actual.url, `${apiBase}/report/export?questionnaireId=1`)
    assert.equal(actual.options.headers.Authorization, 'Bearer admin-token')
    assert.equal(actual.options.cache, 'no-store')
  }
})

test('部署参数统一清理末尾斜杠', async () => {
  const { createDeploymentConfig } = await shared
  assert.deepEqual(createDeploymentConfig('production', '/survey-api/', '/questionnaire'), {
    apiBase: '/survey-api', routerMode: 'hash', loginUrl: '/questionnaire/#/login'
  })
})
