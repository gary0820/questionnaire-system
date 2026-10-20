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
 * 测试账号来自 sql/test_data_exam.sql：gy001_s01 / 张伟（贵阳市第一中学 八年级，初中学生）
 * 初始密码统一 123456（库里是明文，首次登录成功时后端会懒加密成 BCrypt 写回）。
 *
 * 2026-10-20 晚（采纳师兄版库 + 答卷端加密码）之后，登录页是四个控件：
 *     身份(下拉) → 问卷(下拉) → 账号 → 密码
 * 原来「学号 + 姓名」那套断言整个作废：姓名框没了，多了密码框和两个下拉。
 * ⚠️ 下拉的值不能靠改 input.value 设置 —— el-select 的 inner 是只读的，
 *    改了也只是「看起来有字」，v-model 不动，提交时空值被本地校验拦下，
 *    现象是点了没反应。必须真实点击，所以下面有 pickOption。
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
     * 打开第 n 个下拉（0 = 身份，1 = 问卷），点中文本为 label 的选项。
     *
     * 为什么不能像文本框那样改 value：el-select 渲染出来的 input 带 readonly，
     * 改它的 .value 只会让框里「看起来有字」，组件的 v-model 纹丝不动，
     * 提交时 form.questionnaireId 还是空 —— 现象是点了没反应。只能真实点击。
     * 选择器限定 .el-select 之下：账号和密码框也是 .el-input__inner，不限定会点错对象。
     */
    async function pickOption (idx, label) {
      await evalJs(`document.querySelectorAll('.el-select .el-input__inner')[${idx}].click()`)
      await sleep(600)
      const r = await evalJs(`(function(){
        var dds = document.querySelectorAll('.el-select-dropdown');
        var vis = null;
        for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
        if (!vis) return 'no-dropdown';
        var items = vis.querySelectorAll('.el-select-dropdown__item');
        for (var j=0;j<items.length;j++){
          if (items[j].textContent.trim() === ${JSON.stringify(label)}) { items[j].click(); return 'clicked' }
        }
        return 'not-found:' + Array.prototype.map.call(items, function(x){return x.textContent.trim()}).join('|');
      })()`)
      await sleep(600)
      return r
    }

    /** 选「初中学生 + 初中学生问卷」—— gy001_s01 是八年级，属于这个角色 */
    async function pickJunior () {
      await pickOption(0, '初中学生')
      await pickOption(1, '初中学生问卷')
    }

    /**
     * 填账号 + 密码，按 placeholder 定位而不是下标。
     * 页面上混着两个 el-select 自带的 input，用下标会错位；
     * 直接改 .value 不触发 v-model，必须走原生 setter + input 事件。
     */
    const fillCreds = (u, p) => `(function(){
      var ins = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      var acc = null, pwd = null;
      for (var i=0;i<ins.length;i++){
        var ph = ins[i].placeholder || '';
        if (!acc && ph.indexOf('学号') >= 0) acc = ins[i];
        if (!pwd && ph.indexOf('密码') >= 0) pwd = ins[i];
      }
      if (!acc || !pwd) return 'missing-input, placeholders=' + Array.prototype.map.call(ins, function(x){return x.placeholder}).join('|');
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
      return p ? JSON.stringify({ username: p.username, realName: p.realName, questionnaireId: p.questionnaireId, questionnaireName: p.questionnaireName, schoolName: p.schoolName }) : 'NULL';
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
    // 4 个 input = 两个 el-select 自带的 inner + 账号 + 密码
    record('E2 登录页渲染（2 个下拉 + 账号 + 密码 + 按钮）', r2.inputs === 4 && r2.btn.indexOf('进入问卷') >= 0, rendered)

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
    // 四个必填项（身份 / 问卷 / 账号 / 密码）都该报错
    record('E3 空表单提交 → 本地校验拦截', r3.errors >= 4 && r3.path === '/login', e3)
    record('E3b 本地校验未发请求（无 token 写入）', r3.token === null, 'token=' + r3.token)

    // ---------- E4 密码错误 → 停在登录页，且【不能整页刷新】 ----------
    // 判定手法：先在 JS 上下文里埋一个标记，若发生整页刷新，标记会蒸发。
    // 这是「skipAuthRedirect 到底有没有生效」唯一可靠的证据 ——
    // 光看路径没变是不够的：整页刷新回 /login 路径也一样是 /login。
    //
    // ⚠️ 必须先把身份和问卷选好：四项里任一为空都会被本地校验拦下、根本不发请求，
    //    那就测不到「401 不跳页」这件事 —— 而那正是本用例唯一的目的。
    //    后端对「账号不存在」和「密码错误」给的是同一句「账号或密码错误」。
    await pickJunior()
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

    // ---------- E5 正确账号 + 密码 → 进答题页 ----------
    // 身份和问卷在 E4 已选好、页面也没刷新，这里只把密码从错的改成对的
    await pickJunior()
    await evalJs(fillCreds('gy001_s01', '123456'))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/', 'E5')
      record('E5 正确账号+密码 → 进入 /', true, u)
    } catch (e) {
      record('E5 正确账号+密码 → 进入 /', false, e.message)
    }
    await sleep(800)
    const prof = await readProfile()
    record('E5b store.profile 已填充', prof.indexOf('"realName":"张伟"') >= 0 && prof.indexOf('"questionnaireName":"初中学生问卷"') >= 0, prof)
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

    // ---------- E10 账号前后带空格也能登录（提交前 username.trim()） ----------
    // 机房里学生从 Excel 复制学号，带出首尾空格是常态；
    // 不 trim 的表现是「明明看着对却登不进」，而且没有任何提示指向空格。
    // ⚠️ 密码不能 trim：空格是密码里的合法字符，trim 会让设过含空格密码的人永远登不进。
    // E9 退出后 Login 组件重新挂载，表单是空的，这里必须重新选身份和问卷。
    await pickJunior()
    await evalJs(fillCreds('  gy001_s01  ', '123456'))
    await clickSubmit()
    try {
      u = await waitPath(p => p === '/', 'E10')
      record('E10 账号带空格 → 仍能登录', true, u)
    } catch (e) {
      record('E10 账号带空格 → 仍能登录', false, e.message)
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
