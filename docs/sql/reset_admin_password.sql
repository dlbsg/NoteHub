-- ============================================================
-- NoteHub admin 管理员密码重置
-- 说明：将 admin 用户的登录密码重置为已知值。
-- 重置后明文密码：admin123（登录后请立即通过「改密码接口」改成强密码）
-- 变更原因：admin 用户当前密码哈希异常（长度过短，非合法 BCrypt 值），
--          导致无法登录验证管理员权限接口（@PreAuthorize("hasRole('ADMIN')")）。
-- 影响范围：仅更新 sys_user 表中 username='admin' 这一行的 password 字段，
--          不删除、不新增任何数据。
-- 执行方式：Navicat 或 psql 连接 NoteHub 库后执行本文件。
-- 安全说明：下面存的是 BCrypt 哈希，不是明文；哈希已用项目同一套
--          BCryptPasswordEncoder 生成并自校验通过（matches=true）。
-- ============================================================

UPDATE sys_user
SET password = '$2a$10$IV9kVrARxWHfzkeCpOaWqOFMssP7WEJ9eQ0Z4ZxRFT5mV4HK4of4i'
WHERE username = 'admin';

-- ============================================================
-- 校验（可选）：确认 admin 行已更新，且密码长度为合法的 BCrypt 长度（60 字符）。
-- 预期：返回 1 行，username=admin，pwlen=60。
-- ============================================================
-- SELECT username, length(password) AS pwlen FROM sys_user WHERE username = 'admin';
