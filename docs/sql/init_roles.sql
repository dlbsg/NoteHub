-- ============================================================
-- NoteHub 角色种子数据初始化
-- 说明：为 sys_role 表插入两个基础角色（管理员 / 普通用户）。
-- 变更原因：接入基于角色的权限控制（@PreAuthorize）前，
--          需要先有角色数据，否则任何用户都无法匹配到角色权限。
-- 影响范围：仅向 sys_role 表插入 2 条角色数据（INSERT），
--          不删除、不修改任何现有数据；幂等（重复执行不会产生重复角色）。
-- 执行方式：Navicat 或 psql 连接 NoteHub 库后执行本文件。
-- 关联表：sys_role（角色表）；sys_user_role（用户-角色关联，本文件不涉及）。
-- ============================================================

-- 使用 INSERT ... ON CONFLICT DO NOTHING 保证幂等：
-- 若 role_code 已存在（有唯一约束 sys_role_role_code_key），则跳过。
INSERT INTO sys_role (role_name, role_code, description, created_at, updated_at)
VALUES
    ('管理员', 'admin', '系统管理员，拥有全部管理权限', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('普通用户', 'user', '普通注册用户，使用知识库与问答功能', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON CONFLICT (role_code) DO NOTHING;

-- ============================================================
-- 将现有 admin 用户（用户名 admin）关联到 admin 角色
-- 说明：现有 sys_user 表中已有 admin 用户，为了让其具备管理员权限，
--      需要建立 user-role 关联。若你不想默认给 admin 用户授权，可跳过本段。
-- 影响范围：向 sys_user_role 插入 1 条关联数据（幂等，依赖 uk_user_role 唯一约束）。
-- ============================================================

INSERT INTO sys_user_role (user_id, role_id, created_at)
SELECT u.id, r.id, CURRENT_TIMESTAMP
FROM sys_user u
JOIN sys_role r ON r.role_code = 'admin'
WHERE u.username = 'admin'
ON CONFLICT (user_id, role_id) DO NOTHING;
