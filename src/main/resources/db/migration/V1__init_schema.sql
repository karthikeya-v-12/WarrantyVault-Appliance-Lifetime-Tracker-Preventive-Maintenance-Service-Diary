CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE appliances (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    item_name VARCHAR(160) NOT NULL,
    brand VARCHAR(120) NOT NULL,
    category VARCHAR(80) NOT NULL,
    serial_number VARCHAR(120),
    purchase_date DATE NOT NULL,
    purchase_price NUMERIC(12, 2) NOT NULL,
    warranty_months INTEGER NOT NULL,
    warranty_expiry_date DATE NOT NULL,
    service_interval_days INTEGER NOT NULL,
    next_service_date DATE,
    status VARCHAR(32) NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_appliances_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT chk_appliances_status CHECK (status IN ('ACTIVE', 'EXPIRING_SOON', 'EXPIRED')),
    CONSTRAINT chk_appliances_warranty_months CHECK (warranty_months >= 0),
    CONSTRAINT chk_appliances_service_interval CHECK (service_interval_days >= 0),
    CONSTRAINT chk_appliances_price CHECK (purchase_price >= 0)
);

CREATE TABLE maintenance_records (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    appliance_id BIGINT NOT NULL,
    service_date DATE NOT NULL,
    cost NUMERIC(12, 2) NOT NULL,
    technician VARCHAR(150) NOT NULL,
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_maintenance_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_maintenance_appliance FOREIGN KEY (appliance_id) REFERENCES appliances (id) ON DELETE CASCADE,
    CONSTRAINT chk_maintenance_cost CHECK (cost >= 0)
);

CREATE TABLE alerts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    appliance_id BIGINT NOT NULL,
    alert_type VARCHAR(40) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    due_date DATE NOT NULL,
    acknowledged BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_alerts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_alerts_appliance FOREIGN KEY (appliance_id) REFERENCES appliances (id) ON DELETE CASCADE,
    CONSTRAINT chk_alerts_type CHECK (alert_type IN ('WARRANTY_EXPIRING', 'SERVICE_DUE')),
    CONSTRAINT uq_alerts_appliance_type UNIQUE (appliance_id, alert_type)
);

CREATE INDEX idx_appliances_user_id ON appliances (user_id);
CREATE INDEX idx_appliances_user_status ON appliances (user_id, status);
CREATE INDEX idx_appliances_expiry_date ON appliances (warranty_expiry_date);
CREATE INDEX idx_appliances_next_service_date ON appliances (next_service_date);
CREATE INDEX idx_maintenance_appliance_id ON maintenance_records (appliance_id);
CREATE INDEX idx_maintenance_user_id ON maintenance_records (user_id);
CREATE INDEX idx_alerts_user_acknowledged ON alerts (user_id, acknowledged);
