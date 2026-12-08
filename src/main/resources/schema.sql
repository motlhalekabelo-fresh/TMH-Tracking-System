-- ============================================================================
-- Insurance Take-Me-Home Tracking System (Group 4 - Richfield IT Project)
-- PostgreSQL 16 / Amazon Aurora PostgreSQL Schema
-- ============================================================================

CREATE TABLE IF NOT EXISTS drivers (
    driver_id SERIAL PRIMARY KEY,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
        CHECK (account_status IN ('ACTIVE', 'DEACTIVATED')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS users (
    user_id SERIAL PRIMARY KEY,
    driver_id INT UNIQUE REFERENCES drivers(driver_id) ON DELETE RESTRICT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL
        CHECK (role IN ('DRIVER', 'ADMINISTRATOR')),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS dispatches (
    id SERIAL PRIMARY KEY,
    driver_id INT NOT NULL REFERENCES drivers(driver_id) ON DELETE RESTRICT,
    policyholder_name VARCHAR(100) NOT NULL,
    policyholder_phone VARCHAR(20) NOT NULL,
    pickup_address VARCHAR(255) NOT NULL,
    destination_address VARCHAR(255) NOT NULL,
    scheduled_start TIMESTAMP NOT NULL,
    scheduled_end TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED'
        CHECK (status IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED')),
    notes VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_dispatch_time_order CHECK (scheduled_end > scheduled_start)
);

CREATE INDEX IF NOT EXISTS idx_dispatch_driver_time
    ON dispatches(driver_id, scheduled_start, scheduled_end);

CREATE TABLE IF NOT EXISTS invoices (
    invoice_id SERIAL PRIMARY KEY,
    invoice_number VARCHAR(50) NOT NULL UNIQUE,
    driver_id INT NOT NULL REFERENCES drivers(driver_id) ON DELETE RESTRICT,
    period_start DATE NOT NULL,
    period_end DATE NOT NULL,
    total_trips INT NOT NULL CHECK (total_trips > 0),
    total_distance_km NUMERIC(10, 2) NOT NULL CHECK (total_distance_km >= 0),
    rate_per_km NUMERIC(10, 2) NOT NULL CHECK (rate_per_km > 0),
    total_amount_zar NUMERIC(12, 2) NOT NULL CHECK (total_amount_zar >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'ISSUED'
        CHECK (status IN ('DRAFT', 'ISSUED', 'PAID', 'CANCELLED')),
    cancellation_reason VARCHAR(255),
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS trips (
    trip_id SERIAL PRIMARY KEY,
    dispatch_id INT NOT NULL UNIQUE REFERENCES dispatches(id) ON DELETE RESTRICT,
    driver_id INT NOT NULL REFERENCES drivers(driver_id) ON DELETE RESTRICT,
    invoice_id INT REFERENCES invoices(invoice_id) ON DELETE SET NULL,
    start_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_time TIMESTAMP,
    distance_km NUMERIC(10, 2) NOT NULL DEFAULT 0.00 CHECK (distance_km >= 0),
    tracking_method VARCHAR(20) NOT NULL DEFAULT 'GPS'
        CHECK (tracking_method IN ('GPS', 'MANUAL')),
    correction_reason VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS'
        CHECK (status IN ('SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX IF NOT EXISTS idx_trips_invoice_status
    ON trips(driver_id, status, invoice_id);

CREATE TABLE IF NOT EXISTS gps_points (
    point_id SERIAL PRIMARY KEY,
    trip_id INT NOT NULL REFERENCES trips(trip_id) ON DELETE CASCADE,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    accuracy_m DOUBLE PRECISION NOT NULL CHECK (accuracy_m >= 0 AND accuracy_m <= 20),
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_gps_trip_recorded
    ON gps_points(trip_id, recorded_at);

CREATE TABLE IF NOT EXISTS fuel_records (
    fuel_id SERIAL PRIMARY KEY,
    trip_id INT NOT NULL REFERENCES trips(trip_id) ON DELETE CASCADE,
    driver_id INT NOT NULL REFERENCES drivers(driver_id) ON DELETE RESTRICT,
    litres NUMERIC(8, 2) NOT NULL CHECK (litres > 0),
    cost_zar NUMERIC(10, 2) NOT NULL CHECK (cost_zar >= 0),
    station_name VARCHAR(100) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reminders (
    reminder_id SERIAL PRIMARY KEY,
    dispatch_id INT NOT NULL UNIQUE REFERENCES dispatches(id) ON DELETE CASCADE,
    scheduled_for TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'SENT')),
    sent_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS audit_logs (
    log_id SERIAL PRIMARY KEY,
    acting_user_id INT NOT NULL REFERENCES users(user_id) ON DELETE RESTRICT,
    action VARCHAR(60) NOT NULL,
    table_affected VARCHAR(50) NOT NULL,
    record_id INT NOT NULL,
    details VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
