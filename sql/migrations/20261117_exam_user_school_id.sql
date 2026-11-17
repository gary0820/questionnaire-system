-- 已答卷导出使用原始学校编码；历史名单需通过账号对应文件补录。
ALTER TABLE survey_auth.exam_user
  ADD COLUMN school_id VARCHAR(64) DEFAULT NULL COMMENT '原始名单学校编码，按字符串保留' AFTER school_name;
