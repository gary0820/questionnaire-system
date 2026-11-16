// 正常业务提示由服务端明确标记；仍对常见异常和错误码做一次防御性过滤。
const TECHNICAL_MESSAGES = [
  /\b(?:request failed|network error|failed to fetch|timeout|timed out|connection refused|connection reset|bad gateway|gateway timeout|service unavailable|internal server error|http(?:\/\d(?:\.\d)?)?|status(?:\s+code)?|axios|xhr|jdbc|sqlstate|sql|mybatis|datasource|caused by|stack trace|exception|econn\w*|etimedout)\b/i,
  /\b(?:java|javax|jakarta|org\.springframework)\.[\w.$]+|\b[a-z][\w.$]*(?:exception|error)\b/i,
  /\b(?:duplicate entry|for key|unknown column|doesn'?t exist|syntax error|constraint|data too long|out of range|lock wait|deadlock|cannot invoke|cannot read|is not a function|is not defined|unexpected token|in json at position)\b/i,
  /\b(?:redis|mysql|postgres(?:ql)?|mongodb|kafka)\s*(?:服务)?(?:暂不可用|不可用|连接失败|连接异常|连接中断|连接超时|断开|拒绝|超时|宕机|异常|错误|exception|error|failed|refused|unavailable|connection)/i,
  /\berror\s*[:：]/i,
  /(?:状态码|状态代码|错误码|错误代码|错误编号|错误编码|异常码|异常编号|业务码|业务编码|响应码|返回码|\b(?:error|status|response)[ _-]*code\b|\bcode\b)[\s:：=()（）【】\[\]{}\-]*[a-z]*(?:[-_][a-z]+)*[-_]?\d+|\b[a-z]{0,6}[-_]?\d+\s*(?:状态码|状态代码|错误码|错误代码|错误编号|错误编码|异常码|异常编号|业务码|业务编码|响应码|返回码)/i,
  /\b[45]\d\d\s*(?:bad|gateway|error|unavailable|timeout)\b|[45]\d\d\s*(?:错误|异常|状态码|响应|网关)|(?:(?:服务器|服务|接口|网关|后端|系统|远端)\s*返回|状态|错误|失败|异常)\s*[:：=()（）【】\[\]\-]?\s*[45]\d\d\b/i,
  /<\/?[a-z!][^>]*>/i
]

// 渐进升级时只兼容审阅过的旧服务提示，其他未标记的内容使用通用文案。
const LEGACY_BUSINESS_MESSAGE = /^(?:密码错误|账号或密码错误|登录名或密码错误|未登录|未登录，请重新登录|登录已过期，请重新登录|该账号已停用，请联系学校|下载未授权|导出任务不存在|导出任务已过期|请求过于频繁|账号已存在：[a-z0-9_.@-]{1,255})$/i

// 这些固定业务模板的后半段是账号、角色编码或题目内容，不能按技术关键字过滤。
const BUSINESS_DETAIL_TEMPLATES = [
  /^账号已存在：[^\r\n\u0000-\u001f\u007f]{1,255}$/,
  /^角色编码已存在：[a-z][a-z_]{0,31}$/,
  /^角色码不存在或已停用：[a-z][a-z_]{0,31}$/,
  /^必答题未完成：[^\r\n\u0000-\u001f\u007f]{1,600}$/
]

export function safeUserMessage (message, fallback = '操作未完成，请稍后重试') {
  if (typeof message !== 'string') return fallback
  const text = message.trim()
  if (BUSINESS_DETAIL_TEMPLATES.some(pattern => pattern.test(text))) return text
  if (!text || text.length > 600 || /[\r\n]/.test(text) || !/[\u3400-\u9fff]/.test(text) || TECHNICAL_MESSAGES.some(pattern => pattern.test(text))) {
    return fallback
  }
  return text
}

export function resultErrorMessage (result, fallback = '请求未能完成，请稍后重试') {
  if (!result || typeof result.message !== 'string') return fallback
  if (result.messageSafe !== true && !LEGACY_BUSINESS_MESSAGE.test(result.message.trim())) return fallback
  return safeUserMessage(result.message, fallback)
}

export function displayErrorMessage (error, fallback = '操作未完成，请稍后重试') {
  return safeUserMessage(error && error.message, fallback)
}

export function httpErrorMessage (error) {
  const response = error && error.response
  const status = response && Number(response.status)
  const config = error && error.config
  if (status === 401) {
    const fallback = config && config.authProbe
      ? '登录状态已失效，请重新登录'
      : config && config.skipAuthRedirect ? '身份验证失败，请检查账号和密码' : '登录已过期，请重新登录'
    return resultErrorMessage(response.data && Number(response.data.code) === 401 && response.data, fallback)
  }
  if (status === 408 || status === 504) return '请求超时，请稍后重试'
  if (status === 429) return '请求过于频繁，请稍后重试'
  if (status >= 500 && status < 600) return '服务暂时不可用，请稍后重试'
  if (status >= 400 && status < 500) {
    const fallback = status === 403 ? '没有权限执行此操作' : status === 404 ? '请求的内容不存在' : '请求未能完成，请检查后重试'
    const body = response.data
    return resultErrorMessage(body && typeof body === 'object' && body.code && body, fallback)
  }
  const code = error && error.code
  const message = error && typeof error.message === 'string' ? error.message : ''
  if (code === 'ETIMEDOUT' || /timeout|timed out/i.test(message)) return '请求超时，请稍后重试'
  if (code === 'ECONNABORTED' || code === 'ERR_CANCELED' || /abort/i.test(message)) return '请求已中断，请稍后重试'
  return '网络连接异常，请检查网络后重试'
}

// 保留响应、状态、错误码和原消息供诊断；页面只使用替换后的友好文案。
export function normalizeHttpError (error) {
  const message = httpErrorMessage(error)
  if (!error || typeof error !== 'object') return new Error(message)
  if (!Object.prototype.hasOwnProperty.call(error, 'diagnosticMessage')) error.diagnosticMessage = error.message
  error.message = message
  return error
}

export function retryAfterMs (headers) {
  const seconds = Number(headers && headers['retry-after'])
  return isFinite(seconds) && seconds > 0 ? seconds * 1000 : 0
}
