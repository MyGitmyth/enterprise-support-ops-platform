CREATE TABLE IF NOT EXISTS ops_users (
    username VARCHAR(64) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL,
    role_name VARCHAR(16) NOT NULL
);
CREATE TABLE IF NOT EXISTS incidents (
    id VARCHAR(36) PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    service VARCHAR(64) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    status VARCHAR(24) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    owner_name VARCHAR(64) NOT NULL,
    version BIGINT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL
);
CREATE TABLE IF NOT EXISTS audit_events (
    id VARCHAR(36) PRIMARY KEY,
    incident_id VARCHAR(36) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    action_name VARCHAR(48) NOT NULL,
    note VARCHAR(1000) NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL,
    FOREIGN KEY (incident_id) REFERENCES incidents(id)
);
