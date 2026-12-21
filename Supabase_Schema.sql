-- EtaDrive Supabase PostgreSQL Schema
-- Developed by Eta Helix for TECHGIUM V2V Prototype

-- 1. Vehicles Table
CREATE TABLE IF NOT EXISTS vehicles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id VARCHAR(50) UNIQUE NOT NULL,
    name VARCHAR(100) NOT NULL,
    model VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 2. Sensor Readings Table
CREATE TABLE IF NOT EXISTS sensor_readings (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id VARCHAR(50) NOT NULL,
    speed REAL NOT NULL,
    rpm INTEGER NOT NULL,
    distance REAL NOT NULL,
    obstacle_status VARCHAR(50) NOT NULL,
    accel_x REAL NOT NULL,
    accel_y REAL NOT NULL,
    accel_z REAL NOT NULL,
    gyro_x REAL NOT NULL,
    gyro_y REAL NOT NULL,
    gyro_z REAL NOT NULL,
    arduino_connected BOOLEAN NOT NULL,
    esp32_connected BOOLEAN NOT NULL,
    emergency_stop BOOLEAN NOT NULL,
    encoder_pulses BIGINT NOT NULL,
    measurement_quality REAL NOT NULL,
    timestamp BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 3. Connection Logs Table
CREATE TABLE IF NOT EXISTS connection_logs (
    id BIGSERIAL PRIMARY KEY,
    device_id VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    timestamp BIGINT NOT NULL
);

-- 4. Obstacle Events Table
CREATE TABLE IF NOT EXISTS obstacle_events (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id VARCHAR(50) NOT NULL,
    distance REAL NOT NULL,
    status VARCHAR(50) NOT NULL,
    timestamp BIGINT NOT NULL
);

-- 5. Safety Alerts Table
CREATE TABLE IF NOT EXISTS safety_alerts (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id VARCHAR(50) NOT NULL,
    alert_type VARCHAR(100) NOT NULL,
    message TEXT NOT NULL,
    severity VARCHAR(20) NOT NULL,
    timestamp BIGINT NOT NULL,
    is_acknowledged BOOLEAN DEFAULT FALSE
);

-- 6. Device Sessions Table
CREATE TABLE IF NOT EXISTS device_sessions (
    id BIGSERIAL PRIMARY KEY,
    vehicle_id VARCHAR(50) NOT NULL,
    session_start BIGINT NOT NULL,
    session_end BIGINT
);

-- Enable Row Level Security (RLS)
ALTER TABLE vehicles ENABLE ROW LEVEL SECURITY;
ALTER TABLE sensor_readings ENABLE ROW LEVEL SECURITY;
ALTER TABLE connection_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE obstacle_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE safety_alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE device_sessions ENABLE ROW LEVEL SECURITY;

-- Create policies for public/anon insert and select (or authenticated)
CREATE POLICY "Allow public read insert sensor_readings" ON sensor_readings FOR ALL USING (true) WITH CHECK (true);
CREATE POLICY "Allow public read insert safety_alerts" ON safety_alerts FOR ALL USING (true) WITH CHECK (true);
CREATE POLICY "Allow public read insert vehicles" ON vehicles FOR ALL USING (true) WITH CHECK (true);
CREATE POLICY "Allow public read insert connection_logs" ON connection_logs FOR ALL USING (true) WITH CHECK (true);
CREATE POLICY "Allow public read insert obstacle_events" ON obstacle_events FOR ALL USING (true) WITH CHECK (true);
CREATE POLICY "Allow public read insert device_sessions" ON device_sessions FOR ALL USING (true) WITH CHECK (true);
