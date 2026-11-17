import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.nio.charset.StandardCharsets
import java.util.UUID

// This sampler runs before any HTTP request. Never write credentials or answers to its result.
try {
    String username = (vars.get('username') ?: '').trim()
    String password = vars.get('password') ?: ''
    String questionnaireId = (vars.get('questionnaireId') ?: '').trim()
    if (!username || !password || !questionnaireId.matches('[1-9][0-9]*')) {
        throw new IllegalArgumentException('学生 CSV 必须包含非空账号、密码和正整数 questionnaireId')
    }
    if (new BigInteger(questionnaireId) > Integer.MAX_VALUE) {
        throw new IllegalArgumentException('questionnaireId 超出服务端整数范围')
    }
    String submitFlag = props.getProperty('submit_enabled', 'false').trim().toLowerCase(Locale.ROOT)
    if (!(submitFlag in ['true', 'false'])) {
        throw new IllegalArgumentException('submit_enabled 必须是 true 或 false')
    }
    for (String name : ['login_attempts', 'submit_attempts']) {
        String raw = props.getProperty(name, name == 'login_attempts' ? '10' : '1')
        if (!raw.matches('[1-9][0-9]*') || new BigInteger(raw) > 10) {
            throw new IllegalArgumentException(name + ' 必须为 1 至 10')
        }
    }
    for (String name : ['think_min_ms', 'think_range_ms']) {
        String raw = props.getProperty(name, '0')
        if (!raw.matches('[0-9]+') || new BigInteger(raw) > 86400000) {
            throw new IllegalArgumentException(name + ' 必须为 0 至 86400000 毫秒')
        }
    }

    vars.put('questionnaireId', questionnaireId)
    vars.put('studentLoginBody', JsonOutput.toJson([username: username, password: password]))
    vars.put('login_ok', 'false')
    vars.put('login_retry', 'true')
    vars.put('login_attempt', '0')
    vars.put('submit_retry', 'true')
    vars.put('submit_attempt', '0')
    vars.put('userId', '')
    vars.put('submissionId', '')
    vars.put('submit_enabled', submitFlag)

    if (submitFlag == 'true') {
        String root = props.getProperty('answers_dir',
                'C:/Users/lvxianheng/IdeaProjects/questionnaire-system/loadtest/generated/answers')
        File file = new File(root, questionnaireId + '.json')
        if (!file.isFile()) {
            throw new IllegalArgumentException('未找到该问卷的答案模板: ' + file.getAbsolutePath())
        }
        def document = new JsonSlurper().parseText(file.getText(StandardCharsets.UTF_8.name()).replaceFirst('^\uFEFF', ''))
        def answers = document instanceof Map ? document.answers : document
        if (!(answers instanceof List) || answers.isEmpty() || answers.size() > 2000) {
            throw new IllegalArgumentException('答案模板必须包含 1 至 2000 条 answers')
        }
        Set<String> ids = new HashSet<>()
        for (def answer : answers) {
            String id = String.valueOf(answer instanceof Map ? answer.questionId : '')
            if (!(answer instanceof Map) || !id.matches('[1-9][0-9]*') || !answer.containsKey('value') || answer.value == null || !ids.add(id)) {
                throw new IllegalArgumentException('答案模板的 questionId/value 缺失、格式无效或题目重复')
            }
        }
        String submissionId = UUID.randomUUID().toString()
        vars.put('submissionId', submissionId)
        vars.put('studentSubmitBody', JsonOutput.toJson([submissionId: submissionId, answers: answers]))
    }
    SampleResult.setResponseMessage('输入检查通过')
} catch (Exception e) {
    SampleResult.setSuccessful(false)
    SampleResult.setResponseCode('INPUT_ERROR')
    SampleResult.setResponseMessage(e.message ?: '学生输入检查失败')
    ctx.getThread().stop()
}
