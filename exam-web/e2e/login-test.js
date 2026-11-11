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
 * 测试账号来自 sql/schema.sql（第三/四部分）：gy001_s01 / 张伟（贵阳市第一中学 八年级，初中学生）
 * 初始密码统一 123456（库里是明文，首次登录成功时后端会懒加密成 BCrypt 写回）。
 *
 * 2026-10-23 之后，登录页只剩两个控件：账号 → 密码（两级下拉整段拆掉了，
 * 问卷改到登录后的「选择问卷」页选）。原来「身份(下拉) → 问卷(下拉)」那套断言整个作废，
 * pickOption / pickJunior 也删了，换成「登录 → 选卷」两套真实点击动作。
 *
 * 本次重点验证路由守卫的新行为：
 *   ① 已登录访问 /login → 重定向到 /questionnaires（不是旧的 /）
 *   ② 已登录但没选卷时访问 / → 重定向到 /questionnaires
 *   ③ 选完卷后访问 / → 留在 /
 * ⚠️ el-radio 的值不能靠改 DOM 设置 —— 直接改 checked 只是「看起来选中」，
 *    v-model(selectedId) 不动，按钮 .submit 的 :disabled="!selectedId" 不会解开，
 *    点了没反应。必须真实点击 .item（label），所以下面有 pickQuestionnaire。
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

    /**
     * 2026-10-23：原来这里是两个 el-select 下拉（身份 → 问卷），
     * 现在登录页彻底没有下拉了 —— 问卷改到登录后的「选择问卷」页选。
     * 所以 pickOption / pickJunior 整段删掉，换成下面「选卷」这套动作。
     */

    /**
     * 在「选择问卷」页里选中第 idx 套（点 el-radio 的 label .item），
     * 再点「开始答题」跳到答题页。
     *
     * 为什么点 .item 而不是改 radio 的 checked：el-radio 是受控组件，
     * 直接改 DOM 不触发 v-model，selectedId 还是 null，
     * 按钮 .submit 的 :disabled="!selectedId" 不会解开，点了没反应。
     * 必须真实点击 label 才会走组件那套选中逻辑，按钮才解禁。
     */
    async function pickQuestionnaire (idx) {
      // 列表是登录后异步拉取的，先轮询等 .item 渲染出来再点，
      // 否则点击落在还不存在的元素上、selectedId 仍是 null，按钮解不开、点了没反应。
      let ready = false
      for (let i = 0; i < 40; i++) {
        ready = await evalJs(`document.querySelectorAll('.item').length > ${idx}`)
        if (ready) break
        await sleep(200)
      }
      if (!ready) {
        throw new Error('选卷页 .item 迟迟未渲染（idx=' + idx + '）')
      }
      await evalJs(`document.querySelectorAll('.item')[${idx}].click()`)
      await sleep(600)
      await evalJs(`document.querySelector('.submit').click()`)
      await sleep(600)
    }

    /**
     * 填账号 + 密码，按类型定位而不是占位符。
     * 2026-10-23 后登录页只剩两个 input：账号（普通文本）、密码（type=password），
     * 账号框的 placeholder 现在没有固定文案（accountPlaceholder 未设值），
     * 靠「不是 password 的那个」来认账号更稳。
     * 直接改 .value 不触发 v-model，必须走原生 setter + input 事件。
     */
    const fillCreds = (u, p) => `(function(){
      var ins = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      var acc = null, pwd = null;
      for (var i=0;i<ins.length;i++){
        if (ins[i].type === 'password') pwd = ins[i];
        else if (!acc) acc = ins[i];
      }
      if (!acc || !pwd) return 'missing-input, types=' + Array.prototype.map.call(ins, function(x){return x.type}).join('|');
      setter.call(acc, ${JSON.stringify(u)});
      acc.dispatchEvent(new Event('input', { bubbles: true }));
      setter.call(pwd, ${JSON.stringify(p)});
      pwd.dispatchEvent(new Event('input', { bubbles: true }));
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
      // 2026-10-20：quizCode 随 questionnaire.code 列一起没了，现在是 questionnaireId / questionnaireName
      return p ? JSON.stringify({ username: p.username, realName: p.realName, roleName: p.roleName, questionnaireId: p.questionnaireId, questionnaireName: p.questionnaireName, schoolName: p.schoolName }) : 'NULL';
    })()`)

    const token = () => evalJs('localStorage.getItem("survey_exam_token")')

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
    // 2026-10-23：登录页不再有两级下拉，只剩「账号 + 密码」两个输入框 + 进入问卷按钮。
    await sleep(600)
    const rendered = await evalJs(`(function(){
      var ins = document.querySelectorAll('input');
      var title = document.querySelector('.subtitle');
      var btn = document.querySelector('.submit');
      return JSON.stringify({ inputs: ins.length, selects: document.querySelectorAll('.el-select').length, subtitle: title ? title.innerText : '', btn: btn ? btn.innerText.trim() : '' });
    })()`)
    const r2 = JSON.parse(rendered)
    // 2 个 input = 账号 + 密码；0 个 el-select = 两级下拉已拆除
    record('E2 登录页渲染（账号+密码，无下拉）', r2.inputs === 2 && r2.selects === 0 && r2.btn.indexOf('进入问卷') >= 0, rendered)

    // ---------- E3 空表单提交 → 本地校验拦截，不发请求 ----------
    await clickSubmit()
    await sleep(700)
    const e3 = await evalJs(`(function(){
      return JSON.stringify({
        errors: document.querySelectorAll('.el-form-item__error').length,
        token: localStorage.getItem('survey_exam_token'),
        path: location.pathname
      });
    })()`)
    const r3 = JSON.parse(e3)
    // 两个必填项（账号 / 密码）都该报错
    record('E3 空表单提交 → 本地校验拦截', r3.errors >= 2 && r3.path === '/login', e3)
    record('E3b 本地校验未发请求（无 token 写入）', r3.token === null, 'token=' + r3.token)

    // ---------- E4 密码错误 → 停在登录页，且【不能整页刷新】 ----------
    // 判定手法：先在 JS 上下文里埋一个标记，若发生整页刷新，标记会蒸发。
    // 这是「skipAuthRedirect 到底有没有生效」唯一可靠的证据 ——
    // 光看路径没变是不够的：整页刷新回 /login 路径也一样是 /login。
    // 后端对「账号不存在」和「密码错误」给的是同一句「账号或密码错误」。
    await evalJs('window.__noReloadMarker = "alive"')
    navs.length = 0
    say('E4 填表: ' + await evalJs(fillCreds('gy001_s01', 'wrong-pwd')))
    await clickSubmit()
    await sleep(1600)

    const marker = await evalJs('window.__noReloadMarker || "GONE"')
    const p4 = await evalJs('location.pathname')
    const msg4 = await evalJs(`(function(){
      var ms = document.querySelectorAll('.el-message');
      return ms.length ? ms[ms.length - 1].innerText : '';
    })()`)
    record('E4 密码错误 → 停在 /login', p4 === '/login', p4)
    record('E4b 密码错误【未整页刷新】（skipAuthRedirect 生效）', marker === 'alive', '标记=' + marker + '  轨迹=' + (navs.join(' | ') || '无'))
    record('E4c 有错误提示弹出', /账号或密码错误/.test(msg4), msg4 || '(无提示)')
    record('E4d 失败后未写入 token', (await token()) === null, 'token=' + await token())

    // ---------- E5 正确账号 + 密码 → 进「选择问卷」页（不是答题页） ----------
    // 2026-10-23：登录成功一律落到 /questionnaires，而不是直接进 /。
    // 直接进答题页会因为「会话里还没有 questionnaireId」被守卫弹回，反而更糟。
    await evalJs(fillCreds('gy001_s01', '123456'))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/questionnaires', 'E5')
      record('E5 正确账号+密码 → 进入 /questionnaires', true, u)
    } catch (e) {
      record('E5 正确账号+密码 → 进入 /questionnaires', false, e.message)
    }
    await sleep(800)
    const prof = await readProfile()
    record('E5b store.profile 已填充', prof.indexOf('"realName":"张伟"') >= 0 && prof.indexOf('"roleName":"初中学生"') >= 0, prof)
    record('E5c token 已写入 localStorage', !!(await token()), 'len=' + String(await token()).length)

    // ---------- E6 「选择问卷」页身份栏展示 ----------
    const ident = await evalJs(`(function(){
      var el = document.querySelector('.identity');
      return el ? el.innerText : '(无 .identity)';
    })()`)
    record('E6 选择页身份栏 = 学校·年级·姓名', ident.indexOf('贵阳市第一中学') >= 0 && ident.indexOf('张伟') >= 0, ident)

    // ---------- E7 已登录但没选卷时访问 / → 重定向到 /questionnaires ----------
    // 守卫逻辑：登录了、但 profile.questionnaireId 还是 null、且目标不是选卷页，
    // 就拦去 /questionnaires —— 答题页没卷可答，硬进只会看到空页。
    navs.length = 0
    await navigate(BASE + '/')
    try {
      u = await waitPath(p => p === '/questionnaires', 'E7')
      record('E7 未选卷访问 / → 跳 /questionnaires', true, u)
    } catch (e) {
      record('E7 未选卷访问 / → 跳 /questionnaires', false, e.message)
    }

    // ---------- E8 选一套问卷 → 进答题页，且之后访问 / 留在 / ----------
    // 选卷会写会话里的 questionnaireId，并刷新 profile 把这个 id 拉回来，
    // 守卫才认你「已经选过卷」，放行答题页。
    await pickQuestionnaire(0)
    try {
      u = await waitPath(p => p === '/', 'E8')
      record('E8 选卷后进入答题页 /', true, u)
    } catch (e) {
      record('E8 选卷后进入答题页 /', false, e.message)
    }
    await sleep(600)
    navs.length = 0
    await navigate(BASE + '/')
    try {
      u = await waitPath(p => p === '/', 'E8b')
      record('E8b 选卷后访问 / 留在 /（守卫放行）', true, u)
    } catch (e) {
      record('E8b 选卷后访问 / 留在 /（守卫放行）', false, e.message)
    }

    // ---------- E9 已登录访问 /login → 重定向到 /questionnaires（不是 /） ----------
    // 2026-10-23：这里原送 /，现在送 /questionnaires —— 登录完要先选卷。
    navs.length = 0
    await navigate(BASE + '/login')
    try {
      u = await waitPath(p => p === '/questionnaires', 'E9')
      record('E9 已登录访问 /login → 跳 /questionnaires', true, u)
    } catch (e) {
      record('E9 已登录访问 /login → 跳 /questionnaires', false, e.message)
    }

    // ---------- E10 点退出 → 确认 → 回登录页且本地清干净 ----------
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
    record('E10 退出前有二次确认框', boxTitle !== '(无确认框)', boxTitle)

    await evalJs(`(function(){
      var b = document.querySelector('.el-message-box__btns .el-button--primary');
      if (b) b.click();
    })()`)
    try {
      u = await waitPath(p => p === '/login', 'E10')
      record('E10b 确认退出 → 回到 /login', true, u)
    } catch (e) {
      record('E10b 确认退出 → 回到 /login', false, e.message)
    }
    await sleep(500)
    record('E10c 退出后 token 已清除', (await token()) === null, 'token=' + await token())
    record('E10d 退出后 profile 已清空', (await readProfile()) === 'NULL', await readProfile())

    // ---------- E11 账号前后带空格也能登录（提交前 username.trim()） ----------
    // 机房里学生从 Excel 复制学号，带出首尾空格是常态；
    // 不 trim 的表现是「明明看着对却登不进」，而且没有任何提示指向空格。
    // ⚠️ 密码不能 trim：空格是密码里的合法字符，trim 会让设过含空格密码的人永远登不进。
    // E10 退出后 Login 组件重新挂载，表单是空的，这里重新填即可。
    await evalJs(fillCreds('  gy001_s01  ', '123456'))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/questionnaires', 'E11')
      record('E11 账号带空格 → 仍能登录', true, u)
    } catch (e) {
      record('E11 账号带空格 → 仍能登录', false, e.message)
    }

    // ---------- E12 垃圾 token → 跳登录页且 token 被清 ----------
    await evalJs('localStorage.setItem("survey_exam_token", "garbage.token.value")')
    navs.length = 0
    await navigate(BASE + '/')
    try {
      u = await waitPath(p => p === '/login', 'E12')
      record('E12 垃圾 token 访问 / → 跳登录页', true, u)
    } catch (e) {
      record('E12 垃圾 token 访问 / → 跳登录页', false, e.message)
    }
    const left = await token()
    record('E12b 坏 token 已被清除', left === null, 'token=' + left)

    // ---------- E13 无 token 时静默跳转、不弹错误 ----------
    await evalJs('localStorage.clear()')
    await navigate(BASE + '/')
    await waitPath(p => p === '/login', 'E13')
    await sleep(900)
    const msgCount = await evalJs('document.querySelectorAll(".el-message").length')
    record('E13 无 token 时静默跳转、不弹提示', msgCount === 0, 'el-message 数量 = ' + msgCount)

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
