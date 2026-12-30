-- Upgrades the accounts-only database (V1, V2) in place. Existing users are kept.
CREATE TABLE towns (id VARCHAR(3) PRIMARY KEY, name VARCHAR(60) NOT NULL, lat DOUBLE PRECISION NOT NULL, lon DOUBLE PRECISION NOT NULL);
CREATE TABLE road_segments (
  from_town_id VARCHAR(3) NOT NULL REFERENCES towns, to_town_id VARCHAR(3) NOT NULL REFERENCES towns,
  km INT NOT NULL CHECK (km > 0), minutes INT NOT NULL CHECK (minutes > 0), ghat BOOLEAN NOT NULL,
  PRIMARY KEY (from_town_id, to_town_id));
CREATE TABLE cargo_types (id INT PRIMARY KEY, name VARCHAR(60) NOT NULL UNIQUE, body_type VARCHAR(10) NOT NULL,
  temperature VARCHAR(40) NOT NULL, rate_factor DOUBLE PRECISION NOT NULL, food_flag VARCHAR(1));
CREATE TABLE rate_bands (id VARCHAR(10) PRIMARY KEY, max_tonnes NUMERIC(8,2) NOT NULL,
  rate_per_tkm DOUBLE PRECISION NOT NULL CHECK (rate_per_tkm >= 0), minimum INT NOT NULL CHECK (minimum >= 0));
CREATE TABLE settings (key VARCHAR(20) PRIMARY KEY, value VARCHAR(20) NOT NULL);

ALTER TABLE users ADD COLUMN name VARCHAR(80);
ALTER TABLE users ADD COLUMN phone VARCHAR(20) UNIQUE;
ALTER TABLE users ADD COLUMN home_town_id VARCHAR(3) REFERENCES towns;
UPDATE users SET name = username;
ALTER TABLE users ALTER COLUMN name SET NOT NULL;
ALTER TABLE users ALTER COLUMN role DROP DEFAULT;
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('CUSTOMER','DRIVER','DISPATCHER'));

CREATE TABLE trucks (id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, driver_id BIGINT NOT NULL UNIQUE REFERENCES users,
  body_type VARCHAR(10) NOT NULL, capacity_t NUMERIC(5,2) NOT NULL CHECK (capacity_t > 0));
CREATE TABLE loads (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, customer_id BIGINT NOT NULL REFERENCES users,
  from_town_id VARCHAR(3) NOT NULL REFERENCES towns, to_town_id VARCHAR(3) NOT NULL REFERENCES towns,
  cargo_type_id INT NOT NULL REFERENCES cargo_types, tonnes NUMERIC(5,2) NOT NULL CHECK (tonnes > 0),
  price INT NOT NULL CHECK (price > 0),
  status VARCHAR(10) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','ASSIGNED','DELIVERED','CANCELLED')),
  CHECK (from_town_id <> to_town_id));
CREATE TABLE trips (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, driver_id BIGINT NOT NULL REFERENCES users,
  truck_id BIGINT NOT NULL REFERENCES trucks, destination_town_id VARCHAR(3) NOT NULL REFERENCES towns,
  est_profit INT NOT NULL, status VARCHAR(10) NOT NULL DEFAULT 'GOING' CHECK (status IN ('GOING','RETURNING','COMPLETED')));
CREATE UNIQUE INDEX one_active_trip ON trips (driver_id) WHERE status <> 'COMPLETED';
CREATE TABLE trip_loads (trip_id BIGINT NOT NULL REFERENCES trips, load_id BIGINT NOT NULL REFERENCES loads,
  leg VARCHAR(4) NOT NULL CHECK (leg IN ('OUT','BACK')), released_at TIMESTAMPTZ, PRIMARY KEY (trip_id, load_id));
CREATE UNIQUE INDEX one_trip_per_load ON trip_loads (load_id) WHERE released_at IS NULL;
