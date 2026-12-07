-- APEX RACING / Neon PostgreSQL schema
-- Apply once to your Neon database. Re-running is safe for objects and seed rows.

CREATE TABLE IF NOT EXISTS players (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email TEXT UNIQUE,
    username TEXT NOT NULL UNIQUE CHECK (char_length(username) BETWEEN 3 AND 18),
    password_hash TEXT,
    is_guest BOOLEAN NOT NULL DEFAULT FALSE,
    xp INTEGER NOT NULL DEFAULT 0 CHECK (xp >= 0),
    credits INTEGER NOT NULL DEFAULT 5000 CHECK (credits >= 0),
    races_completed INTEGER NOT NULL DEFAULT 0 CHECK (races_completed >= 0),
    total_drift_score BIGINT NOT NULL DEFAULT 0 CHECK (total_drift_score >= 0),
    avatar_color TEXT NOT NULL DEFAULT '#e63d32',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT player_account_type CHECK ((is_guest = TRUE AND email IS NULL AND password_hash IS NULL)
        OR (is_guest = FALSE AND email IS NOT NULL AND password_hash IS NOT NULL))
);

CREATE TABLE IF NOT EXISTS player_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    token_hash TEXT NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS player_sessions_player_idx ON player_sessions(player_id);
CREATE INDEX IF NOT EXISTS player_sessions_expiry_idx ON player_sessions(expires_at);

CREATE TABLE IF NOT EXISTS car_catalog (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    car_class TEXT NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    price_credits INTEGER NOT NULL DEFAULT 0 CHECK (price_credits >= 0),
    required_xp INTEGER NOT NULL DEFAULT 0 CHECK (required_xp >= 0),
    requires_car_id TEXT REFERENCES car_catalog(id),
    mass_kg INTEGER NOT NULL,
    peak_torque_nm INTEGER NOT NULL,
    drivetrain TEXT NOT NULL,
    base_tire_mu NUMERIC(5,3) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    is_available BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS player_cars (
    player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    car_id TEXT NOT NULL REFERENCES car_catalog(id),
    unlocked_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (player_id, car_id)
);

CREATE TABLE IF NOT EXISTS track_catalog (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL,
    location TEXT NOT NULL,
    length_m INTEGER NOT NULL,
    min_lap_ms INTEGER NOT NULL,
    is_available BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS lap_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    track_id TEXT NOT NULL REFERENCES track_catalog(id),
    car_id TEXT NOT NULL REFERENCES car_catalog(id),
    lap_time_ms INTEGER NOT NULL CHECK (lap_time_ms BETWEEN 15000 AND 900000),
    drift_score BIGINT NOT NULL DEFAULT 0 CHECK (drift_score >= 0),
    physics_version TEXT NOT NULL,
    is_valid BOOLEAN NOT NULL DEFAULT FALSE,
    validation_note TEXT NOT NULL DEFAULT 'basic sanity checks passed; client physics is not server authoritative',
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS lap_records_track_valid_idx ON lap_records(track_id, is_valid, lap_time_ms);
CREATE INDEX IF NOT EXISTS lap_records_player_idx ON lap_records(player_id, submitted_at DESC);

CREATE TABLE IF NOT EXISTS personal_bests (
    player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    track_id TEXT NOT NULL REFERENCES track_catalog(id),
    car_id TEXT NOT NULL REFERENCES car_catalog(id),
    lap_time_ms INTEGER NOT NULL CHECK (lap_time_ms BETWEEN 15000 AND 900000),
    lap_record_id UUID NOT NULL REFERENCES lap_records(id) ON DELETE CASCADE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (player_id, track_id, car_id)
);
CREATE INDEX IF NOT EXISTS personal_bests_track_time_idx ON personal_bests(track_id, lap_time_ms);

CREATE TABLE IF NOT EXISTS tutorial_progress (
    player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
    lesson_id TEXT NOT NULL,
    stars SMALLINT NOT NULL DEFAULT 0 CHECK (stars BETWEEN 0 AND 3),
    completed_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (player_id, lesson_id)
);

INSERT INTO car_catalog (id,name,car_class,description,price_credits,required_xp,requires_car_id,mass_kg,peak_torque_nm,drivetrain,base_tire_mu,sort_order)
VALUES
('club-rwd','Apex Club R','STREET','Entry-level rear wheel drive sports coupe',0,0,NULL,1240,315,'RWD',1.020,0),
('drift-rwd','Apex Drift 350','DRIFT','RWD drift car with a locked differential',4500,900,'club-rwd',1285,430,'RWD',0.980,1),
('gt4-rwd','Apex GT4','TRACK','Balanced club-racing car with aero',9000,2500,'club-rwd',1320,510,'RWD',1.250,2),
('rally-awd','Apex Rally X','RALLY','All-wheel drive mixed-surface racer',12500,4200,'gt4-rwd',1420,520,'AWD',1.130,3),
('drift-pro','Apex Drift Pro','DRIFT','Competition drift build',26000,8500,'drift-rwd',1210,515,'RWD',1.010,4),
('time-attack','Apex TA-R','TRACK','Lightweight time-attack car',22500,7600,'gt4-rwd',1060,535,'RWD',1.340,5),
('prototype-awd','Apex P1','PROTOTYPE','High-downforce all-wheel-drive prototype',45000,14500,'time-attack',910,720,'AWD',1.480,6),
('hyper-evo','Apex Hyper Evo','HYPER','Top-tier hybrid all-wheel-drive machine',90000,26000,'prototype-awd',980,860,'AWD',1.520,7)
ON CONFLICT (id) DO UPDATE SET
    name=EXCLUDED.name, car_class=EXCLUDED.car_class, description=EXCLUDED.description,
    price_credits=EXCLUDED.price_credits, required_xp=EXCLUDED.required_xp,
    requires_car_id=EXCLUDED.requires_car_id, mass_kg=EXCLUDED.mass_kg,
    peak_torque_nm=EXCLUDED.peak_torque_nm, drivetrain=EXCLUDED.drivetrain,
    base_tire_mu=EXCLUDED.base_tire_mu, sort_order=EXCLUDED.sort_order;

INSERT INTO track_catalog(id,name,location,length_m,min_lap_ms)
VALUES
('harbor-gp','Harbor GP','Port Azure',820,28000),
('mountain-ring','Mountain Ring','Alpine Ridge',765,25000),
('drift-dock','Drift Dock','East Works',660,22000)
ON CONFLICT (id) DO UPDATE SET name=EXCLUDED.name,location=EXCLUDED.location,length_m=EXCLUDED.length_m,min_lap_ms=EXCLUDED.min_lap_ms;

-- Notes:
-- * Keep DATABASE_URL on the Vercel server only; never put it in the Android app.
-- * A public lap time is subject to plausibility checks only. For a cheat-resistant ranked
--   season, move race simulation/telemetry verification to a trusted server or replay verifier.
