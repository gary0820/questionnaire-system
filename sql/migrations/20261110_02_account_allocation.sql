-- 权限演示版配套表：先完成 20261110_auth_org_and_user_scope.sql，或使用新版初始化。
-- 一次执行。只保存分配结果及24小时有效的AES-GCM密文，不保存可长期查阅的明文密码。
USE survey_auth;
CREATE TABLE sys_account_allocation (
  id BIGINT UNSIGNED NOT NULL COMMENT '应用生成批次ID',
  created_by BIGINT UNSIGNED NOT NULL COMMENT '执行分配的后台账号',
  request_id VARCHAR(64) NOT NULL COMMENT '客户端幂等请求标识',
  request_digest CHAR(64) NOT NULL COMMENT '目标机构集合SHA256，防止幂等键复用到不同请求',
  created_count INT NOT NULL COMMENT '新建数',
  skipped_count INT NOT NULL COMMENT '已有账号跳过数',
  results_json MEDIUMTEXT NOT NULL COMMENT '非敏感结果：机构、登录名、创建或跳过状态',
  payload_cipher MEDIUMTEXT DEFAULT NULL COMMENT '短期初始密码文件AES-GCM密文，到期清除',
  expires_at DATETIME NOT NULL COMMENT '凭据到期时间',
  last_download_at DATETIME DEFAULT NULL COMMENT '最近二次认证下载时间',
  download_count INT NOT NULL DEFAULT 0 COMMENT '成功签发下载次数',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_allocation_actor_request (created_by, request_id),
  KEY idx_allocation_expiry (expires_at),
  KEY idx_allocation_actor_time (created_by, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台账号分配与凭据下载审计，不是角色授权表';
