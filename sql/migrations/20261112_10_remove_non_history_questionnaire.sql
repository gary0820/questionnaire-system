-- 仅保留 history 对应的正式问卷；删除初始化时遗留的测试草稿。
-- 可重复执行：草稿不存在时不会影响正式问卷。

USE survey_auth;
DELETE FROM exam_role_questionnaire
WHERE questionnaire_id = 14;

USE survey_question;
DELETE qr
FROM question_rule AS qr
JOIN question AS q ON q.id = qr.source_question_id
WHERE q.questionnaire_id = 14;

DELETE FROM question
WHERE questionnaire_id = 14;

DELETE FROM questionnaire
WHERE id = 14
  AND name = '【草稿】测试问卷';
