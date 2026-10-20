/**
 * 验证改造后的答卷端登录页（身份 → 问卷 → 账号 + 密码）真实可用。
 * 前提：exam-web serve 在 8090、后端 8190、Redis 已启动。
 *
 * 用真实点击而不是直接改 Vue data：
 * 直接改 data 会绕过 el-select 的 change 事件，
 * 「切换身份时清空二级选项」这类逻辑就测不出来 —— 而那正是最容易写错的地方。
 *
 * 2026-10-20 晚（采纳师兄版库 + 答卷端加密码）同步了三处，不改就会全盘 FAIL：
 *   ① 登录页多了密码框（第 4 个 input）→ 步骤 ⑤b / ⑧ 必须填密码，否则后端一律 401
 *   ② 一级选项文本是 exam_role.name「小学学生 / 初中学生」，不再是「小学生 / 初中生」
 *   ③ 身份不符的后端提示改为「你的身份不能填写这套问卷，请重新选择」，
 *      旧断言里的「不符」两个字已经不存在了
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

    // 页面结构：应该是 2 个 el-select + 1 个普通 input，绝不能再出现「姓名」输入框
    const shape = await evalJs(`(function(){
      return {
        selects: document.querySelectorAll('.el-select').length,
        inputs: document.querySelectorAll('input').length,
        placeholders: Array.prototype.map.call(document.querySelectorAll('input'), function(i){ return i.placeholder }),
        title: (document.querySelector('.title')||{}).textContent
      }
    })()`)
    log.push('shape=' + JSON.stringify(shape))
    check(shape && shape.selects === 2, '登录页有 2 个下拉（身份 / 问卷）', JSON.stringify(shape))
    check(shape && !shape.placeholders.join('|').includes('姓名'), '姓名输入框已移除')
    check(shape && shape.placeholders.join('|').includes('密码'), '登录页有密码框（答卷端改为账号+密码）', JSON.stringify(shape && shape.placeholders))

    // ── ② 打开第一个下拉，数选项个数（应为 7 组）
    await evalJs(`document.querySelectorAll('.el-select .el-input__inner')[0].click()`)
    await sleep(700)
    const groups = await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      if (!vis) return null;
      return Array.prototype.map.call(vis.querySelectorAll('.el-select-dropdown__item'), function(li){
        return li.textContent.trim();
      });
    })()`)
    log.push('groups=' + JSON.stringify(groups))
    check(groups && groups.length === 7, '一级下拉 7 组，来自后端实时聚合', JSON.stringify(groups))
    // ⚠️ 选项文本直接来自 exam_role.name，是「小学学生 / 初中学生」不是「小学生 / 初中生」。
    // 改名后这里要是没跟着改，下面的点击会静默找不到目标，后面的断言全变成假失败。
    check(groups && groups.indexOf('小学学生') >= 0 && groups.indexOf('初中学生') >= 0, '含「小学学生 / 初中学生」学段')
    await shot('2.2-exam-login-groups.png')

    // ── ③ 点「初中学生」（gy001_s01 是八年级，属于初中），看二级下拉是否只剩该组问卷
    await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      var items = vis.querySelectorAll('.el-select-dropdown__item');
      for (var j=0;j<items.length;j++){
        if (items[j].textContent.trim() === '初中学生') { items[j].click(); return 'clicked' }
      }
      return 'not found'
    })()`)
    await sleep(800)

    await evalJs(`document.querySelectorAll('.el-select .el-input__inner')[1].click()`)
    await sleep(700)
    const quizzes = await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      if (!vis) return null;
      return Array.prototype.map.call(vis.querySelectorAll('.el-select-dropdown__item'), function(li){
        return li.textContent.trim();
      });
    })()`)
    log.push('quizzes(初中生)=' + JSON.stringify(quizzes))
    check(quizzes && quizzes.length === 2, '选「初中生」后二级只出该组 2 套问卷', JSON.stringify(quizzes))
    check(quizzes && quizzes.indexOf('小学学生问卷') < 0, '切换身份后上一组问卷已消失（联动生效）', JSON.stringify(quizzes))
    await shot('2.2-exam-login-quizzes.png')

    // ── ④ 选第二套问卷（初中体育与心理问卷，故意不选第一项，验证能选中非默认项）
    await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      var items = vis.querySelectorAll('.el-select-dropdown__item');
      if (items.length < 2) return 'too few';
      items[1].click();
      return items[1].textContent.trim();
    })()`)
    await sleep(700)

    // ── ⑤ 输入账号
    const acc = await evalJs(`(function(){
      var inputs = document.querySelectorAll('input');
      var target = null;
      for (var i=0;i<inputs.length;i++){
        if (inputs[i].placeholder && inputs[i].placeholder.indexOf('学号') >= 0) { target = inputs[i]; break }
      }
      if (!target) return 'no input, placeholders=' + Array.prototype.map.call(inputs, function(x){return x.placeholder}).join('|');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(target, 'gy001_s01');
      target.dispatchEvent(new Event('input', { bubbles: true }));
      return 'ok:' + target.placeholder;
    })()`)
    log.push('account input: ' + acc)
    check(typeof acc === 'string' && acc.indexOf('ok') === 0, '账号框提示语随身份变为「学号」', acc)

    // ── ⑤b 输入密码（2026-10-20 新增：答卷端改成「账号 + 密码」）
    //     测试名单的初始密码统一 123456（sql/test_data_exam.sql 明文写入）。
    //     后端是懒加密：第一次登录成功时把明文升级成 BCrypt 写回，
    //     所以这条用例对「库里还是明文」和「已被升级成密文」两种状态都成立。
    const pwd = await evalJs(`(function(){
      var inputs = document.querySelectorAll('input');
      var target = null;
      for (var i=0;i<inputs.length;i++){
        if (inputs[i].placeholder && inputs[i].placeholder.indexOf('密码') >= 0) { target = inputs[i]; break }
      }
      if (!target) return 'no password input, placeholders=' + Array.prototype.map.call(inputs, function(x){return x.placeholder}).join('|');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(target, '123456');
      target.dispatchEvent(new Event('input', { bubbles: true }));
      return 'ok:' + target.placeholder;
    })()`)
    log.push('password input: ' + pwd)
    check(typeof pwd === 'string' && pwd.indexOf('ok') === 0, '密码框已填入初始密码 123456', pwd)
    await shot('2.2-exam-login-filled.png')

    // ── ⑥ 提交，看是否进首页并显示问卷名
    await evalJs(`document.querySelector('.submit').click()`)
    await sleep(3000)

    const home = await evalJs(`(function(){
      return {
        url: location.pathname,
        body: document.body.innerText.replace(/\\s+/g,' ').slice(0, 500)
      }
    })()`)
    log.push('home=' + JSON.stringify(home))
    check(home && home.url !== '/login', '登录成功并离开登录页', JSON.stringify(home && home.url))
    check(home && home.body.indexOf('初中体育与心理问卷') >= 0, '首页显示所选问卷名（test22）', home && home.body.slice(0, 300))
    await shot('2.2-exam-home.png')

    // ── ⑦ 刷新页面，验证 /exam/me 能把身份和问卷名一起补回来
    await send('Page.navigate', { url: BASE + '/' })
    await sleep(3000)
    const afterReload = await evalJs(`document.body.innerText.replace(/\\s+/g,' ').slice(0, 400)`)
    log.push('afterReload=' + afterReload)
    check(afterReload && afterReload.indexOf('初中体育与心理问卷') >= 0, '刷新后 quizName 仍在（会话恢复正常）', afterReload && afterReload.slice(0, 200))

    // ── ⑧ 安全边界：选小学问卷却用初中账号（gy001_s01），必须被后端拒绝并留在登录页。
    //     注意后端判的是「账号自己的角色」而不是页面上选了哪个身份 ——
    //     改请求体的 questionnaireId 绕不过去，这道闸在服务端。
    await evalJs('localStorage.clear()')
    await send('Page.navigate', { url: BASE + '/login' })
    await sleep(2500)
    await evalJs(`document.querySelectorAll('.el-select .el-input__inner')[0].click()`)
    await sleep(600)
    await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      var items = vis.querySelectorAll('.el-select-dropdown__item');
      for (var j=0;j<items.length;j++){ if (items[j].textContent.trim() === '小学学生') { items[j].click(); return 1 } }
    })()`)
    await sleep(700)
    await evalJs(`document.querySelectorAll('.el-select .el-input__inner')[1].click()`)
    await sleep(600)
    await evalJs(`(function(){
      var dds = document.querySelectorAll('.el-select-dropdown');
      var vis = null;
      for (var i=0;i<dds.length;i++){ if (getComputedStyle(dds[i]).display !== 'none') { vis = dds[i]; break } }
      var items = vis.querySelectorAll('.el-select-dropdown__item');
      if (items.length) items[0].click();
    })()`)
    await sleep(600)
    await evalJs(`(function(){
      var inputs = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      for (var i=0;i<inputs.length;i++){
        if (inputs[i].placeholder && inputs[i].placeholder.indexOf('学号') >= 0) {
          setter.call(inputs[i], 'gy001_s01');
          inputs[i].dispatchEvent(new Event('input', { bubbles: true }));
          return 1;
        }
      }
    })()`)
    // 密码也要填：这里要验证的是「身份不符」被拒，
    // 如果密码空着，后端会先按「账号或密码错误」拒掉，测的就不是这回事了。
    await evalJs(`(function(){
      var inputs = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      for (var i=0;i<inputs.length;i++){
        if (inputs[i].placeholder && inputs[i].placeholder.indexOf('密码') >= 0) {
          setter.call(inputs[i], '123456');
          inputs[i].dispatchEvent(new Event('input', { bubbles: true }));
          return 1;
        }
      }
    })()`)
    await sleep(400)
    await evalJs(`document.querySelector('.submit').click()`)
    await sleep(2500)
    const rejected = await evalJs(`(function(){
      return { url: location.pathname, body: document.body.innerText.replace(/\\s+/g,' ').slice(0, 400) }
    })()`)
    log.push('crossStage=' + JSON.stringify(rejected))
    check(rejected && rejected.url === '/login', '跨学段登录被拒，仍停在登录页', JSON.stringify(rejected && rejected.url))
    // 提示文案是「你的身份不能填写这套问卷，请重新选择」，旧断言里的「不符」已经不存在了
    check(rejected && rejected.body.indexOf('不能填写') >= 0, '给出了「身份不能填写这套问卷」的明确提示', rejected && rejected.body.slice(-120))
    await shot('2.2-exam-login-rejected.png')
  } catch (e) {
    bad.push('ERROR ' + (e && e.stack || e))
  } finally {
    if (proc && proc.pid) {
      try { execSync('taskkill /PID ' + proc.pid + ' /T /F', { stdio: 'ignore' }) } catch (e) {}
    }
    const summary = [
      '=== RESULT: ' + ok.length + ' passed, ' + bad.length + ' failed ===',
      ...ok, ...bad, '', '--- LOG ---', ...log
    ].join('\n')
    fs.writeFileSync('D:\\Question\\.workbuddy\\exam-login-e2e.log', summary, 'utf8')
    process.exit(0)
  }
})()
