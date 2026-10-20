-- ============================================================
-- 初始化数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < init_data.sql
-- 说明：schema.sql 只建表不插数据；业务初始数据（账号、字典）放这里
-- ============================================================

USE survey_db_new;

-- 后台管理员账号（系统唯一的后台角色）
--   用户名：admin
--   密码  ：admin123   （BCrypt strength=10，见下方哈希）
--   权限  ：全权，登录后即可查看全部数据
-- 2026-10-19：取消「按省/市/区县划数据范围」，因此不再有 scope_type / scope_value。
-- 注意：BCrypt 每次加密结果都不同（内含随机盐），
--       所以这里写死的哈希无法通过"重新生成再比对"来校验，只能靠登录验证。
INSERT INTO sys_user (username, real_name, password, role, status)
VALUES ('admin', '系统管理员', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
        'admin', 1) AS new
ON DUPLICATE KEY UPDATE
  real_name = new.real_name,
  password  = new.password,
  role      = new.role,
  status    = new.status;

-- ------------------------------------------------------------
-- 角色字典（7 条）
--   code 命名规则 = 受众_学段（student / teacher / principal / school + primary / junior / all）
--   sort_no 决定登录页一级选项的先后：学生 → 教师 → 校长 → 学校
--
-- ⚠️ 2026-10-20 晚：这一段下面原本还有「按 questionnaire.audience + stage 自动挂
--   角色×问卷」的 INSERT ... SELECT。现在 questionnaire 那两列已被删除
--   （采纳师兄版结构），自动挂载**永久不可用** —— 映射改为在
--   test_data_exam.sql 里随问卷一起显式插入（那里才知道问卷 id）。
--   也就是说：加一套新问卷，必须手工往 exam_role_questionnaire 插一行，
--   漏了的话登录页看不到这套卷，学生会以为"我的问卷没有了"。
-- ------------------------------------------------------------
INSERT INTO exam_role (code, name, sort_no, status)
VALUES
  ('student_primary',   '小学学生', 10, 1),
  ('student_junior',    '初中学生', 20, 1),
  ('teacher_primary',   '小学教师', 30, 1),
  ('teacher_junior',    '初中教师', 40, 1),
  ('principal_primary', '小学校长', 50, 1),
  ('principal_junior',  '初中校长', 60, 1),
  ('school_all',        '学校',     70, 1)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  sort_no = new.sort_no,
  status  = new.status;

-- 自查：每个角色挂了几套卷
--   ⚠️ 刚跑完 init_data 时全部是 0 —— 映射要等 test_data_exam.sql 跑完才有
SELECT r.name AS role_name,
       COUNT(rq.questionnaire_id) AS quiz_cnt,
       GROUP_CONCAT(CONCAT('#', q.id, ' ', q.name) ORDER BY q.sort_no) AS quiz_list
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
LEFT JOIN questionnaire q ON q.id = rq.questionnaire_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;
