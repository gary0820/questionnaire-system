// token 的唯一出入口。
// 全工程只有这个文件知道 key 叫什么、存在哪 ——
// 将来要换存储方式（比如改成 sessionStorage、或加密后存），只改这一个文件。

// ⚠️ 与 admin-web 用的是同一个 key 名。现在没问题：两个工程跑在不同端口
// （8090 / 8091），浏览器的 localStorage 按 origin 隔离，互不干扰。
// 但阶段 5 用 Nginx 把两端部署到【同一域名】的不同路径下时，localStorage 会变成共享的，
// 同一个浏览器里「管理员登录」和「学生登录」就会互相覆盖 —— 到那时必须给两端换成不同的 key。
const TOKEN_KEY = 'survey_token'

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
