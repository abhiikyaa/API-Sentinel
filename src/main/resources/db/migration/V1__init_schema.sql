-- API Sentinel initial schema (compatible with MySQL 8/9 and H2 MODE=MySQL)

CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL,
    role_name VARCHAR(32) NOT NULL,
    CONSTRAINT pk_user_roles PRIMARY KEY (user_id, role_name),
    CONSTRAINT fk_user_roles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT chk_user_roles_name CHECK (role_name IN ('ADMIN', 'USER'))
);

CREATE TABLE monitored_apis (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    url VARCHAR(2048) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    interval_seconds INT NOT NULL,
    timeout_ms INT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    expected_status_codes VARCHAR(100) NOT NULL DEFAULT '200-299',
    expected_body_substring VARCHAR(255),
    next_check_at TIMESTAMP(6) NOT NULL,
    last_checked_at TIMESTAMP(6),
    last_status VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    last_latency_ms BIGINT,
    last_http_status INT,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_monitored_apis_owner FOREIGN KEY (owner_id) REFERENCES users (id),
    CONSTRAINT chk_monitored_apis_method CHECK (http_method IN ('GET', 'HEAD')),
    CONSTRAINT chk_monitored_apis_interval CHECK (interval_seconds >= 30 AND interval_seconds <= 86400),
    CONSTRAINT chk_monitored_apis_timeout CHECK (timeout_ms >= 500 AND timeout_ms <= 15000),
    CONSTRAINT chk_monitored_apis_status CHECK (last_status IN ('UNKNOWN', 'HEALTHY', 'UNHEALTHY'))
);

CREATE INDEX idx_monitored_apis_owner_archived ON monitored_apis (owner_id, archived);
CREATE INDEX idx_monitored_apis_due ON monitored_apis (enabled, archived, next_check_at);

CREATE TABLE health_checks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    api_id BIGINT NOT NULL,
    checked_at TIMESTAMP(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    response_time_ms BIGINT NOT NULL,
    http_status_code INT,
    error_category VARCHAR(48),
    sanitized_error_message VARCHAR(500),
    CONSTRAINT fk_health_checks_api FOREIGN KEY (api_id) REFERENCES monitored_apis (id),
    CONSTRAINT chk_health_checks_status CHECK (status IN ('HEALTHY', 'UNHEALTHY'))
);

CREATE INDEX idx_health_checks_api_time ON health_checks (api_id, checked_at DESC);

CREATE TABLE incidents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    api_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    failure_details VARCHAR(500),
    status VARCHAR(20) NOT NULL,
    open_guard TINYINT,
    started_at TIMESTAMP(6) NOT NULL,
    last_failure_at TIMESTAMP(6) NOT NULL,
    resolved_at TIMESTAMP(6),
    failure_count INT NOT NULL DEFAULT 1,
    CONSTRAINT fk_incidents_api FOREIGN KEY (api_id) REFERENCES monitored_apis (id),
    CONSTRAINT chk_incidents_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT chk_incidents_open_guard CHECK ((status = 'OPEN' AND open_guard = 1) OR (status = 'RESOLVED' AND open_guard IS NULL)),
    CONSTRAINT uk_incidents_one_open UNIQUE (api_id, open_guard)
);

CREATE INDEX idx_incidents_api_status ON incidents (api_id, status);
CREATE INDEX idx_incidents_status_started ON incidents (status, started_at DESC);

CREATE TABLE audit_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_id BIGINT,
    actor_email VARCHAR(254),
    action VARCHAR(80) NOT NULL,
    resource_type VARCHAR(48),
    resource_id BIGINT,
    safe_metadata VARCHAR(1000),
    occurred_at TIMESTAMP(6) NOT NULL
);

CREATE INDEX idx_audit_events_occurred ON audit_events (occurred_at DESC);
CREATE INDEX idx_audit_events_actor ON audit_events (actor_id, occurred_at DESC);
