-- Fix legacy matrix JSON that contains unsupported column scores or mojibake.
-- Contract: matrix columns contain only key/label, and matrix score_type is NULL.
-- Execute with an utf8mb4 connection, for example:
--   mysql --default-character-set=utf8mb4 -uroot -p survey_question < scripts/fix_matrix_question_config.sql

SET NAMES utf8mb4;

START TRANSACTION;

UPDATE question
SET matrix_cfg = '{"rows":[{"key":"R1","label":"我感到快乐"},{"key":"R2","label":"我对学习有信心"},{"key":"R3","label":"我和同学相处融洽"},{"key":"R4","label":"我喜欢参加集体活动"}],"cols":[{"key":"1","label":"从不"},{"key":"2","label":"很少"},{"key":"3","label":"有时"},{"key":"4","label":"经常"},{"key":"5","label":"总是"}]}',
    score_type = NULL
WHERE questionnaire_id = 1
  AND q_no = 'C1'
  AND q_type = 5;

UPDATE question
SET matrix_cfg = '{"rows":[{"key":"R1","label":"数学课程标准解读"},{"key":"R2","label":"教学方法创新"},{"key":"R3","label":"信息技术应用"},{"key":"R4","label":"学生心理辅导"}],"cols":[{"key":"1","label":"不需要"},{"key":"2","label":"需求较小"},{"key":"3","label":"一般"},{"key":"4","label":"需求较大"},{"key":"5","label":"非常需要"}]}',
    score_type = NULL
WHERE questionnaire_id = 5
  AND q_no = 'C1'
  AND q_type = 5;

COMMIT;

-- Validation: no matrix record may retain a scoreType.
SELECT id, questionnaire_id, q_no, score_type
FROM question
WHERE q_type = 5
  AND score_type IS NOT NULL;

-- Validation: inspect matrix columns for remaining unsupported score keys.
SELECT q.id, q.questionnaire_id, q.q_no, jt.col
FROM question AS q
JOIN JSON_TABLE(
    q.matrix_cfg,
    '$.cols[*]' COLUMNS (
        col JSON PATH '$'
    )
) AS jt
WHERE q.q_type = 5
  AND JSON_CONTAINS_PATH(jt.col, 'one', '$.score') = 1;
