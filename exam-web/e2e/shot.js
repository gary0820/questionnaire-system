/**
 * 给阶段 2.1-B 的登录页 / 答题首页各截一张图，存到本脚本同级的 shots\ 目录。
 * 前提：exam-web serve 在 8090、后端 8190 已启动。
 */
const { spawn, execSync } = require('child_process')
const fs = require('fs')
const os = require('os')
const path = require('path')

const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe'
const PORT = 9233
const BASE = 'http://localhost:8090'
// 2026-10-20：原来指向 D:\Question\docs\screens（那个目录早已删除，跑一次就报 ENOENT），
// 改为脚本同级的 shots\ —— 跟着工程走，不依赖仓库外路径。已加进 .gitignore。
const OUTDIR = path.join(__dirname, 'shots')
const USER_DATA = path.join(os.tmpdir(), 'ab-shot-' + Date.now())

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
      return r.result && r.result.result ? r.result.result.value : undefined
    }
    const shot = async name => {
      const r = await send('Page.captureScreenshot', { format: 'png' })
      const p = path.join(OUTDIR, name)
      fs.writeFileSync(p, Buffer.from(r.result.data, 'base64'))
      log.push('saved ' + p + ' (' + fs.statSync(p).size + ' bytes)')
    }

    await send('Page.enable')
    await send('Runtime.enable')
    await send('Emulation.setDeviceMetricsOverride', { width: 1180, height: 800, deviceScaleFactor: 1, mobile: false })

    // ① 登录页
    await send('Page.navigate', { url: BASE + '/login' })
    await sleep(2500)
    await evalJs('localStorage.clear()')
    await shot('2.1B-exam-login.png')

    // ② 登录后首页
    await evalJs(`(function(){
      var ins = document.querySelectorAll('input');
      var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set;
      setter.call(ins[0], 'gy001_s01'); ins[0].dispatchEvent(new Event('input', { bubbles: true }));
      setter.call(ins[1], '张伟');     ins[1].dispatchEvent(new Event('input', { bubbles: true }));
      document.querySelector('.submit').click();
    })()`)
    await sleep(2600)
    await shot('2.1B-exam-home.png')

    ws.close()
  } catch (e) {
    log.push('ERROR ' + (e && e.message))
  } finally {
    if (proc && proc.pid) {
      try { execSync('taskkill /PID ' + proc.pid + ' /T /F', { stdio: 'ignore' }) } catch (e) {}
    }
    fs.writeFileSync('D:\\Question\\.workbuddy\\shot.log', log.join('\n'), 'utf8')
  }
})()
