#!/usr/bin/env node

/**
 * 管理员压测 token 生成器。
 *
 * 流程：读取账号 CSV -> 登录 -> 校验首登改密状态 -> 读取可用问卷 -> 写入 token CSV。
 * 只使用 Node.js 内置模块和 fetch，不需要额外 npm 依赖。
 */
import { appendFile, chmod, mkdir, readFile, rename, writeFile } from 'node:fs/promises'
import path from 'node:path'
import process from 'node:process'
import { fileURLToPath, pathToFileURL } from 'node:url'

export const TOKEN_HEADER = [
  'username', 'token', 'questionnaireId', 'userId', 'orgId',
  'roleKey', 'generatedAt', 'expiresAt'
]
export const FAILURE_HEADER = ['username', 'stage', 'reason', 'at']
const RETRY_DELAYS_MS = [2000, 5000, 10000]
const PROJECT_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')

const DEFAULTS = {
  baseUrl: 'https://exam.dbzy.net/survey-api',
  accounts: path.join(PROJECT_ROOT, 'loadtest/generated/admin-accounts.csv'),
  output: path.join(PROJECT_ROOT, 'loadtest/generated/admin-tokens.csv'),
  qps: 1,
  concurrency: 1,
  timeoutMs: 30000,
  resume: false
}

class CliError extends Error {}

class RetryableRequestError extends Error {
  constructor(message, options = {}) {
    super(message)
    this.name = 'RetryableRequestError'
    this.retryAfterMs = options.retryAfterMs
  }
}

class FatalRequestError extends Error {
  constructor(message, stage) {
    super(message)
    this.name = 'FatalRequestError'
    this.stage = stage
  }
}

class RateLimiter {
  constructor(qps) {
    this.intervalMs = 1000 / qps
    this.nextAt = 0
    this.tail = Promise.resolve()
  }

  async wait() {
    const previous = this.tail
    let release
    this.tail = new Promise(resolve => { release = resolve })
    await previous
    const waitMs = Math.max(0, this.nextAt - Date.now())
    if (waitMs > 0) await sleep(waitMs)
    this.nextAt = Math.max(Date.now(), this.nextAt) + this.intervalMs
    release()
  }
}

function sleep(ms) {
  return new Promise(resolve => setTimeout(resolve, ms))
}

function csvEscape(value) {
  const text = value === null || value === undefined ? '' : String(value)
  return /[",\r\n]/.test(text) ? '"' + text.replaceAll('"', '""') + '"' : text
}

function csvLine(values) {
  return values.map(csvEscape).join(',') + '\n'
}

/** 小型 RFC 4180 CSV 解析器，覆盖账号密码中的逗号、引号和换行。 */
export function parseCsv(text) {
  const source = text.replace(/^\uFEFF/, '')
  const rows = []
  let row = []
  let field = ''
  let quoted = false

  for (let index = 0; index < source.length; index += 1) {
    const char = source[index]
    if (quoted) {
      if (char === '"') {
        if (source[index + 1] === '"') {
          field += '"'
          index += 1
        } else {
          quoted = false
        }
      } else {
        field += char
      }
      continue
    }

    if (char === '"' && field === '') {
      quoted = true
    } else if (char === ',') {
      row.push(field)
      field = ''
    } else if (char === '\n') {
      row.push(field)
      rows.push(row)
      row = []
      field = ''
    } else if (char === '\r') {
      if (source[index + 1] === '\n') continue
      row.push(field)
      rows.push(row)
      row = []
      field = ''
    } else {
      field += char
    }
  }

  if (quoted) throw new CliError('账号 CSV 存在未闭合的双引号')
  if (field !== '' || row.length > 0) {
    row.push(field)
    rows.push(row)
  }
  return rows.filter(cells => cells.some(cell => cell.trim() !== ''))
}

export function parseAccounts(text) {
  const rows = parseCsv(text)
  if (rows.length === 0) throw new CliError('账号 CSV 为空')
  const headers = rows[0].map(header => header.trim().toLowerCase())
  const usernameIndex = headers.indexOf('username')
  const passwordIndex = headers.indexOf('password')
  if (usernameIndex < 0 || passwordIndex < 0) {
    throw new CliError('账号 CSV 必须包含 username,password 表头')
  }

  const accounts = []
  const seen = new Set()
  for (let index = 1; index < rows.length; index += 1) {
    const cells = rows[index]
    const username = (cells[usernameIndex] || '').trim()
    const password = cells[passwordIndex] || ''
    if (!username) throw new CliError(`账号 CSV 第 ${index + 1} 行 username 为空`)
    if (!password) throw new CliError(`账号 CSV 第 ${index + 1} 行 password 为空`)
    const normalized = username.toLowerCase()
    if (seen.has(normalized)) throw new CliError(`账号 CSV 存在重复 username: ${username}`)
    seen.add(normalized)
    accounts.push({ username, password })
  }
  if (accounts.length === 0) throw new CliError('账号 CSV 没有有效账号')
  return accounts
}

function readOptionValue(argv, index, raw) {
  if (raw.includes('=')) return { value: raw.slice(raw.indexOf('=') + 1), nextIndex: index }
  if (index + 1 >= argv.length) throw new CliError(`参数 ${raw} 缺少值`)
  return { value: argv[index + 1], nextIndex: index + 1 }
}

export function parseArgs(argv) {
  const result = { ...DEFAULTS }
  for (let index = 0; index < argv.length; index += 1) {
    const raw = argv[index]
    if (raw === '--help' || raw === '-h') {
      result.help = true
      continue
    }
    if (raw === '--resume') {
      result.resume = true
      continue
    }

    const option = raw.split('=', 1)[0]
    if (!['--base-url', '--accounts', '--output', '--failures', '--qps',
      '--concurrency', '--timeout-ms', '--questionnaire-id', '--limit'].includes(option)) {
      throw new CliError(`未知参数: ${raw}`)
    }
    const parsed = readOptionValue(argv, index, raw)
    index = parsed.nextIndex
    const value = parsed.value

    if (option === '--base-url') result.baseUrl = value
    else if (option === '--accounts') result.accounts = value
    else if (option === '--output') result.output = value
    else if (option === '--failures') result.failures = value
    else if (option === '--qps') result.qps = positiveNumber(value, '--qps')
    else if (option === '--concurrency') result.concurrency = positiveInteger(value, '--concurrency')
    else if (option === '--timeout-ms') result.timeoutMs = positiveInteger(value, '--timeout-ms')
    else if (option === '--questionnaire-id') result.questionnaireId = positiveInteger(value, '--questionnaire-id')
    else if (option === '--limit') result.limit = positiveInteger(value, '--limit')
  }

  result.baseUrl = normalizeBaseUrl(result.baseUrl)
  result.failures = result.failures || path.join(path.dirname(result.output), 'admin-token-failures.csv')
  if (path.resolve(result.accounts) === path.resolve(result.output)) {
    throw new CliError('--accounts 和 --output 不能是同一个文件')
  }
  return result
}

function positiveNumber(value, option) {
  const parsed = Number(value)
  if (!Number.isFinite(parsed) || parsed <= 0) throw new CliError(`${option} 必须是正数`)
  return parsed
}

function positiveInteger(value, option) {
  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed <= 0) throw new CliError(`${option} 必须是正整数`)
  return parsed
}

function normalizeBaseUrl(value) {
  let url
  try {
    url = new URL(value)
  } catch {
    throw new CliError(`--base-url 不是合法 URL: ${value}`)
  }
  if (!['http:', 'https:'].includes(url.protocol)) {
    throw new CliError('--base-url 只支持 http/https')
  }
  return url.toString().replace(/\/$/, '')
}

function usage() {
  return `用法:
  node loadtest/scripts/generate-admin-tokens.mjs [选项]

选项:
  --base-url <url>           API 地址，默认 ${DEFAULTS.baseUrl}
  --accounts <file>          账号 CSV，默认 ${DEFAULTS.accounts}
  --output <file>            token CSV，默认 ${DEFAULTS.output}
  --failures <file>          失败明细，默认与 output 同目录/admin-token-failures.csv
  --qps <number>             登录请求速率，默认 ${DEFAULTS.qps}
  --concurrency <number>     并发 worker 数，默认 ${DEFAULTS.concurrency}
  --timeout-ms <number>      单请求超时，默认 ${DEFAULTS.timeoutMs}
  --questionnaire-id <id>    强制所有账号使用指定问卷，并校验可见性
  --limit <number>           只处理前 N 个账号，适合 smoke test
  --resume                   复用 output 中仍未过期的 token，并继续生成
  -h, --help                 显示帮助

账号 CSV:
  username,password
  admin001,password001

注意:
  token 和账号文件属于敏感数据，请只放在 loadtest/generated/ 下。
`
}

function decodeJwtExpiry(token) {
  try {
    const payload = JSON.parse(Buffer.from(token.split('.')[1], 'base64url').toString('utf8'))
    return Number.isInteger(payload.exp) ? new Date(payload.exp * 1000) : null
  } catch {
    return null
  }
}

function retryAfterFrom(response) {
  const header = response.headers.get('retry-after')
  if (!header) return null
  const seconds = Number(header)
  return Number.isFinite(seconds) ? Math.max(0, seconds * 1000) : null
}

async function requestJson(url, options, timeoutMs, stage) {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  try {
    let response
    try {
      response = await fetch(url, { ...options, signal: controller.signal })
    } catch (error) {
      if (error.name === 'AbortError') throw new RetryableRequestError(`${stage} 请求超时`)
      throw new RetryableRequestError(`${stage} 网络错误: ${error.message}`)
    }

    const text = await response.text()
    let body = null
    if (text) {
      try {
        body = JSON.parse(text)
      } catch {
        throw new RetryableRequestError(`${stage} 返回了非 JSON 响应（HTTP ${response.status}）`)
      }
    }

    const businessCode = body && Number.isInteger(body.code) ? body.code : null
    const retryable = response.status === 429 || response.status >= 500
      || businessCode === 429 || businessCode === 500 || businessCode === 503
    const message = (body && body.message) || `HTTP ${response.status}`
    if (!response.ok) {
      const ErrorType = retryable ? RetryableRequestError : FatalRequestError
      throw new ErrorType(`${stage} 失败: ${message}`, retryable ? { retryAfterMs: retryAfterFrom(response) } : stage)
    }
    if (businessCode === null) {
      throw new FatalRequestError(`${stage} 响应缺少业务 code`, stage)
    }
    if (businessCode !== 0) {
      const ErrorType = retryable ? RetryableRequestError : FatalRequestError
      throw new ErrorType(`${stage} 失败[${businessCode}]: ${message}`,
        retryable ? { retryAfterMs: retryAfterFrom(response) } : stage)
    }
    return body
  } finally {
    clearTimeout(timer)
  }
}

async function withRetry(operation, context) {
  let lastError
  for (let attempt = 0; attempt <= RETRY_DELAYS_MS.length; attempt += 1) {
    try {
      return await operation()
    } catch (error) {
      lastError = error
      if (!(error instanceof RetryableRequestError) || attempt === RETRY_DELAYS_MS.length) break
      const delayMs = error.retryAfterMs ?? RETRY_DELAYS_MS[attempt]
      console.warn(`[重试] ${context} 第 ${attempt + 1} 次失败，${delayMs}ms 后重试: ${error.message}`)
      await sleep(delayMs)
    }
  }
  throw lastError
}

async function login(config, account, limiter) {
  return withRetry(async () => {
    await limiter.wait()
    const body = await requestJson(
      `${config.baseUrl}/auth/login`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json;charset=UTF-8', Accept: 'application/json' },
        body: JSON.stringify({ username: account.username, password: account.password })
      },
      config.timeoutMs,
      '登录'
    )
    const data = body.data
    if (!data || !data.token) throw new FatalRequestError('登录成功响应缺少 data.token', 'LOGIN')
    if (data.mustChangePassword === true) {
      throw new FatalRequestError('账号仍处于首次登录强制改密状态', 'LOGIN')
    }
    return data
  }, `login:${account.username}`)
}

async function questionnaires(config, token) {
  return withRetry(async () => {
    const body = await requestJson(
      `${config.baseUrl}/org/questionnaires`,
      { method: 'GET', headers: { Authorization: `Bearer ${token}`, Accept: 'application/json' } },
      config.timeoutMs,
      '读取问卷'
    )
    if (!Array.isArray(body.data)) {
      throw new FatalRequestError('问卷列表响应 data 不是数组', 'QUESTIONNAIRES')
    }
    return body.data
  }, 'questionnaires')
}

function chooseQuestionnaire(items, forcedId, username) {
  const active = items.filter(item => item && Number(item.status) === 1)
  if (forcedId !== undefined) {
    const selected = active.find(item => Number(item.id) === forcedId)
    if (!selected) {
      throw new FatalRequestError(`指定问卷 ${forcedId} 不在账号可见范围内`, 'QUESTIONNAIRES')
    }
    return selected
  }
  if (active.length === 0) {
    throw new FatalRequestError('账号没有可用的已发布问卷', 'QUESTIONNAIRES')
  }
  return active[0]
}

async function appendCsv(file, values) {
  await appendFile(file, csvLine(values), { encoding: 'utf8', mode: 0o600 })
  await chmod(file, 0o600)
}

async function ensureCsvFile(file, header, truncate) {
  if (truncate) {
    await writeFile(file, csvLine(header), { encoding: 'utf8', mode: 0o600 })
  } else {
    try {
      await readFile(file, 'utf8')
    } catch (error) {
      if (error.code !== 'ENOENT') throw error
      await writeFile(file, csvLine(header), { encoding: 'utf8', mode: 0o600 })
    }
  }
  await chmod(file, 0o600)
}

export async function loadExistingTokens(file) {
  let text
  try {
    text = await readFile(file, 'utf8')
  } catch (error) {
    if (error.code === 'ENOENT') return new Map()
    throw error
  }
  const rows = parseCsv(text)
  if (rows.length === 0) return new Map()
  const headers = rows[0].map(header => header.trim())
  const missing = TOKEN_HEADER.filter(header => !headers.includes(header))
  if (missing.length > 0) throw new CliError(`已有 token CSV 缺少字段: ${missing.join(',')}`)
  const indexOf = header => headers.indexOf(header)
  const result = new Map()
  for (const row of rows.slice(1)) {
    const record = Object.fromEntries(TOKEN_HEADER.map(header => [header, row[indexOf(header)] || '']))
    if (record.username) result.set(record.username.toLowerCase(), record)
  }
  return result
}

function isReusable(record, forcedQuestionnaireId) {
  if (!record.token || !record.expiresAt) return false
  const expiresAt = Date.parse(record.expiresAt)
  if (!Number.isFinite(expiresAt) || expiresAt <= Date.now() + 60_000) return false
  if (forcedQuestionnaireId !== undefined
      && Number(record.questionnaireId) !== forcedQuestionnaireId) return false
  return true
}

async function rewriteTokens(file, records) {
  const temp = `${file}.tmp`
  const header = csvLine(TOKEN_HEADER)
  const body = [...records.values()].map(record => csvLine(TOKEN_HEADER.map(key => record[key]))).join('')
  await writeFile(temp, header + body, { encoding: 'utf8', mode: 0o600 })
  await chmod(temp, 0o600)
  await rename(temp, file)
}

async function main() {
  const config = parseArgs(process.argv.slice(2))
  if (config.help) {
    process.stdout.write(usage())
    return 0
  }

  await mkdir(path.dirname(config.output), { recursive: true, mode: 0o700 })
  await mkdir(path.dirname(config.failures), { recursive: true, mode: 0o700 })

  const accounts = parseAccounts(await readFile(config.accounts, 'utf8'))
  const selected = config.limit ? accounts.slice(0, config.limit) : accounts
  const existing = config.resume ? await loadExistingTokens(config.output) : new Map()
  const results = new Map(existing)
  const limiter = new RateLimiter(config.qps)
  await ensureCsvFile(config.output, TOKEN_HEADER, !config.resume)
  await ensureCsvFile(config.failures, FAILURE_HEADER, !config.resume)

  let nextIndex = 0
  let successful = 0
  let skipped = 0
  let failed = 0
  const startedAt = Date.now()

  const recordFailure = async (username, stage, reason) => {
    failed += 1
    await appendCsv(config.failures, [username, stage, reason.replaceAll('\n', ' '), new Date().toISOString()])
    console.error(`[失败] ${username} (${stage}): ${reason}`)
  }

  const worker = async () => {
    while (true) {
      const index = nextIndex
      nextIndex += 1
      if (index >= selected.length) return
      const account = selected[index]
      const key = account.username.toLowerCase()

      const previous = results.get(key)
      if (config.resume && previous && isReusable(previous, config.questionnaireId)) {
        skipped += 1
        continue
      }

      let failureStage = 'LOGIN'
      try {
        const loginData = await login(config, account, limiter)
        failureStage = 'QUESTIONNAIRES'
        const items = await questionnaires(config, loginData.token)
        const questionnaire = chooseQuestionnaire(items, config.questionnaireId, account.username)
        const expiresAt = decodeJwtExpiry(loginData.token)
        const record = {
          username: account.username,
          token: loginData.token,
          questionnaireId: String(questionnaire.id),
          userId: loginData.userId ?? '',
          orgId: loginData.orgId ?? '',
          roleKey: loginData.roleKey ?? '',
          generatedAt: new Date().toISOString(),
          expiresAt: expiresAt ? expiresAt.toISOString() : ''
        }
        results.set(key, record)
        await appendCsv(config.output, TOKEN_HEADER.map(field => record[field]))
        successful += 1
      } catch (error) {
        await recordFailure(account.username, failureStage, error.message)
      }

      const processed = successful + skipped + failed
      if (processed % 50 === 0 || processed === selected.length) {
        const elapsedSeconds = Math.max(0.001, (Date.now() - startedAt) / 1000)
        console.log(`[进度] ${processed}/${selected.length}，成功 ${successful}，复用 ${skipped}，失败 ${failed}，${(processed / elapsedSeconds).toFixed(1)} 账号/秒`)
      }
    }
  }

  await Promise.all(Array.from({ length: Math.min(config.concurrency, selected.length) }, worker))
  await rewriteTokens(config.output, results)

  const elapsedSeconds = ((Date.now() - startedAt) / 1000).toFixed(1)
  console.log(`[完成] 账号 ${selected.length}，成功 ${successful}，复用 ${skipped}，失败 ${failed}，耗时 ${elapsedSeconds}s`)
  console.log(`[输出] ${config.output}`)
  console.log(`[失败] ${config.failures}`)
  return failed === 0 ? 0 : 1
}

const entryUrl = process.argv[1] ? pathToFileURL(process.argv[1]).href : ''
if (import.meta.url === entryUrl) {
  main()
    .then(code => { process.exitCode = code })
    .catch(error => {
      console.error(`[错误] ${error.message}`)
      if (process.env.DEBUG) console.error(error.stack)
      process.exitCode = 1
    })
}
