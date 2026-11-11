/**
 * 管理端「登录态 + 路由守卫」端到端测试（阶段 1.5 的回归用例）。
 *
 * 跑法（前提：后端 8190 已启动、admin-web 的 npm run serve 已在 8091 跑着）：
 *     cd admin-web
 *     node e2e/guard-test.js
 * 结果写在 e2e/result.txt，控制台也会打印汇总。
 *
 * 为什么不用 Playwright / Puppeteer：
 * 它们要额外下载一份 Chromium（约 500MB），而本机系统自带的 Edge 就能用。
 * 这里直接说 CDP（Chrome DevTools Protocol）—— 用 Node 22 自带的 fetch + WebSocket
 * 连上 Edge 的调试端口，零依赖。
 *
 * 依赖：Node 18+（需要内置 fetch / WebSocket，Node 22 最稳）、Windows 上的 Edge。
 */
const { spawn, execSync } = require('child_process')
const fs = require('fs')
const os = require('os')
const path = require('path')

const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const PORT = 9229
const BASE = 'http://localhost:8091'
// 用临时目录存浏览器 profile，避免污染工程目录、也免得被 git 提交
const USER_DATA = path.join(os.tmpdir(), 'ab-admin-web-' + Date.now())
const OUT = path.join(__dirname, 'result.txt')

const lines = []
const results = []
function say (s) { lines.push(s) }
function record (name, pass, detail) {
  results.push({ name, pass, detail })
  say((pass ? '[PASS] ' : '[FAIL] ') + name + '  ::  ' + detail)
}

const sleep = ms => new Promise(r => setTimeout(r, ms))

async function waitCdp (url, timeoutMs) {
  const t0 = Date.now()
  let lastErr = ''
  while (Date.now() - t0 < timeoutMs) {
    try {
      const r = await fetch(url)
      if (r.ok) return await r.json()
    } catch (e) { lastErr = e.message }
    await sleep(300)
  }
  throw new Error('CDP 未就绪: ' + url + ' ' + lastErr)
}

;(async () => {
  let proc
  try {
    if (!fs.existsSync(EDGE)) {
      throw new Error('找不到 Edge: ' + EDGE + '（如果装在别处，改脚本顶部的 EDGE 常量）')
    }
    fs.mkdirSync(USER_DATA, { recursive: true })

    proc = spawn(EDGE, [
      '--headless=new',
      '--remote-debugging-port=' + PORT,
      '--user-data-dir=' + USER_DATA,
      '--no-first-run',
      '--no-default-browser-check',
      '--disable-gpu',
      '--disable-features=Translate,OptimizationHints',
      '--window-size=1280,900',
      'about:blank'
    ], { stdio: 'ignore' })

    await waitCdp('http://127.0.0.1:' + PORT + '/json/version', 30000)
    const targets = await fetch('http://127.0.0.1:' + PORT + '/json').then(r => r.json())
    let page = targets.find(t => t.type === 'page')
    if (!page) {
      page = await fetch('http://127.0.0.1:' + PORT + '/json/new?about:blank', { method: 'PUT' }).then(r => r.json())
    }
    say('CDP 已连接: ' + page.url)

    const ws = new WebSocket(page.webSocketDebuggerUrl)
    await new Promise((res, rej) => { ws.onopen = res; ws.onerror = () => rej(new Error('ws error')) })

    let msgId = 0
    const pending = new Map()
    const navs = []
    ws.onmessage = ev => {
      let m
      try { m = JSON.parse(ev.data) } catch (e) { return }
      if (m.id && pending.has(m.id)) {
        pending.get(m.id)(m)
        pending.delete(m.id)
      } else if (m.method === 'Page.frameNavigated' && m.params.frame && !m.params.frame.parentId) {
        // 整页导航（地址栏输入、F5、location.replace）
        navs.push('NAV ' + m.params.frame.url)
      } else if (m.method === 'Page.navigatedWithinDocument') {
        // SPA 内部跳转（router.push / router.replace）
        navs.push('SPA ' + m.params.url)
      }
    }
    function send (method, params) {
      return new Promise(res => {
        const id = ++msgId
        pending.set(id, res)
        ws.send(JSON.stringify({ id, method, params: params || {} }))
      })
    }

    await send('Page.enable')
    await send('Runtime.enable')

    async function evalJs (expr) {
      const r = await send('Runtime.evaluate', { expression: expr, returnByValue: true, awaitPromise: true })
      if (r.result && r.result.exceptionDetails) {
        throw new Error('JS 异常: ' + r.result.exceptionDetails.text)
      }
      return r.result && r.result.result ? r.result.result.value : undefined
    }
    async function navigate (url) {
      await send('Page.navigate', { url })
      await sleep(250)
    }
    async function reload () {
      await send('Page.reload', { ignoreCache: false })
      await sleep(250)
    }

    /** 轮询直到 pathname 满足条件（导航过程中 JS 上下文会短暂失效，所以吞掉异常继续轮） */
    async function waitPath (pred, label, timeoutMs) {
      const t0 = Date.now()
      let last = ''
      while (Date.now() - t0 < (timeoutMs || 12000)) {
        try {
          last = await evalJs('location.pathname + location.search')
          const p = await evalJs('location.pathname')
          if (pred(p, last)) return last
        } catch (e) { /* ignore */ }
        await sleep(120)
      }
      throw new Error('超时(' + label + ')，最终停在 ' + last)
    }

    /** 直接读 Vuex 里的 user，比点按钮看 DOM 可靠 */
    const readUser = () => evalJs(`(function(){
      var el = document.querySelector('#app');
      if (!el || !el.__vue__ || !el.__vue__.$store) return 'NO-STORE';
      return JSON.stringify(el.__vue__.$store.state.user);
    })()`)
    const isAdminUser = j => typeof j === 'string' && j.indexOf('"role":"admin"') >= 0

    // ---------- T1 未登录访问首页 → 送到 /login?redirect=/ ----------
    await navigate(BASE + '/login')
    await waitPath(p => p === '/login', 'T1-准备')
    await evalJs('localStorage.clear()')

    navs.length = 0
    await navigate(BASE + '/')
    let u
    try {
      u = await waitPath(p => p === '/login', 'T1')
      record('T1 未登录访问 / → 跳登录页', true, u + '   (轨迹: ' + (navs.join(' | ') || '无') + ')')
    } catch (e) {
      record('T1 未登录访问 / → 跳登录页', false, e.message)
    }
    record('T1b URL 带 redirect 参数', !!(u && u.indexOf('redirect') >= 0), u || '(无)')

    // ---------- T2 登录 ----------
    const loginClick = await evalJs(`(function(){
      var ins = document.querySelectorAll('input');
      if (ins.length < 2) return 'no-inputs:' + ins.length;
      // 直接改 .value 不会触发 Vue 的 v-model，必须走原生 setter + 派发 input 事件
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(ins[0], 'admin');
      ins[0].dispatchEvent(new Event('input', { bubbles: true }));
      setter.call(ins[1], 'admin123');
      ins[1].dispatchEvent(new Event('input', { bubbles: true }));
      var btn = document.querySelector('.submit') || document.querySelector('.el-button--primary');
      if (!btn) return 'no-button';
      btn.click();
      return 'clicked';
    })()`)
    say('T2 填表: ' + loginClick)

    try {
      u = await waitPath(p => p === '/', 'T2')
      record('T2 登录成功 → 回到 /', true, u)
    } catch (e) {
      record('T2 登录成功 → 回到 /', false, e.message)
    }
    await sleep(1200)
    const u2 = await readUser()
    record('T2b store.user 已填充', isAdminUser(u2), u2)

    // ---------- T3 F5 后仍停在首页（不掉登录） ----------
    navs.length = 0
    await reload()
    try {
      u = await waitPath(p => p === '/', 'T3')
      await sleep(600)
      record('T3 F5 后仍停在 /', (await evalJs('location.pathname')) === '/', u)
    } catch (e) {
      record('T3 F5 后仍停在 /', false, e.message)
    }
    say('T3 刷新轨迹（出现 /login 才说明闪了一下）: ' + (navs.join(' | ') || '无'))
    const u3 = await readUser()
    record('T3b 刷新后 store.user 被 restore 补回', isAdminUser(u3), u3)

    // ---------- T4 已登录访问 /login → 弹回 / ----------
    // 注意这条走的是整页加载：Vuex 会被清空，所以守卫必须「先 restore 再判 public」
    await navigate(BASE + '/login')
    try {
      u = await waitPath(p => p === '/', 'T4')
      record('T4 已登录访问 /login → 弹回 /', true, u)
    } catch (e) {
      record('T4 已登录访问 /login → 弹回 /', false, e.message)
    }

    // ---------- T5 删 token 后刷新 → 跳登录页 ----------
    // 先确保站在受保护页面 / 上，否则在本来就公开的 /login 刷新验不出东西
    await navigate(BASE + '/')
    await waitPath(p => p === '/', 'T5-准备')
    await evalJs('localStorage.removeItem("survey_admin_token")')
    await reload()
    try {
      u = await waitPath(p => p === '/login', 'T5')
      record('T5 删 token 后 F5 → 跳登录页', true, u)
    } catch (e) {
      record('T5 删 token 后 F5 → 跳登录页', false, e.message)
    }
    record('T5b 该场景 URL 带 redirect', !!(u && u.indexOf('redirect') >= 0), u || '(无)')

    // ---------- T6 垃圾 token → 跳登录页，且坏 token 被清掉 ----------
    await evalJs('localStorage.setItem("survey_admin_token", "garbage.token.value")')
    navs.length = 0
    await navigate(BASE + '/')
    try {
      u = await waitPath(p => p === '/login', 'T6')
      record('T6 垃圾 token 访问 / → 跳登录页', true, u)
    } catch (e) {
      record('T6 垃圾 token 访问 / → 跳登录页', false, e.message)
    }
    const leftToken = await evalJs('localStorage.getItem("survey_admin_token")')
    record('T6b 坏 token 已被清除', leftToken === null, 'localStorage.survey_admin_token = ' + leftToken)

    // ---------- T7 从未登录 → 不该弹任何错误提示 ----------
    // 无 token 时 restore 在 hasToken() 就返回了，不该白发请求、也不该弹红条
    await evalJs('localStorage.clear()')
    await navigate(BASE + '/')
    await waitPath(p => p === '/login', 'T7')
    await sleep(800)
    const msgCount = await evalJs('document.querySelectorAll(".el-message").length')
    record('T7 无 token 时静默跳转、不弹提示', msgCount === 0, '页面上 el-message 数量 = ' + msgCount)

    say('')
    say('=== 导航轨迹 ===')
    say(navs.join('\n') || '(空)')

    ws.close()
  } catch (e) {
    say('!!! 脚本异常: ' + (e && e.stack ? e.stack : e))
  } finally {
    if (proc && proc.pid) {
      try { execSync('taskkill /PID ' + proc.pid + ' /T /F', { stdio: 'ignore' }) } catch (e) {}
    }
    const passed = results.filter(r => r.pass).length
    const head = '总计 ' + results.length + ' 项，通过 ' + passed + ' 项，失败 ' + (results.length - passed) + ' 项\n'
    fs.writeFileSync(OUT, head + '\n' + lines.join('\n'), 'utf8')
    console.log(head)
  }
})()
