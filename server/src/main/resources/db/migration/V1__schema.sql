-- SLA-KPI schema v1.
-- Every synced table has `seq` (strictly increasing change cursor) and `updated_at` (epoch ms); both are maintained by trigger,
-- so no code path can forget to bump them. Catalog rows are never hard-deleted (active=false).
CREATE SEQUENCE change_seq;

CREATE FUNCTION touch_row() RETURNS trigger AS $$
BEGIN
  NEW.seq := nextval('change_seq');
  NEW.updated_at := (extract(epoch FROM clock_timestamp()) * 1000)::bigint;
  RETURN NEW;
END $$ LANGUAGE plpgsql;

CREATE TABLE users (
  id BIGSERIAL PRIMARY KEY, username TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, full_name TEXT NOT NULL,
  role TEXT NOT NULL CHECK (role IN ('ADMIN','SUPERVISOR','OPERATOR','MEMBER')),
  client_id BIGINT, active BOOLEAN NOT NULL DEFAULT TRUE,
  failed_logins INT NOT NULL DEFAULT 0, locked_until BIGINT
);
CREATE TABLE refresh_tokens (
  id BIGSERIAL PRIMARY KEY, user_id BIGINT NOT NULL REFERENCES users(id), token_hash TEXT NOT NULL UNIQUE,
  expires_at BIGINT NOT NULL, used BOOLEAN NOT NULL DEFAULT FALSE, created_at BIGINT NOT NULL
);

CREATE TABLE clients (id BIGSERIAL PRIMARY KEY, client_name TEXT NOT NULL, active BOOLEAN NOT NULL DEFAULT TRUE,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0);
CREATE TABLE sites (
  id BIGSERIAL PRIMARY KEY, client_id BIGINT NOT NULL REFERENCES clients(id), site_name TEXT NOT NULL,
  lat DOUBLE PRECISION CHECK (lat BETWEEN -90 AND 90), lon DOUBLE PRECISION CHECK (lon BETWEEN -180 AND 180),
  coord_loc TEXT, geofence_radius_m INT NOT NULL DEFAULT 200 CHECK (geofence_radius_m BETWEEN 20 AND 5000),
  active BOOLEAN NOT NULL DEFAULT TRUE,
  property_number TEXT, street_name TEXT, area_name1 TEXT, area_name2 TEXT, state_name TEXT,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE locations (
  location_code TEXT PRIMARY KEY, site_id BIGINT NOT NULL REFERENCES sites(id), location_name TEXT NOT NULL,
  active BOOLEAN NOT NULL DEFAULT TRUE, seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE fm_categories (id BIGSERIAL PRIMARY KEY, category_name TEXT NOT NULL UNIQUE,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0);
CREATE TABLE csfs (id BIGSERIAL PRIMARY KEY, description TEXT NOT NULL, category_id BIGINT REFERENCES fm_categories(id),
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0);
CREATE TABLE slas (
  id BIGSERIAL PRIMARY KEY, site_id BIGINT NOT NULL REFERENCES sites(id), document_name TEXT NOT NULL,
  compliance_pct_target DOUBLE PRECISION NOT NULL DEFAULT 95 CHECK (compliance_pct_target BETWEEN 1 AND 100),
  active BOOLEAN NOT NULL DEFAULT TRUE, seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE sla_history (
  id BIGSERIAL PRIMARY KEY, sla_id BIGINT NOT NULL REFERENCES slas(id), entry_date BIGINT NOT NULL, comment TEXT NOT NULL,
  category_name TEXT, author_name TEXT, seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE specs (
  id BIGSERIAL PRIMARY KEY, location_code TEXT NOT NULL REFERENCES locations(location_code), sla_id BIGINT REFERENCES slas(id),
  csf_id BIGINT REFERENCES csfs(id), period_start TEXT NOT NULL, period_end TEXT NOT NULL,
  active_days SMALLINT[] NOT NULL DEFAULT '{}', active BOOLEAN NOT NULL DEFAULT TRUE,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE kpis (
  id BIGSERIAL PRIMARY KEY, spec_id BIGINT NOT NULL REFERENCES specs(id), description TEXT NOT NULL, unit TEXT NOT NULL DEFAULT '',
  comparator TEXT NOT NULL CHECK (comparator IN ('AT_LEAST','AT_MOST','EQUALS','BETWEEN')),
  target DOUBLE PRECISION NOT NULL, upper DOUBLE PRECISION, tolerance DOUBLE PRECISION NOT NULL DEFAULT 0,
  warn_margin DOUBLE PRECISION NOT NULL DEFAULT 0, active BOOLEAN NOT NULL DEFAULT TRUE,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE attachments (
  id BIGSERIAL PRIMARY KEY, site_id BIGINT NOT NULL REFERENCES sites(id), content_type TEXT NOT NULL, data BYTEA NOT NULL, created_at BIGINT NOT NULL
);
CREATE TABLE measurements (
  id UUID PRIMARY KEY, kpi_id BIGINT NOT NULL REFERENCES kpis(id), location_code TEXT NOT NULL REFERENCES locations(location_code),
  value DOUBLE PRECISION NOT NULL, target_on_day DOUBLE PRECISION, status TEXT NOT NULL CHECK (status IN ('PASS','WARN','FAIL')),
  notes TEXT NOT NULL, external_measurer_name TEXT, measured_at BIGINT NOT NULL, measurer_id BIGINT REFERENCES users(id), measurer_name TEXT,
  lat DOUBLE PRECISION, lon DOUBLE PRECISION, accuracy_m REAL, on_site BOOLEAN, outside_window BOOLEAN NOT NULL DEFAULT FALSE,
  photo_id BIGINT REFERENCES attachments(id), signature_id BIGINT REFERENCES attachments(id),
  voided BOOLEAN NOT NULL DEFAULT FALSE, void_reason TEXT,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE comments (
  id UUID PRIMARY KEY, measurement_id UUID NOT NULL REFERENCES measurements(id), text TEXT NOT NULL,
  author_id BIGINT REFERENCES users(id), author_name TEXT, noted_at BIGINT NOT NULL,
  seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE incidents (
  id UUID PRIMARY KEY, location_code TEXT NOT NULL REFERENCES locations(location_code), title TEXT NOT NULL, comments TEXT NOT NULL DEFAULT '',
  severity TEXT NOT NULL CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
  status TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','ACKNOWLEDGED','RESOLVED','CLOSED')),
  reported_at BIGINT NOT NULL, reporter_id BIGINT REFERENCES users(id), reporter_name TEXT,
  acknowledged_at BIGINT, resolved_at BIGINT, resolution_note TEXT, lat DOUBLE PRECISION, lon DOUBLE PRECISION,
  photo_id BIGINT REFERENCES attachments(id), seq BIGINT NOT NULL DEFAULT nextval('change_seq'), updated_at BIGINT NOT NULL DEFAULT 0
);
CREATE TABLE audit_log (
  id BIGSERIAL PRIMARY KEY, at BIGINT NOT NULL, user_id BIGINT, action TEXT NOT NULL, entity TEXT NOT NULL, entity_id TEXT, detail TEXT
);

-- change-tracking triggers + the indexes the sync queries rely on
DO $$ DECLARE t TEXT; BEGIN
  FOREACH t IN ARRAY ARRAY['clients','sites','locations','fm_categories','csfs','slas','sla_history','specs','kpis','measurements','comments','incidents'] LOOP
    EXECUTE format('CREATE TRIGGER trg_touch BEFORE INSERT OR UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION touch_row()', t);
    EXECUTE format('CREATE INDEX idx_%s_seq ON %I (seq)', t, t);
  END LOOP;
END $$;
CREATE INDEX idx_measurements_loc_time ON measurements (location_code, measured_at DESC);
CREATE INDEX idx_incidents_loc ON incidents (location_code);
CREATE INDEX idx_specs_loc ON specs (location_code);
CREATE INDEX idx_audit_entity ON audit_log (entity, entity_id);
