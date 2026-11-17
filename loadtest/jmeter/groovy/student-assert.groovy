import groovy.json.JsonSlurper

try {
    String httpCode = SampleResult.getResponseCode() ?: ''
    if (httpCode != '200') throw new IllegalStateException('HTTP=' + httpCode)
    def payload
    try {
        payload = new JsonSlurper().parseText(SampleResult.getResponseDataAsString())
    } catch (Exception ignored) {
        throw new IllegalStateException('响应不是有效 JSON')
    }
    String businessCode = payload instanceof Map && payload.code != null ? String.valueOf(payload.code) : ''
    if (httpCode != '200' || businessCode != '0') {
        throw new IllegalStateException('HTTP=' + httpCode + ', 业务码=' + businessCode)
    }
    String expected = vars.get('questionnaireId')
    String label = SampleResult.getSampleLabel()
    if (label == 'GET /exam/my-questionnaires') {
        if (!(payload.data instanceof List) || !payload.data.any { String.valueOf(it.questionnaireId) == expected && String.valueOf(it.status) == '1' }) {
            throw new IllegalStateException('账号无权作答指定的已发布问卷')
        }
    } else if (label == 'POST /exam/questionnaire') {
        if (String.valueOf(payload.data) != expected) throw new IllegalStateException('选卷结果不匹配')
    } else if (label == 'GET /exam/me') {
        if (!(payload.data instanceof Map) || String.valueOf(payload.data.questionnaireId) != expected || String.valueOf(payload.data.userId) != vars.get('userId')) {
            throw new IllegalStateException('当前用户或选卷信息不匹配')
        }
    } else if (label == 'GET /question/paper') {
        if (!(payload.data instanceof Map) || !(payload.data.questionnaire instanceof Map) ||
                String.valueOf(payload.data.questionnaire.id) != expected ||
                !(payload.data.questions instanceof List) || payload.data.questions.isEmpty() || !(payload.data.rules instanceof List)) {
            throw new IllegalStateException('试卷 ID 或试卷结构不匹配')
        }
        if (vars.get('submit_enabled') == 'true') {
            Set<String> questionIds = payload.data.questions.collect { String.valueOf(it.id) } as Set<String>
            def answers = new JsonSlurper().parseText(vars.get('studentSubmitBody')).answers
            if (answers.any { !questionIds.contains(String.valueOf(it.questionId)) }) {
                throw new IllegalStateException('答案模板包含不属于该问卷的题目')
            }
        }
    }
} catch (Exception e) {
    AssertionResult.setFailure(true)
    AssertionResult.setFailureMessage('业务校验失败: ' + (e.message ?: '响应不是有效 JSON'))
    ctx.getThread().stop()
}
