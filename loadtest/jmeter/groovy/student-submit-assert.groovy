import groovy.json.JsonSlurper

int attempt = Integer.parseInt(vars.get('submit_attempt') ?: '0') + 1
vars.put('submit_attempt', String.valueOf(attempt))
def payload = null
try { payload = new JsonSlurper().parseText(SampleResult.getResponseDataAsString()) } catch (Exception ignored) { }
String httpCode = SampleResult.getResponseCode() ?: ''
String businessCode = payload instanceof Map && payload.code != null ? String.valueOf(payload.code) : ''
if (httpCode == '200' && businessCode == '0') {
    vars.put('submit_retry', 'false')
} else {
    // A timeout may already have reached the server; all attempts use the same body and submissionId.
    boolean networkFailure = !httpCode.matches('[0-9]{3}')
    boolean retryable = networkFailure || httpCode == '429' || httpCode.startsWith('5') || businessCode in ['429', '503']
    vars.put('submit_retry', String.valueOf(retryable))
    def retryAfter = (SampleResult.getResponseHeaders() ?: '').readLines().find { it.toLowerCase(Locale.ROOT).startsWith('retry-after:') }
    String seconds = retryAfter == null ? '' : retryAfter.substring(retryAfter.indexOf(':') + 1).trim()
    vars.put('submit_retry_after_ms', seconds.matches('[0-9]{1,6}') ? String.valueOf(Long.parseLong(seconds) * 1000L) : '0')
    AssertionResult.setFailure(true)
    AssertionResult.setFailureMessage('交卷未确认: HTTP=' + httpCode + ', 业务码=' + businessCode)
}
