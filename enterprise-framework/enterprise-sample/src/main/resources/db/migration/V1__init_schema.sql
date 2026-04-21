-- V1__init_schema.sql
-- Initial schema for enterprise sample application

CREATE TABLE IF NOT EXISTS sys_user (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(64)  NOT NULL,
    password    VARCHAR(128) NOT NULL,
    email       VARCHAR(128) NOT NULL,
    phone       VARCHAR(20),
    full_name   VARCHAR(128),
    avatar_url  VARCHAR(512),
    status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    role        VARCHAR(32)  NOT NULL DEFAULT 'USER',
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE,
    version     INT          NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by  VARCHAR(64),
    updated_by  VARCHAR(64),
    CONSTRAINT uk_username UNIQUE (username),
    CONSTRAINT uk_email    UNIQUE (email)
);

-- Default admin user (password: Admin@123456)
INSERT INTO sys_user (username, password, email, full_name, role, status, created_by, updated_by)
VALUES ('admin',
        '$2a$12$tMmKE7d7oRkNWpLTIRwPDuLYJFoYHlrS8PNPlnPXmJb1kAQWLiVpG',
        'admin@enterprise.com',
        'System Administrator',
        'ADMIN',
        'ACTIVE',
        'system',
        'system');
