-- 新题型的配置；不修改现有题目和答卷的JSON。
USE survey_question;

SET @input_cfg_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'question' AND column_name = 'input_cfg');
SET @input_cfg_sql = IF(@input_cfg_exists = 0,
    'ALTER TABLE question ADD COLUMN input_cfg JSON DEFAULT NULL COMMENT ''多填空、选项附填及固定数量配置'' AFTER matrix_cfg',
    'SELECT 1');
PREPARE input_cfg_statement FROM @input_cfg_sql;
EXECUTE input_cfg_statement;
DEALLOCATE PREPARE input_cfg_statement;
