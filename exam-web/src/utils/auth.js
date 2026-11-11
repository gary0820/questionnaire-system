// token 的唯一出入口。
// 全工程只有这个文件知道 key 叫什么、存在哪 ——
// 将来要换存储方式（比如改成 sessionStorage、或加密后存），只改这一个文件。

// 同域名不同路径共享 localStorage，答卷端与管理端必须使用独立 key。
// 不迁移旧 survey_token，避免把另一端的登录凭据当成当前端身份。
const TOKEN_KEY = 'survey_exam_token'

export function getToken () {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken (token) {
  if (token) {
    localStorage.setItem(TOKEN_KEY, token)
  }
}

export function removeToken () {
  localStorage.removeItem(TOKEN_KEY)
}

export function hasToken () {
  return !!getToken()
}
