-- =====================================================================
-- V2: ALIGN IDENTITY TABLES WITH BaseEntity (is_deleted INT + audit)
-- =====================================================================

ALTER TABLE users
    MODIFY COLUMN is_deleted INT NOT NULL DEFAULT 0;

ALTER TABLE roles
    MODIFY COLUMN is_deleted INT NOT NULL DEFAULT 0;

ALTER TABLE menus
    MODIFY COLUMN is_deleted INT NOT NULL DEFAULT 0;

ALTER TABLE permissions
    ADD COLUMN is_deleted INT NOT NULL DEFAULT 0 AFTER description;

ALTER TABLE user_roles
    ADD COLUMN is_deleted INT          NOT NULL DEFAULT 0 AFTER role_id,
    ADD COLUMN updated_at DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6) AFTER created_by,
    ADD COLUMN updated_by VARCHAR(100) NULL AFTER updated_at;

ALTER TABLE role_permissions
    ADD COLUMN is_deleted INT          NOT NULL DEFAULT 0 AFTER permission_id,
    ADD COLUMN updated_at DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6) AFTER created_by,
    ADD COLUMN updated_by VARCHAR(100) NULL AFTER updated_at;

ALTER TABLE user_warehouses
    ADD COLUMN is_deleted INT          NOT NULL DEFAULT 0 AFTER is_default,
    ADD COLUMN updated_at DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6) AFTER created_by,
    ADD COLUMN updated_by VARCHAR(100) NULL AFTER updated_at;
