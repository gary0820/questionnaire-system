import groovy.json.JsonSlurper

int attempt = Integer.parseInt(vars.get('login_attempt') ?: '0') + 1
vars.put('login_attempt', String.valueOf(attempt))
def payload = null
try { payload = new JsonSlurper().parseText(SampleResult.getResponseDataAsString()) } catch (Exception ignored) { }
String httpCode = SampleResult.getResponseCode() ?: ''
String businessCode = payload instanceof Map && payload.code != null ? String.valueOf(payload.code) : ''
String token = payload instanceof Map && payload.data instanceof Map ? String.valueOf(payload.data.token ?: '') : ''
String userId = payload instanceof Map && payload.data instanceof Map ? String.valueOf(payload.data.userId ?: '') : ''
if (httpCode == '200' && businessCode == '0' && token && userId) {
    vars.put('token', token)
    vars.put('userId', userId)
    vars.put('login_ok', 'true')
    vars.put('login_retry', 'false')
} else {
    boolean rateLimited = httpCode == '429' || businessCode == '429'
    vars.put('login_retry', String.valueOf(rateLimited))
    def retryAfter = (SampleResult.getResponseHeaders() ?: '').readLines().find { it.toLowerCase(Locale.ROOT).startsWith('retry-after:') }
    String seconds = retryAfter == null ? '' : retryAfter.substring(retryAfter.indexOf(':') + 1).trim()
    vars.put('login_retry_after_ms', seconds.matches('[0-9]{1,6}') ? String.valueOf(Long.parseLong(seconds) * 1000L) : '0')
    AssertionResult.setFailure(true)
    AssertionResult.setFailureMessage('登录失败: HTTP=' + httpCode + ', 业务码=' + businessCode)
}
