const INTENT_KEY_PREFIX = 'exam_submission_intent_'
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/
const memoryIntents = {}

function intentKey (userId, questionnaireId) {
  return INTENT_KEY_PREFIX + String(userId || 'unknown') + '_' + String(questionnaireId || 'unknown')
}

// 存答案指纹而不是答案原文，避免在 localStorage 留一份敏感的答题内容。
function payloadSignature (payload) {
  const text = JSON.stringify(payload)
  let first = 0x811c9dc5
  let second = 0x9e3779b9
  for (let i = 0; i < text.length; i++) {
    const code = text.charCodeAt(i)
    first = ((first ^ code) * 16777619) >>> 0
    second = ((second ^ code) * 2246822519) >>> 0
  }
  return first.toString(16) + ':' + second.toString(16) + ':' + text.length
}

function randomBytes (length) {
  const bytes = new Array(length)
  const cryptoObj = window.crypto || window.msCrypto
  if (cryptoObj && cryptoObj.getRandomValues) {
    const values = new Uint8Array(length)
    cryptoObj.getRandomValues(values)
    for (let i = 0; i < length; i++) bytes[i] = values[i]
    return bytes
  }
  for (let i = 0; i < length; i++) bytes[i] = Math.floor(Math.random() * 256)
  return bytes
}

function hex (value) {
  return (value + 0x100).toString(16).slice(1)
}

/** 生成 UUID v4；旧浏览器没有 Web Crypto 时退化到 Math.random，格式保持合法。 */
export function createSubmissionId () {
  const bytes = randomBytes(16)
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  return [
    hex(bytes[0]) + hex(bytes[1]) + hex(bytes[2]) + hex(bytes[3]),
    hex(bytes[4]) + hex(bytes[5]),
    hex(bytes[6]) + hex(bytes[7]),
    hex(bytes[8]) + hex(bytes[9]),
    hex(bytes[10]) + hex(bytes[11]) + hex(bytes[12]) + hex(bytes[13]) + hex(bytes[14]) + hex(bytes[15])
  ].join('-')
}

function readIntent (key) {
  try {
    const raw = window.localStorage.getItem(key)
    if (raw) return JSON.parse(raw)
  } catch (e) {
    // localStorage 不可用时退回当前页面内存
  }
  return memoryIntents[key] || null
}

function writeIntent (key, intent) {
  memoryIntents[key] = intent
  try {
    window.localStorage.setItem(key, JSON.stringify(intent))
  } catch (e) {
    // 草稿/幂等增强不能阻断交卷，当前页面内仍复用内存中的 ID
  }
}

/**
 * 同一用户、同一问卷、同一份答案在超时或刷新后复用 submissionId。
 * 答案一旦变化就生成新 ID；用户主动再次提交时由调用方 clear 后再创建。
 */
export function getOrCreateSubmissionId (userId, questionnaireId, payload) {
  const key = intentKey(userId, questionnaireId)
  const signature = payloadSignature(payload)
  const existing = readIntent(key)
  if (existing && UUID_PATTERN.test(existing.submissionId) && existing.signature === signature) {
    return existing.submissionId
  }
  const intent = { submissionId: createSubmissionId(), signature }
  writeIntent(key, intent)
  return intent.submissionId
}

export function clearSubmissionIntent (userId, questionnaireId) {
  const key = intentKey(userId, questionnaireId)
  delete memoryIntents[key]
  try {
    window.localStorage.removeItem(key)
  } catch (e) {
    // 清理失败不影响已成功落库；下次成功提交仍会重新生成
  }
}

export const SUBMISSION_INTENT_KEY_PREFIX = INTENT_KEY_PREFIX
