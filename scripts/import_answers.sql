-- 答案数据批量录入脚本
-- 使用前请确认 question 表中已有对应的题目，并确认题目 ID

USE survey_exam;

-- ============================================================================
-- 示例答卷数据
-- 注意：answers 字段是 JSON 格式，包含 questionId 和 value
-- 单选/量表/填空：value 为字符串
-- 多选：value 为数组
-- 矩阵：value 为对象 {"rowKey": "colKey"}
-- ============================================================================

-- 答卷1：用户ID=1, 问卷ID=1（小学学生问卷）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (1, 1, 1,
'[
  {"questionId": 1, "value": "A"},
  {"questionId": 2, "value": "E"},
  {"questionId": 3, "value": "4"},
  {"questionId": 4, "value": "B"},
  {"questionId": 5, "value": ["A", "C", "E"]},
  {"questionId": 6, "value": {"R1": "5", "R2": "4", "R3": "5", "R4": "4"}},
  {"questionId": 7, "value": "我很喜欢数学课，希望老师能多讲一些有趣的题目"}
]');

-- 答卷2：用户ID=15, 问卷ID=5（小学数学教师问卷）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (2, 15, 5,
'[
  {"questionId": 8, "value": "B"},
  {"questionId": 9, "value": "D"},
  {"questionId": 10, "value": "C"},
  {"questionId": 11, "value": ["A", "B", "D"]},
  {"questionId": 12, "value": {"R1": "5", "R2": "4", "R3": "5", "R4": "3"}},
  {"questionId": 13, "value": "建议增加教研活动时间，加强教师之间的交流"}
]');

-- 答卷3：用户ID=17, 问卷ID=5（小学数学教师问卷）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (3, 17, 5,
'[
  {"questionId": 8, "value": "A"},
  {"questionId": 9, "value": "C"},
  {"questionId": 10, "value": "B"},
  {"questionId": 11, "value": ["A", "C", "D", "E"]},
  {"questionId": 12, "value": {"R1": "4", "R2": "5", "R3": "4", "R4": "4"}},
  {"questionId": 13, "value": "希望学校能提供更多信息化教学设备"}
]');

-- ============================================================================
-- 更多示例答案（基于实际题目ID调整）
-- ============================================================================

-- 答卷4：学生问卷 - 二年级女生
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (4, 20, 1,
'[
  {"questionId": 1, "value": "B"},
  {"questionId": 2, "value": "B"},
  {"questionId": 3, "value": "5"},
  {"questionId": 4, "value": "A"},
  {"questionId": 5, "value": ["B", "D"]},
  {"questionId": 6, "value": {"R1": "5", "R2": "5", "R3": "4", "R4": "5"}},
  {"questionId": 7, "value": ""}
]');

-- 答卷5：学生问卷 - 六年级男生
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (5, 21, 1,
'[
  {"questionId": 1, "value": "A"},
  {"questionId": 2, "value": "F"},
  {"questionId": 3, "value": "3"},
  {"questionId": 4, "value": "C"},
  {"questionId": 5, "value": ["C", "E"]},
  {"questionId": 6, "value": {"R1": "3", "R2": "4", "R3": "3", "R4": "3"}},
  {"questionId": 7, "value": "希望作业能少一些"}
]');

-- ============================================================================
-- 验证插入结果
-- ============================================================================
SELECT '总答卷数：', COUNT(*) FROM answer;
SELECT '问卷1的答卷数：', COUNT(*) FROM answer WHERE questionnaire_id = 1;
SELECT '问卷5的答卷数：', COUNT(*) FROM answer WHERE questionnaire_id = 5;
