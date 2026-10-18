/**
 * 答卷端「登录 + 守卫 + 退出」端到端测试（阶段 2.1-B）。
 *
 * 跑法（前提：后端 8190 已启动、exam-web 的 npm run serve 已在 8090 跑着）：
 *     cd exam-web
 *     node e2e/login-test.js
 * 结果写 e2e/result.txt。
 *
 * 复用 admin-web/e2e/guard-test.js 那套「Edge CDP 零依赖」思路：
 * 用 Node 22 自带的 fetch + WebSocket 连本机 Edge 的调试端口，不装 Playwright。
 *
 * 测试账号来自 sql/test_data_scope.sql：gy001_s01 / 张伟（贵阳市第一中学 八年级）
 */
const { spawn, execSync } = require('child_process')
const fs = require('fs')
const os = require('os')
const path = require('path')

const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const PORT = 9231
const BASE = 'http://localhost:8090'
const USER_DATA = path.join(os.tmpdir(), 'ab-exam-web-' + Date.now())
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
      throw new Error('找不到 Edge: ' + EDGE)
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
        navs.push('NAV ' + m.params.frame.url)
      } else if (m.method === 'Page.navigatedWithinDocument') {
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
        throw new Error('JS 异常: ' + JSON.stringify(r.result.exceptionDetails.exception || r.result.exceptionDetails.text))
      }
      return r.result && r.result.result ? r.result.result.value : undefined
    }
    async function navigate (url) {
      await send('Page.navigate', { url })
      await sleep(300)
    }
    async function reload () {
      await send('Page.reload', { ignoreCache: false })
      await sleep(300)
    }
    async function waitPath (pred, label, timeoutMs) {
      const t0 = Date.now()
      let last = ''
      while (Date.now() - t0 < (timeoutMs || 15000)) {
        try {
          last = await evalJs('location.pathname + location.search')
          const p = await evalJs('location.pathname')
          if (pred(p, last)) return last
        } catch (e) { /* 导航中上下文短暂失效 */ }
        await sleep(120)
      }
      throw new Error('超时(' + label + ')，最终停在 ' + last)
    }

    /** 往第 n 个输入框写值：直接改 .value 不触发 v-model，必须走原生 setter + input 事件 */
    const fillScript = (u, n) => `(function(){
      var ins = document.querySelectorAll('input');
      if (ins.length < 2) return 'no-inputs:' + ins.length;
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(ins[0], ${JSON.stringify(u)});
      ins[0].dispatchEvent(new Event('input', { bubbles: true }));
      setter.call(ins[1], ${JSON.stringify(n)});
      ins[1].dispatchEvent(new Event('input', { bubbles: true }));
      return 'filled';
    })()`

    const clickSubmit = () => evalJs(`(function(){
      var btn = document.querySelector('.submit');
      if (!btn) return 'no-button';
      btn.click();
      return 'clicked';
    })()`)

    const readProfile = () => evalJs(`(function(){
      var el = document.querySelector('#app');
      if (!el || !el.__vue__ || !el.__vue__.$store) return 'NO-STORE';
      var p = el.__vue__.$store.state.profile;
      return p ? JSON.stringify({ username: p.username, realName: p.realName, quizCode: p.quizCode, schoolName: p.schoolName }) : 'NULL';
    })()`)

    const token = () => evalJs('localStorage.getItem("survey_token")')

    // ---------- E1 未登录访问 / → 跳登录页（首页不带 redirect） ----------
    await navigate(BASE + '/login')
    await waitPath(p => p === '/login', 'E1-准备')
    await evalJs('localStorage.clear()')

    navs.length = 0
    await navigate(BASE + '/')
    let u
    try {
      u = await waitPath(p => p === '/login', 'E1')
      record('E1 未登录访问 / → 跳登录页', true, u)
      record('E1b 首页跳转不带 redirect 参数', u === '/login', u)
    } catch (e) {
      record('E1 未登录访问 / → 跳登录页', false, e.message)
    }

    // ---------- E2 登录页正常渲染 ----------
    await sleep(600)
    const rendered = await evalJs(`(function(){
      var ins = document.querySelectorAll('input');
      var title = document.querySelector('.subtitle');
      var btn = document.querySelector('.submit');
      return JSON.stringify({ inputs: ins.length, subtitle: title ? title.innerText : '', btn: btn ? btn.innerText.trim() : '' });
    })()`)
    const r2 = JSON.parse(rendered)
    record('E2 登录页渲染（两个输入框 + 按钮）', r2.inputs === 2 && r2.btn.indexOf('进入问卷') >= 0, rendered)

    // ---------- E3 空表单提交 → 本地校验拦截，不发请求 ----------
    await clickSubmit()
    await sleep(700)
    const e3 = await evalJs(`(function(){
      return JSON.stringify({
        errors: document.querySelectorAll('.el-form-item__error').length,
        token: localStorage.getItem('survey_token'),
        path: location.pathname
      });
    })()`)
    const r3 = JSON.parse(e3)
    record('E3 空表单提交 → 本地校验拦截', r3.errors >= 2 && r3.path === '/login', e3)
    record('E3b 本地校验未发请求（无 token 写入）', r3.token === null, 'token=' + r3.token)

    // ---------- E4 姓名错误 → 停在登录页，且【不能整页刷新】 ----------
    // 判定手法：先在 JS 上下文里埋一个标记，若发生整页刷新，标记会蒸发。
    // 这是「skipAuthRedirect 到底有没有生效」唯一可靠的证据 ——
    // 光看路径没变是不够的：整页刷新回 /login 路径也一样是 /login。
    await evalJs('window.__noReloadMarker = "alive"')
    navs.length = 0
    say('E4 填表: ' + await evalJs(fillScript('gy001_s01', '李四')))
    await clickSubmit()
    await sleep(1600)

    const marker = await evalJs('window.__noReloadMarker || "GONE"')
    const p4 = await evalJs('location.pathname')
    const msg4 = await evalJs(`(function(){
      var ms = document.querySelectorAll('.el-message');
      return ms.length ? ms[ms.length - 1].innerText : '';
    })()`)
    record('E4 姓名错误 → 停在 /login', p4 === '/login', p4)
    record('E4b 姓名错误【未整页刷新】（skipAuthRedirect 生效）', marker === 'alive', '标记=' + marker + '  轨迹=' + (navs.join(' | ') || '无'))
    record('E4c 有错误提示弹出', /学号或姓名不正确/.test(msg4), msg4 || '(无提示)')
    record('E4d 失败后未写入 token', (await token()) === null, 'token=' + await token())

    // ---------- E5 正确账号登录 → 进答题页 ----------
    await evalJs(fillScript('gy001_s01', '张伟'))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/', 'E5')
      record('E5 正确学号+姓名 → 进入 /', true, u)
    } catch (e) {
      record('E5 正确学号+姓名 → 进入 /', false, e.message)
    }
    await sleep(800)
    const prof = await readProfile()
    record('E5b store.profile 已填充', prof.indexOf('"realName":"张伟"') >= 0 && prof.indexOf('"quizCode":"Q2026"') >= 0, prof)
    record('E5c token 已写入 localStorage', !!(await token()), 'len=' + String(await token()).length)

    // ---------- E6 首页展示身份信息 ----------
    const ident = await evalJs(`(function(){
      var el = document.querySelector('.identity');
      return el ? el.innerText : '(无 .identity)';
    })()`)
    record('E6 首页身份栏 = 学校·年级·姓名', ident.indexOf('贵阳市第一中学') >= 0 && ident.indexOf('张伟') >= 0, ident)

    // ---------- E7 F5 后仍停在首页（不掉登录） ----------
    navs.length = 0
    await reload()
    try {
      u = await waitPath(p => p === '/', 'E7')
      await sleep(900)
      const prof7 = await readProfile()
      record('E7 F5 后仍停在 /', (await evalJs('location.pathname')) === '/', u)
      record('E7b 刷新后 profile 被 restore 补回', prof7.indexOf('"realName":"张伟"') >= 0, prof7)
      say('E7 刷新轨迹（出现 NAV .../login 才说明闪了一下）: ' + (navs.join(' | ') || '无'))
    } catch (e) {
      record('E7 F5 后仍停在 /', false, e.message)
    }

    // ---------- E8 已登录访问 /login → 弹回 / ----------
    // 这条走整页加载：Vuex 被清空，守卫必须先 restore 再判 public
    await navigate(BASE + '/login')
    try {
      u = await waitPath(p => p === '/', 'E8')
      record('E8 已登录访问 /login → 弹回 /', true, u)
    } catch (e) {
      record('E8 已登录访问 /login → 弹回 /', false, e.message)
    }

    // ---------- E9 点退出 → 确认 → 回登录页且本地清干净 ----------
    await sleep(600)
    await evalJs(`(function(){
      var btns = document.querySelectorAll('.right .el-button');
      if (btns.length) btns[0].click();
    })()`)
    await sleep(700)
    const boxTitle = await evalJs(`(function(){
      var t = document.querySelector('.el-message-box__title');
      return t ? t.innerText : '(无确认框)';
    })()`)
    record('E9 退出前有二次确认框', boxTitle !== '(无确认框)', boxTitle)

    await evalJs(`(function(){
      var b = document.querySelector('.el-message-box__btns .el-button--primary');
      if (b) b.click();
    })()`)
    try {
      u = await waitPath(p => p === '/login', 'E9')
      record('E9b 确认退出 → 回到 /login', true, u)
    } catch (e) {
      record('E9b 确认退出 → 回到 /login', false, e.message)
    }
    await sleep(500)
    record('E9c 退出后 token 已清除', (await token()) === null, 'token=' + await token())
    record('E9d 退出后 profile 已清空', (await readProfile()) === 'NULL', await readProfile())

    // ---------- E10 姓名含空格也能登录（归一化） ----------
    await evalJs(fillScript('gy001_s01', '  张 伟  '))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/', 'E10')
      record('E10 姓名带空格 → 仍能登录', true, u)
    } catch (e) {
      record('E10 姓名带空格 → 仍能登录', false, e.message)
    }

    // ---------- E11 垃圾 token → 跳登录页且 token 被清 ----------
    await evalJs('localStorage.setItem("survey_token", "garbage.token.value")')
    navs.length = 0
    await navigate(BASE + '/')
    try {
      u = await waitPath(p => p === '/login', 'E11')
      record('E11 垃圾 token 访问 / → 跳登录页', true, u)
    } catch (e) {
      record('E11 垃圾 token 访问 / → 跳登录页', false, e.message)
    }
    const left = await token()
    record('E11b 坏 token 已被清除', left === null, 'token=' + left)

    // ---------- E12 无 token 时静默跳转、不弹错误 ----------
    await evalJs('localStorage.clear()')
    await navigate(BASE + '/')
    await waitPath(p => p === '/login', 'E12')
    await sleep(900)
    const msgCount = await evalJs('document.querySelectorAll(".el-message").length')
    record('E12 无 token 时静默跳转、不弹提示', msgCount === 0, 'el-message 数量 = ' + msgCount)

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
