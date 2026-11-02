-- 完整的题目和答案数据插入脚本（自动处理 ID）
-- 使用用户变量存储题目 ID，避免手动调整

USE survey_question;

-- ============================================================================
-- 问卷1：小学学生问卷
-- ============================================================================

-- 第一部分：基本信息
INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 1, 'A1', '第一部分 基本信息', '你的性别是？', 1,
'[{"key":"A","label":"男","score":null,"isOther":false},{"key":"B","label":"女","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q1_a1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 2, 'A2', '第一部分 基本信息', '你今年几年级？', 1,
'[{"key":"A","label":"一年级","score":null,"isOther":false},{"key":"B","label":"二年级","score":null,"isOther":false},{"key":"C","label":"三年级","score":null,"isOther":false},{"key":"D","label":"四年级","score":null,"isOther":false},{"key":"E","label":"五年级","score":null,"isOther":false},{"key":"F","label":"六年级","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q1_a2 = LAST_INSERT_ID();

-- 第二部分：学习情况
INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 3, 'B1', '第二部分 学习情况', '你喜欢数学吗？', 3,
'[{"key":"1","label":"非常不喜欢","score":1,"isOther":false},{"key":"2","label":"不喜欢","score":2,"isOther":false},{"key":"3","label":"一般","score":3,"isOther":false},{"key":"4","label":"喜欢","score":4,"isOther":false},{"key":"5","label":"非常喜欢","score":5,"isOther":false}]',
NULL, 1, 'positive');
SET @q1_b1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 4, 'B2', '第二部分 学习情况', '你每天完成作业大约需要多长时间？', 1,
'[{"key":"A","label":"30分钟以内","score":null,"isOther":false},{"key":"B","label":"30分钟-1小时","score":null,"isOther":false},{"key":"C","label":"1-2小时","score":null,"isOther":false},{"key":"D","label":"2小时以上","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q1_b2 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 5, 'B3', '第二部分 学习情况', '你参加过哪些兴趣班？（可多选）', 2,
'[{"key":"A","label":"美术","score":null,"isOther":false},{"key":"B","label":"音乐","score":null,"isOther":false},{"key":"C","label":"体育","score":null,"isOther":false},{"key":"D","label":"舞蹈","score":null,"isOther":false},{"key":"E","label":"书法","score":null,"isOther":false},{"key":"F","label":"其他","score":null,"isOther":true}]',
NULL, 0, NULL);
SET @q1_b3 = LAST_INSERT_ID();

-- 第三部分：心理健康
INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 6, 'C1', '第三部分 心理健康', '最近一个月，你的感受如何？', 5,
'[]',
'{"rows":[{"key":"R1","label":"我感到快乐"},{"key":"R2","label":"我对学习有信心"},{"key":"R3","label":"我和同学相处融洽"},{"key":"R4","label":"我喜欢参加集体活动"}],"cols":[{"key":"1","label":"从不"},{"key":"2","label":"很少"},{"key":"3","label":"有时"},{"key":"4","label":"经常"},{"key":"5","label":"总是"}]}',
1, NULL);
SET @q1_c1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (1, 7, 'C2', '第三部分 心理健康', '你有什么话想对老师说？（选填）', 4,
'[]', NULL, 0, NULL);
SET @q1_c2 = LAST_INSERT_ID();

-- ============================================================================
-- 问卷5：小学数学教师问卷
-- ============================================================================

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 1, 'A1', '第一部分 基本信息', '您的性别？', 1,
'[{"key":"A","label":"男","score":null,"isOther":false},{"key":"B","label":"女","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q5_a1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 2, 'A2', '第一部分 基本信息', '您的教龄？', 1,
'[{"key":"A","label":"3年以下","score":null,"isOther":false},{"key":"B","label":"3-5年","score":null,"isOther":false},{"key":"C","label":"6-10年","score":null,"isOther":false},{"key":"D","label":"11-20年","score":null,"isOther":false},{"key":"E","label":"20年以上","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q5_a2 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 3, 'B1', '第二部分 教学情况', '您每周的数学课时数是？', 1,
'[{"key":"A","label":"8节以下","score":null,"isOther":false},{"key":"B","label":"8-12节","score":null,"isOther":false},{"key":"C","label":"13-16节","score":null,"isOther":false},{"key":"D","label":"16节以上","score":null,"isOther":false}]',
NULL, 1, NULL);
SET @q5_b1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 4, 'B2', '第二部分 教学情况', '您在教学中使用过以下哪些方法？（可多选）', 2,
'[{"key":"A","label":"小组合作学习","score":null,"isOther":false},{"key":"B","label":"项目式学习","score":null,"isOther":false},{"key":"C","label":"游戏化教学","score":null,"isOther":false},{"key":"D","label":"多媒体教学","score":null,"isOther":false},{"key":"E","label":"实践操作","score":null,"isOther":false},{"key":"F","label":"其他","score":null,"isOther":true}]',
NULL, 0, NULL);
SET @q5_b2 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 5, 'C1', '第三部分 专业发展', '您对以下培训内容的需求程度？', 5,
'[]',
'{"rows":[{"key":"R1","label":"数学课程标准解读"},{"key":"R2","label":"教学方法创新"},{"key":"R3","label":"信息技术应用"},{"key":"R4","label":"学生心理辅导"}],"cols":[{"key":"1","label":"不需要"},{"key":"2","label":"需求较小"},{"key":"3","label":"一般"},{"key":"4","label":"需求较大"},{"key":"5","label":"非常需要"}]}',
1, NULL);
SET @q5_c1 = LAST_INSERT_ID();

INSERT INTO question (questionnaire_id, order_no, q_no, section, title, q_type, options, matrix_cfg, is_required, score_type)
VALUES (5, 6, 'D1', '第四部分 意见建议', '您对本校数学教学工作有什么建议？（选填）', 4,
'[]', NULL, 0, NULL);
SET @q5_d1 = LAST_INSERT_ID();

-- ============================================================================
-- 切换到 exam 库插入答案数据（使用上面存储的题目 ID）
-- ============================================================================
USE survey_exam;

-- 答卷1：用户ID=1, 问卷ID=1（小学学生问卷 - 五年级男生）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (
  FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)),
  1, 1,
  CONCAT('[',
    '{"questionId":', @q1_a1, ',"value":"A"},',
    '{"questionId":', @q1_a2, ',"value":"E"},',
    '{"questionId":', @q1_b1, ',"value":"4"},',
    '{"questionId":', @q1_b2, ',"value":"B"},',
    '{"questionId":', @q1_b3, ',"value":["A","C","E"]},',
    '{"questionId":', @q1_c1, ',"value":{"R1":"5","R2":"4","R3":"5","R4":"4"}},',
    '{"questionId":', @q1_c2, ',"value":"我很喜欢数学课，希望老师能多讲一些有趣的题目"}',
  ']')
);

-- 答卷2：用户ID=15, 问卷ID=5（小学数学教师问卷）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (
  FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)),
  15, 5,
  CONCAT('[',
    '{"questionId":', @q5_a1, ',"value":"B"},',
    '{"questionId":', @q5_a2, ',"value":"D"},',
    '{"questionId":', @q5_b1, ',"value":"C"},',
    '{"questionId":', @q5_b2, ',"value":["A","B","D"]},',
    '{"questionId":', @q5_c1, ',"value":{"R1":"5","R2":"4","R3":"5","R4":"3"}},',
    '{"questionId":', @q5_d1, ',"value":"建议增加教研活动时间，加强教师之间的交流"}',
  ']')
);

-- 答卷3：用户ID=17, 问卷ID=5（小学数学教师问卷）
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (
  FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)),
  17, 5,
  CONCAT('[',
    '{"questionId":', @q5_a1, ',"value":"A"},',
    '{"questionId":', @q5_a2, ',"value":"C"},',
    '{"questionId":', @q5_b1, ',"value":"B"},',
    '{"questionId":', @q5_b2, ',"value":["A","C","D","E"]},',
    '{"questionId":', @q5_c1, ',"value":{"R1":"4","R2":"5","R3":"4","R4":"4"}},',
    '{"questionId":', @q5_d1, ',"value":"希望学校能提供更多信息化教学设备"}',
  ']')
);

-- 答卷4：学生问卷 - 二年级女生
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (
  FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)),
  20, 1,
  CONCAT('[',
    '{"questionId":', @q1_a1, ',"value":"B"},',
    '{"questionId":', @q1_a2, ',"value":"B"},',
    '{"questionId":', @q1_b1, ',"value":"5"},',
    '{"questionId":', @q1_b2, ',"value":"A"},',
    '{"questionId":', @q1_b3, ',"value":["B","D"]},',
    '{"questionId":', @q1_c1, ',"value":{"R1":"5","R2":"5","R3":"4","R4":"5"}},',
    '{"questionId":', @q1_c2, ',"value":""}',
  ']')
);

-- 答卷5：学生问卷 - 六年级男生
INSERT INTO answer (id, user_id, questionnaire_id, answers)
VALUES (
  FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)),
  21, 1,
  CONCAT('[',
    '{"questionId":', @q1_a1, ',"value":"A"},',
    '{"questionId":', @q1_a2, ',"value":"F"},',
    '{"questionId":', @q1_b1, ',"value":"3"},',
    '{"questionId":', @q1_b2, ',"value":"C"},',
    '{"questionId":', @q1_b3, ',"value":["C","E"]},',
    '{"questionId":', @q1_c1, ',"value":{"R1":"3","R2":"4","R3":"3","R4":"3"}},',
    '{"questionId":', @q1_c2, ',"value":"希望作业能少一些"}',
  ']')
);

-- ============================================================================
-- 验证插入结果
-- ============================================================================
USE survey_question;
SELECT '=== 题目插入统计 ===' AS '';
SELECT '问卷1的题目数：' AS '', COUNT(*) AS count FROM question WHERE questionnaire_id = 1;
SELECT '问卷5的题目数：' AS '', COUNT(*) AS count FROM question WHERE questionnaire_id = 5;

USE survey_exam;
SELECT '=== 答案插入统计 ===' AS '';
SELECT '总答卷数：' AS '', COUNT(*) AS count FROM answer;
SELECT '问卷1的答卷数：' AS '', COUNT(*) AS count FROM answer WHERE questionnaire_id = 1;
SELECT '问卷5的答卷数：' AS '', COUNT(*) AS count FROM answer WHERE questionnaire_id = 5;

SELECT '=== 数据插入完成 ===' AS '';
