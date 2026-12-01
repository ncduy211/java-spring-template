-- =====================================================================
-- V1: INITIALIZE IDENTITY MODULE (KEYCLOAK HYBRID) & MODULITH OUTBOX
-- =====================================================================

CREATE TABLE users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    keycloak_id     VARCHAR(64)  NULL,
    username        VARCHAR(100) NOT NULL,
    employee_code   VARCHAR(30)  NOT NULL,
    email           VARCHAR(150) NOT NULL,
    full_name       VARCHAR(150) NOT NULL,
    phone           VARCHAR(20)  NULL,
    avatar_url      VARCHAR(500) NULL,
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    all_warehouses  TINYINT(1)   NOT NULL DEFAULT 0,
    last_login_at   DATETIME(6)  NULL,
    is_deleted      TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_at      DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by      VARCHAR(100) NULL,
    CONSTRAINT uk_users_keycloak_id UNIQUE (keycloak_id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_employee_code UNIQUE (employee_code),
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_status_deleted (status, is_deleted)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE roles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50)  NOT NULL,
    name            VARCHAR(100) NOT NULL,
    description     VARCHAR(255) NULL,
    is_system       TINYINT(1)   NOT NULL DEFAULT 0,
    active          TINYINT(1)   NOT NULL DEFAULT 1,
    is_deleted      TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_at      DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by      VARCHAR(100) NULL,
    CONSTRAINT uk_roles_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE menus (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_id       BIGINT       NULL,
    code            VARCHAR(60)  NOT NULL,
    name            VARCHAR(120) NOT NULL,
    route_path      VARCHAR(200) NULL,
    icon            VARCHAR(80)  NULL,
    icon_color      VARCHAR(30)  NULL,
    sort_order      INT          NOT NULL DEFAULT 0,
    is_public       TINYINT(1)   NOT NULL DEFAULT 0,
    active          TINYINT(1)   NOT NULL DEFAULT 1,
    is_deleted      TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_at      DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by      VARCHAR(100) NULL,
    CONSTRAINT uk_menus_code UNIQUE (code),
    INDEX idx_menus_parent_sort (parent_id, sort_order),
    CONSTRAINT fk_menus_parent FOREIGN KEY (parent_id) REFERENCES menus (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE permissions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_id         BIGINT       NULL,
    code            VARCHAR(100) NOT NULL,
    name            VARCHAR(200) NOT NULL,
    module          VARCHAR(50)  NULL,
    sort_order      INT          NOT NULL DEFAULT 0,
    description     VARCHAR(255) NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    updated_at      DATETIME(6)  NULL ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by      VARCHAR(100) NULL,
    CONSTRAINT uk_permissions_code UNIQUE (code),
    INDEX idx_permissions_menu_id (menu_id, sort_order),
    INDEX idx_permissions_module (module),
    CONSTRAINT fk_permissions_menu FOREIGN KEY (menu_id) REFERENCES menus (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_roles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    role_id         BIGINT       NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT uk_user_roles UNIQUE (user_id, role_id),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_user_roles_role FOREIGN KEY (role_id) REFERENCES roles (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE role_permissions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    role_id         BIGINT       NOT NULL,
    permission_id   BIGINT       NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT uk_role_permissions UNIQUE (role_id, permission_id),
    CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES roles (id),
    CONSTRAINT fk_role_permissions_perm FOREIGN KEY (permission_id) REFERENCES permissions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE user_warehouses (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT       NOT NULL,
    warehouse_id    BIGINT       NOT NULL COMMENT 'Logical ID -> inventory.warehouses.id (No cross-module FK)',
    is_default      TINYINT(1)   NOT NULL DEFAULT 0,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by      VARCHAR(100) NOT NULL DEFAULT 'system',
    CONSTRAINT uk_user_warehouses UNIQUE (user_id, warehouse_id),
    INDEX idx_user_warehouses_warehouse_id (warehouse_id),
    CONSTRAINT fk_user_warehouses_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================================
-- INFRASTRUCTURE: SPRING MODULITH 2.0 EVENT PUBLICATION
-- =====================================================================

CREATE TABLE event_publication (
    id                     BINARY(16)    NOT NULL PRIMARY KEY,
    publication_date       DATETIME(6)   NOT NULL,
    listener_id            VARCHAR(512)  NOT NULL,
    serialized_event       VARCHAR(4000) NOT NULL,
    event_type             VARCHAR(512)  NOT NULL,
    completion_date        DATETIME(6)   NULL,
    last_resubmission_date DATETIME(6)   NULL,
    completion_attempts    INT           NOT NULL DEFAULT 0,
    status                 VARCHAR(30)   NULL,
    INDEX idx_event_pub_status_completion (status, completion_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
