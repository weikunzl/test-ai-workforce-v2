--liquibase formatted sql

--changeset ai4se:001-create-auth-tables
--comment: user_account / login_session / admin_init_lock (design D-7)
CREATE TABLE user_account (
    id VARCHAR(32) NOT NULL,
    email VARCHAR(254) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL,
    is_system_admin BOOLEAN NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_user_account PRIMARY KEY (id)
);

CREATE UNIQUE INDEX uk_user_account_email ON user_account (email);

CREATE TABLE login_session (
    id VARCHAR(64) NOT NULL,
    account_id VARCHAR(32) NOT NULL,
    keep_login BOOLEAN NOT NULL,
    created_at TIMESTAMP NOT NULL,
    last_seen_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    CONSTRAINT pk_login_session PRIMARY KEY (id)
);

CREATE INDEX idx_login_session_account ON login_session (account_id);

CREATE INDEX idx_login_session_expires ON login_session (expires_at);

CREATE TABLE admin_init_lock (
    id INT NOT NULL,
    CONSTRAINT pk_admin_init_lock PRIMARY KEY (id)
);

INSERT INTO admin_init_lock (id) VALUES (1);

--rollback DROP TABLE admin_init_lock; DROP TABLE login_session; DROP TABLE user_account;
