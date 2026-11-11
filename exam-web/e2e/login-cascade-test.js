/**
 * 验证改造后的答卷端登录流程（2026-10-23 新流程）。
 * 前提：exam-web serve 在 8090、后端 8190、Redis 已启动。
 *
 * 新流程（今天刚改）：
 *   ① 登录页只填「账号 + 密码」→ POST /api/exam/login（body 仅 {username,password}），
 *      原来的「身份 → 问卷」两级下拉整段拆掉了（那套下拉数据要跨 question 服务拿，长期 404/空）。
 *   ② 登录成功跳「选择问卷」页 /questionnaires → GET /api/exam/my-questionnaires 拿可答清单。
 *   ③ 选中一套 → POST /api/exam/questionnaire/{id} → 跳答题页 /。
 *
 * 用真实点击而不是直接改 Vue data：
 * 直接改 data 会绕过 el-radio 的 change 事件，
 * 「选中后 selectedId 变了、按钮才解禁」这类逻辑就测不出来 —— 而那正是最容易写错的地方。
 *
 * 注意这个脚本不测「跨学段被拒」：旧流程里那道闸在登录页（选了小学问卷却用初中账号），
 * 新流程登录不再带 questionnaireId，这道校验挪到了「选择问卷」页的选卷接口里，
 * 本脚本聚焦登录 → 选卷主链路，跨角色拒绝留给后端集成测试覆盖。
 */
const { spawn, execSync } = require('child_process')
const fs = require('fs')
const os = require('os')
const path = require('path')

const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const PORT = 9234
const BASE = 'http://localhost:8090'
// 2026-10-20：原来指向 D:\Question\docs\screens（那个目录早已删除，跑一次就报 ENOENT），
// 改为脚本同级的 shots\ —— 跟着工程走，不依赖仓库外路径。已加进 .gitignore。
const OUTDIR = path.join(__dirname, 'shots')
const USER_DATA = path.join(os.tmpdir(), 'ab-exam-' + Date.now())

const sleep = ms => new Promise(r => setTimeout(r, ms))

async function waitCdp (url, timeoutMs) {
  const t0 = Date.now()
  while (Date.now() - t0 < timeoutMs) {
    try {
      const r = await fetch(url)
      if (r.ok) return await r.json()
    } catch (e) { /* retry */ }
    await sleep(300)
  }
  throw new Error('CDP 未就绪')
}

;(async () => {
  let proc
  const log = []
  const ok = []
  const bad = []
  const check = (cond, name, extra) => {
    if (cond) { ok.push('PASS ' + name) } else { bad.push('FAIL ' + name + (extra ? ' | ' + extra : '')) }
  }

  try {
    fs.mkdirSync(OUTDIR, { recursive: true })
    fs.mkdirSync(USER_DATA, { recursive: true })

    proc = spawn(EDGE, [
      '--headless=new',
      '--remote-debugging-port=' + PORT,
      '--user-data-dir=' + USER_DATA,
      '--no-first-run',
      '--no-default-browser-check',
      '--disable-gpu',
      '--window-size=1180,860',
      'about:blank'
    ], { stdio: 'ignore' })

    await waitCdp('http://127.0.0.1:' + PORT + '/json/version', 30000)
    const targets = await fetch('http://127.0.0.1:' + PORT + '/json').then(r => r.json())
    const page = targets.find(t => t.type === 'page')

    const ws = new WebSocket(page.webSocketDebuggerUrl)
    await new Promise((res, rej) => { ws.onopen = res; ws.onerror = () => rej(new Error('ws error')) })

    let msgId = 0
    const pending = new Map()
    ws.onmessage = ev => {
      let m
      try { m = JSON.parse(ev.data) } catch (e) { return }
      if (m.id && pending.has(m.id)) { pending.get(m.id)(m); pending.delete(m.id) }
    }
    const send = (method, params) => new Promise(res => {
      const id = ++msgId
      pending.set(id, res)
      ws.send(JSON.stringify({ id, method, params: params || {} }))
    })
    const evalJs = async expr => {
      const r = await send('Runtime.evaluate', { expression: expr, returnByValue: true, awaitPromise: true })
      if (r.result && r.result.exceptionDetails) {
        return { __err: r.result.exceptionDetails.text + ' ' + (r.result.exceptionDetails.exception || {}).description }
      }
      return r.result && r.result.result ? r.result.result.value : undefined
    }
    const shot = async name => {
      const r = await send('Page.captureScreenshot', { format: 'png' })
      const p = path.join(OUTDIR, name)
      fs.writeFileSync(p, Buffer.from(r.result.data, 'base64'))
      log.push('saved ' + p)
    }

    await send('Page.enable')
    await send('Runtime.enable')
    await send('Emulation.setDeviceMetricsOverride', { width: 1180, height: 800, deviceScaleFactor: 1, mobile: false })

    // ── ① 打开登录页
    await send('Page.navigate', { url: BASE + '/login' })
    await sleep(3000)
    await evalJs('localStorage.clear()')
    await send('Page.navigate', { url: BASE + '/login' })
    await sleep(2500)

    // 页面结构：0 个 el-select、2 个 input（账号 + 密码）、绝不能再出现「姓名」输入框。
    // 2026-10-23 把两级下拉整个拆掉了 —— 那两套下拉的数据要跨服务（question 服务）拿，
    // 接口长期 404/空列表，下拉一直是空的。现在登录只管账号密码，问卷去下一页选。
    const shape = await evalJs(`(function(){
      return {
        selects: document.querySelectorAll('.el-select').length,
        inputs: document.querySelectorAll('input').length,
        placeholders: Array.prototype.map.call(document.querySelectorAll('input'), function(i){ return i.placeholder }),
        title: (document.querySelector('.title')||{}).textContent,
        btn: (document.querySelector('.submit')||{}).innerText
      }
    })()`)
    log.push('shape=' + JSON.stringify(shape))
    check(shape && shape.selects === 0, '登录页已无下拉（两级联动已拆除）', JSON.stringify(shape))
    check(shape && shape.inputs === 2, '登录页恰有 2 个输入框（账号 + 密码）', JSON.stringify(shape && shape.inputs))
    check(shape && !shape.placeholders.join('|').includes('姓名'), '姓名输入框已移除')
    check(shape && shape.placeholders.join('|').indexOf('密码') >= 0, '登录页有密码框（答卷端改为账号+密码）', JSON.stringify(shape && shape.placeholders))
    check(shape && shape.btn && shape.btn.indexOf('进入问卷') >= 0, '登录按钮文案为「进入问卷」', shape && shape.btn)

    // ── ② 填账号 + 密码 → 点「进入问卷」→ 应跳到「选择问卷」页
    // 2026-10-23：不再把问卷选在登录页，登录成功一律落到 /questionnaires，
    // 直接进答题页会因为「会话里还没有 questionnaireId」而被守卫弹回。
    // 账号框的 placeholder 现在没有固定文案（accountPlaceholder 未设值），
    // 改用「不是 password 的那个 input」来认账号，比靠占位符稳。
    const filled = await evalJs(`(function(){
      var ins = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      var acc = null, pwd = null;
      for (var i=0;i<ins.length;i++){
        if (ins[i].type === 'password') pwd = ins[i];
        else if (!acc) acc = ins[i];
      }
      if (!acc || !pwd) return 'missing-input, types=' + Array.prototype.map.call(ins, function(x){return x.type}).join('|');
      setter.call(acc, 'gy001_s01');
      acc.dispatchEvent(new Event('input', { bubbles: true }));
      setter.call(pwd, '123456');
      pwd.dispatchEvent(new Event('input', { bubbles: true }));
      return 'filled';
    })()`)
    log.push('filled=' + filled)
    check(filled === 'filled', '账号 + 密码已填入', filled)
    await shot('2.2-exam-login-filled.png')

    await evalJs(`document.querySelector('.submit').click()`)
    await sleep(3000)

    const afterLogin = await evalJs(`(function(){
      return { url: location.pathname, body: document.body.innerText.replace(/\\s+/g,' ').slice(0, 400) }
    })()`)
    log.push('afterLogin=' + JSON.stringify(afterLogin))
    check(afterLogin && afterLogin.url === '/questionnaires', '登录成功跳到 /questionnaires（而非答题页）', JSON.stringify(afterLogin && afterLogin.url))
    await shot('2.2-exam-login-groups.png')

    // 列表是登录后异步拉取的，等一会儿再读，避免读到空列表误判
    await sleep(1500)

    // ── ③ 「选择问卷」页断言
    const picker = await evalJs(`(function(){
      return {
        title: (document.querySelector('.card-title')||{}).innerText,
        items: document.querySelectorAll('.item').length,
        titles: Array.prototype.map.call(document.querySelectorAll('.item-title'), function(s){ return s.textContent.trim() }),
        roles: Array.prototype.map.call(document.querySelectorAll('.item-role'), function(s){ return s.textContent.trim() }),
        btn: (document.querySelector('.submit')||{}).innerText
      }
    })()`)
    log.push('picker=' + JSON.stringify(picker))
    check(picker && picker.title === '选择本次要填写的问卷', '选择问卷页标题正确', JSON.stringify(picker && picker.title))
    // gy001_s01 是初中学生，可答 2 套（questionnaireId 3 和 4）
    check(picker && picker.items === 2, '初中学生 gy001_s01 可答 2 套问卷', JSON.stringify(picker && picker.items))
    // 问卷名要 question 服务提供、当前没接上 → 降级成「问卷 #id」。
    // 这里只断言形如「问卷 #数字」，不绑定具体中文名（那是未来才有的）。
    check(picker && picker.titles.length === 2 && picker.titles.every(function(t){ return /^问卷 #\\d+$/.test(t) }), '问卷显示为「问卷 #id」降级形式', JSON.stringify(picker && picker.titles))
    check(picker && picker.roles.some(function(r){ return r.indexOf('初中学生') >= 0 }), '角色名「初中学生」有显示', JSON.stringify(picker && picker.roles))
    check(picker && picker.btn && picker.btn.indexOf('开始答题') >= 0, '开始答题按钮存在', picker && picker.btn)

    // ── ④ 选中第一套 → 点「开始答题」→ 跳到答题页，且 /exam/me 回显 questionnaireId
    // 点 .item（el-radio 的 label）即选中该问卷；el-radio 是受控组件，
    // 直接改 DOM 不触发 v-model，selectedId 仍是 null，按钮 .submit 的
    // :disabled="!selectedId" 不会解开，点了没反应 —— 必须真实点击。
    await evalJs(`document.querySelectorAll('.item')[0].click()`)
    await sleep(600)
    await evalJs(`document.querySelector('.submit').click()`)
    await sleep(3000)

    const afterStart = await evalJs(`(function(){
      return { url: location.pathname, body: document.body.innerText.replace(/\\s+/g,' ').slice(0, 300) }
    })()`)
    log.push('afterStart=' + JSON.stringify(afterStart))
    check(afterStart && afterStart.url === '/', '选完卷跳到答题页 /', JSON.stringify(afterStart && afterStart.url))
    await shot('2.2-exam-home.png')

    // 直接打 /api/exam/me，用 localStorage 里的 token 带 Authorization，
    // 验证后端会话里确实写入了 questionnaireId（选卷这道关的核心目的）。
    // 后端包成 { code:0, data:{...} }，data 里才有 questionnaireId。
    const me = await evalJs(`(async function(){
      var t = localStorage.getItem('survey_exam_token');
      if (!t) return 'NO-TOKEN';
      var r = await fetch('/api/exam/me', { headers: { Authorization: 'Bearer ' + t }, credentials: 'same-origin' });
      if (!r.ok) return 'HTTP ' + r.status;
      var j = await r.json();
      var d = (j && j.data) ? j.data : j;
      return JSON.stringify(d);
    })()`)
    log.push('me=' + me)
    check(me && me !== 'NO-TOKEN' && /"questionnaireId"\\s*:\\s*\\d+/.test(me), 'GET /exam/me 回显 questionnaireId', me)
  } catch (e) {
    bad.push('ERROR ' + (e && e.stack || e))
  } finally {
    if (proc && proc.pid) {
      try { execSync('taskkill /PID ' + proc.pid + '/T /F', { stdio: 'ignore' }) } catch (e) {}
    }
    const summary = [
      '=== RESULT: ' + ok.length + ' passed, ' + bad.length + ' failed ===',
      ...ok, ...bad, '', '--- LOG ---', ...log
    ].join('\n')
    fs.writeFileSync('D:\\Question\\.workbuddy\\exam-login-e2e.log', summary, 'utf8')
    process.exit(0)
  }
})()
