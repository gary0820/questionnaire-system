#!/usr/bin/env node
/**
 * 双构建后的硬校验：legacy JS 必须真的是 ES5（与 exam-web 同一套校验）。
 *
 * 只看到文件名带 legacy 或 index.html 带 nomodule 不够。历史上 Vue CLI 的 JS
 * include 配置错误曾让 src 普通 .js 绕过 Babel，产物仍叫 legacy，却保留 const
 * 和箭头函数，IE10 会在解析阶段直接白屏。
 */
const fs = require('fs')
const path = require('path')
const acorn = require('acorn')

const ROOT = path.resolve(__dirname, '..')
const DIST = path.join(ROOT, 'dist')
const JS_DIR = path.join(DIST, 'js')

if (!fs.existsSync(JS_DIR)) {
  console.error('❌ 未找到 dist/js，legacy 产物校验无法执行')
  process.exit(1)
}

const legacyFiles = fs.readdirSync(JS_DIR).filter(name => /legacy\..*\.js$/.test(name))
if (legacyFiles.length < 2) {
  console.error('❌ 未生成完整的 app-legacy / chunk-vendors-legacy 产物')
  process.exit(1)
}

let failed = false
legacyFiles.forEach(name => {
  const file = path.join(JS_DIR, name)
  try {
    acorn.parse(fs.readFileSync(file, 'utf8'), { ecmaVersion: 5, allowHashBang: true })
    console.log('✅ ES5 ' + name)
  } catch (error) {
    failed = true
    console.error('❌ ' + name + ' 不是 ES5：' + error.message)
  }
})

const indexHtml = fs.readFileSync(path.join(DIST, 'index.html'), 'utf8')
if (!/nomodule/.test(indexHtml) || !/app-legacy\..*\.js/.test(indexHtml) || !/__adminBootReady/.test(indexHtml)) {
  failed = true
  console.error('❌ index.html 缺少 nomodule legacy 入口或启动失败兜底')
}

const cssDir = path.join(DIST, 'css')
const appCss = fs.readdirSync(cssDir)
  .filter(name => /^app\..*\.css$/.test(name))
  .map(name => fs.readFileSync(path.join(cssDir, name), 'utf8'))
  .join('\n')
if (!/-ms-flexbox/.test(appCss)) {
  failed = true
  console.error('❌ 业务 CSS 缺少 -ms-flexbox 前缀，IE10 flex 布局不会生效')
}

if (failed) process.exit(1)
console.log('✅ 双构建产物校验通过：legacy 为 ES5，nomodule 与 IE10 CSS 前缀齐全')
