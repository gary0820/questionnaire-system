-- 为 survey_exam 库的 answer 表补充答案数据
-- 假设问卷 5（小学数学教师问卷）有题目 ID: 51, 52, 53, 54, 55

USE survey_exam;

-- 更新已有的答卷记录，补充 answers 字段
-- 答卷 1：user_id=15（赵云）的问卷 5 答卷
UPDATE answer SET answers = '[
  {"questionId": 51, "value": "A"},
  {"questionId": 52, "value": ["A", "C"]},
  {"questionId": 53, "value": "非常满意"},
  {"questionId": 54, "value": "B"},
  {"questionId": 55, "value": "建议增加教学资源"}
]' WHERE user_id = 15 AND questionnaire_id = 5;

-- 答卷 2：user_id=17（马超）的问卷 5 答卷
UPDATE answer SET answers = '[
  {"questionId": 51, "value": "B"},
  {"questionId": 52, "value": ["B", "D"]},
  {"questionId": 53, "value": "满意"},
  {"questionId": 54, "value": "A"},
  {"questionId": 55, "value": "希望有更多培训机会"}
]' WHERE user_id = 17 AND questionnaire_id = 5;

-- 如果没有这些答卷记录，则插入新的测试数据
INSERT INTO answer (id, user_id, questionnaire_id, answers, create_time)
SELECT * FROM (
  SELECT
    100001 as id,
    15 as user_id,
    5 as questionnaire_id,
    '[{"questionId": 51, "value": "A"},{"questionId": 52, "value": ["A", "C"]},{"questionId": 53, "value": "非常满意"},{"questionId": 54, "value": "B"},{"questionId": 55, "value": "建议增加教学资源"}]' as answers,
    '2026-11-02 10:44:00' as create_time
) AS tmp
WHERE NOT EXISTS (
  SELECT 1 FROM answer WHERE user_id = 15 AND questionnaire_id = 5
);

INSERT INTO answer (id, user_id, questionnaire_id, answers, create_time)
SELECT * FROM (
  SELECT
    100002 as id,
    17 as user_id,
    5 as questionnaire_id,
    '[{"questionId": 51, "value": "B"},{"questionId": 52, "value": ["B", "D"]},{"questionId": 53, "value": "满意"},{"questionId": 54, "value": "A"},{"questionId": 55, "value": "希望有更多培训机会"}]' as answers,
    '2026-11-02 10:45:00' as create_time
) AS tmp
WHERE NOT EXISTS (
  SELECT 1 FROM answer WHERE user_id = 17 AND questionnaire_id = 5
);

-- 验证数据
SELECT id, user_id, questionnaire_id,
       CASE WHEN answers IS NULL THEN '空' ELSE CONCAT(LEFT(answers, 50), '...') END as answers_preview,
       create_time
FROM answer
WHERE questionnaire_id = 5
ORDER BY id;
