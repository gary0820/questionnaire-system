#!/usr/bin/env node
/**
 * 管理端旧浏览器兼容审计（与 exam-web 同一套红线）。
 *
 * 管理端用户（学校管理员、区县管理员）同样在考点旧电脑上操作，
 * 构建通过不代表 IE10 / 旧 Chromium 能正常排版，因此把已知红线固化成检查：
 * 1. CSS 不允许 Grid、flex-wrap、flex gap；
 * 2. 源码不允许无法由当前 Babel 链路稳定降级的 ES2020+ API；
 * 3. 构建目标必须包含 IE10，入口必须有最低版本拦截与加载失败兜底。
 */
const fs = require('fs')
const path = require('path')

const ROOT = path.resolve(__dirname, '..')
const targets = []
const violations = []

function walk (dir) {
  if (!fs.existsSync(dir)) return
  fs.readdirSync(dir).forEach(name => {
    const file = path.join(dir, name)
    const stat = fs.statSync(file)
    if (stat.isDirectory()) {
      walk(file)
    } else if (/\.(vue|js)$/.test(name)) {
      targets.push(file)
    }
  })
}

function stripComments (source) {
  return source
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/(^|[^:])\/\/.*$/gm, '$1')
}

function add (file, message) {
  violations.push(path.relative(ROOT, file) + '：' + message)
}

walk(path.join(ROOT, 'src'))
walk(path.resolve(ROOT, '../web-shared/question'))

targets.forEach(file => {
  const source = fs.readFileSync(file, 'utf8')
  const stripped = stripComments(source)
  if (/display\s*:\s*(?:inline-)?grid/i.test(stripped) || /(^|[\s;{])(?:-ms-)?grid-[a-z-]+\s*:/im.test(stripped)) {
    add(file, '不能使用 CSS Grid（IE10 不识别标准 Grid）')
  }
  if (/(^|[\s;{])flex-wrap\s*:/im.test(stripped)) {
    add(file, '不能使用 flex-wrap（IE10 的 -ms-flexbox 是单行实现）')
  }
  if (/(^|[\s;{])(?:row-|column-)?gap\s*:/im.test(stripped)) {
    add(file, '不能使用 gap（IE 全系不支持 flex gap）')
  }
  if (/\?\.|\?\?/.test(stripped)) {
    add(file, '不能直接使用可选链或空值合并')
  }
  if (/\bObject\.(?:entries|fromEntries)\b|\bflatMap\b|\breplaceAll\b|\ballSettled\b|\bstructuredClone\b|\.at\s*\(/.test(stripped)) {
    add(file, '包含未纳入旧浏览器兼容基线的 ES2017+ API')
  }
})

const browserslistFile = path.join(ROOT, '.browserslistrc')
const browserslist = fs.existsSync(browserslistFile)
  ? fs.readFileSync(browserslistFile, 'utf8')
  : ''
if (!/ie\s*>=\s*10/i.test(browserslist)) {
  add(browserslistFile, '必须包含 ie >= 10 构建目标')
}

const htmlFile = path.join(ROOT, 'public', 'index.html')
const html = fs.existsSync(htmlFile) ? fs.readFileSync(htmlFile, 'utf8') : ''
if (!/documentMode/.test(html) || !/__adminBootReady/.test(html)) {
  add(htmlFile, '必须有 IE9 以下拦截和启动失败兜底')
}

if (violations.length) {
  console.error('❌ 管理端旧浏览器兼容审计未通过：')
  violations.forEach(item => console.error('   ' + item))
  process.exit(1)
}

console.log('✅ 管理端旧浏览器兼容审计通过（IE10 目标、无 Grid / flex-wrap / flex gap）')
