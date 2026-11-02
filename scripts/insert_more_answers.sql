-- 生成更多测试答卷数据（基于已有的题目和用户）
USE survey_exam;

-- 查询现有题目ID，以便生成答案
SET @q1_questions = (SELECT GROUP_CONCAT(id ORDER BY order_no) FROM survey_question.question WHERE questionnaire_id = 1);
SET @q5_questions = (SELECT GROUP_CONCAT(id ORDER BY order_no) FROM survey_question.question WHERE questionnaire_id = 5);

-- 答卷6：用户2，问卷1（小学学生问卷 - 三年级女生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 2, 1, '[{"questionId":1,"value":"B"},{"questionId":2,"value":"C"},{"questionId":3,"value":"4"},{"questionId":4,"value":"B"},{"questionId":5,"value":["A","B"]},{"questionId":6,"value":{"R1":"4","R2":"4","R3":"5","R4":"4"}},{"questionId":7,"value":"老师讲课很有趣"}]');

-- 答卷7：用户3，问卷1（小学学生问卷 - 四年级男生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 3, 1, '[{"questionId":1,"value":"A"},{"questionId":2,"value":"D"},{"questionId":3,"value":"3"},{"questionId":4,"value":"C"},{"questionId":5,"value":["C"]},{"questionId":6,"value":{"R1":"3","R2":"3","R3":"3","R4":"3"}},{"questionId":7,"value":""}]');

-- 答卷8：用户16，问卷5（小学数学教师问卷 - 资深女教师）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 16, 5, '[{"questionId":8,"value":"B"},{"questionId":9,"value":"E"},{"questionId":10,"value":"C"},{"questionId":11,"value":["A","B","C","D"]},{"questionId":12,"value":{"R1":"4","R2":"4","R3":"4","R4":"5"}},{"questionId":13,"value":"建议组织更多跨校交流活动"}]');

-- 答卷9：用户18，问卷5（小学数学教师问卷 - 新教师）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 18, 5, '[{"questionId":8,"value":"A"},{"questionId":9,"value":"A"},{"questionId":10,"value":"B"},{"questionId":11,"value":["A","D"]},{"questionId":12,"value":{"R1":"5","R2":"5","R3":"5","R4":"4"}},{"questionId":13,"value":"希望有更多的新教师培训"}]');

-- 答卷10：用户4，问卷1（小学学生问卷 - 一年级女生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 4, 1, '[{"questionId":1,"value":"B"},{"questionId":2,"value":"A"},{"questionId":3,"value":"5"},{"questionId":4,"value":"A"},{"questionId":5,"value":["B","D"]},{"questionId":6,"value":{"R1":"5","R2":"5","R3":"5","R4":"5"}},{"questionId":7,"value":"我很喜欢学校"}]');

-- 答卷11：用户5，问卷1（小学学生问卷 - 六年级男生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 5, 1, '[{"questionId":1,"value":"A"},{"questionId":2,"value":"F"},{"questionId":3,"value":"2"},{"questionId":4,"value":"D"},{"questionId":5,"value":["A","C","E"]},{"questionId":6,"value":{"R1":"2","R2":"3","R3":"3","R4":"2"}},{"questionId":7,"value":"作业太多了"}]');

-- 答卷12：用户6，问卷1（小学学生问卷 - 五年级女生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 6, 1, '[{"questionId":1,"value":"B"},{"questionId":2,"value":"E"},{"questionId":3,"value":"4"},{"questionId":4,"value":"B"},{"questionId":5,"value":["A","B","D"]},{"questionId":6,"value":{"R1":"4","R2":"5","R3":"4","R4":"4"}},{"questionId":7,"value":"希望能有更多的课外活动"}]');

-- 答卷13：用户19，问卷5（小学数学教师问卷 - 中级教师）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 19, 5, '[{"questionId":8,"value":"B"},{"questionId":9,"value":"C"},{"questionId":10,"value":"B"},{"questionId":11,"value":["A","B","C"]},{"questionId":12,"value":{"R1":"4","R2":"4","R3":"5","R4":"3"}},{"questionId":13,"value":"建议引入更多教学工具"}]');

-- 答卷14：用户7，问卷1（小学学生问卷 - 二年级男生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 7, 1, '[{"questionId":1,"value":"A"},{"questionId":2,"value":"B"},{"questionId":3,"value":"5"},{"questionId":4,"value":"A"},{"questionId":5,"value":["C","E"]},{"questionId":6,"value":{"R1":"5","R2":"4","R3":"5","R4":"5"}},{"questionId":7,"value":"我喜欢体育课"}]');

-- 答卷15：用户8，问卷1（小学学生问卷 - 四年级女生）
INSERT INTO answer (id, user_id, questionnaire_id, answers) VALUES
(FLOOR(1000000000000000000 + (RAND() * 8999999999999999999)), 8, 1, '[{"questionId":1,"value":"B"},{"questionId":2,"value":"D"},{"questionId":3,"value":"3"},{"questionId":4,"value":"B"},{"questionId":5,"value":["A"]},{"questionId":6,"value":{"R1":"3","R2":"4","R3":"4","R4":"3"}},{"questionId":7,"value":""}]');

-- 验证插入结果
SELECT '=== 答卷插入完成 ===' AS '';
SELECT CONCAT('总答卷数：', COUNT(*)) AS result FROM answer;
SELECT CONCAT('问卷1（小学学生问卷）答卷数：', COUNT(*)) AS result FROM answer WHERE questionnaire_id = 1;
SELECT CONCAT('问卷5（小学数学教师问卷）答卷数：', COUNT(*)) AS result FROM answer WHERE questionnaire_id = 5;
SELECT '=== 按用户统计 ===' AS '';
SELECT user_id, questionnaire_id, COUNT(*) as count FROM answer GROUP BY user_id, questionnaire_id ORDER BY user_id;
