-- Phase 1 institutional asset inventory.
-- Assets, assignments, and issued recommendations are protected from deletion
-- and from overwrites of historical assignment identity.

CREATE TABLE user_accounts (
    id               UUID         PRIMARY KEY,
    username         VARCHAR(100) NOT NULL,
    password_hash    VARCHAR(255) NOT NULL,
    role             VARCHAR(40)  NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    session_version  INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_user_accounts_role CHECK (role IN ('ADMIN', 'ASSET_OFFICER')),
    CONSTRAINT ck_user_accounts_session CHECK (session_version >= 0)
);

CREATE UNIQUE INDEX uq_user_accounts_username ON user_accounts (lower(username));

CREATE TABLE departments (
    id          UUID         PRIMARY KEY,
    code        VARCHAR(40)  NOT NULL,
    name        VARCHAR(200) NOT NULL,
    source      VARCHAR(20)  NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_departments_source CHECK (source IN ('DIRECTORY', 'IMPORT', 'LOCAL'))
);

CREATE UNIQUE INDEX uq_departments_code ON departments (lower(code));
CREATE UNIQUE INDEX uq_departments_name ON departments (lower(name));

CREATE TABLE personnel (
    id               UUID         PRIMARY KEY,
    employee_no      VARCHAR(50)  NOT NULL,
    source_id        BIGINT,
    name             VARCHAR(200) NOT NULL,
    lpu_email        VARCHAR(255),
    position         VARCHAR(150),
    department_id    UUID         REFERENCES departments (id),
    source           VARCHAR(20)  NOT NULL,
    hr_authoritative BOOLEAN      NOT NULL DEFAULT FALSE,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_personnel_source CHECK (source IN ('DIRECTORY', 'IMPORT', 'LOCAL')),
    CONSTRAINT ck_personnel_hr CHECK (
        (source = 'LOCAL' AND hr_authoritative = FALSE)
        OR (source IN ('DIRECTORY', 'IMPORT') AND hr_authoritative = TRUE)
    )
);

CREATE UNIQUE INDEX uq_personnel_employee_no ON personnel (lower(employee_no));
CREATE UNIQUE INDEX uq_personnel_source_id ON personnel (source_id) WHERE source_id IS NOT NULL;
CREATE INDEX idx_personnel_department ON personnel (department_id);
CREATE INDEX idx_personnel_name ON personnel (lower(name));

CREATE TABLE assets (
    id             UUID         PRIMARY KEY,
    asset_tag      VARCHAR(60)  NOT NULL,
    category       VARCHAR(30)  NOT NULL,
    description    VARCHAR(300) NOT NULL,
    brand          VARCHAR(120),
    model          VARCHAR(120),
    serial_number  VARCHAR(120),
    department_id  UUID         NOT NULL REFERENCES departments (id),
    status         VARCHAR(20)  NOT NULL,
    acquired_on    DATE,
    notes          TEXT,
    retired_at     TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_assets_category CHECK (category IN (
        'COMPUTER', 'MONITOR', 'MOUSE', 'KEYBOARD', 'AVR', 'PRINTER', 'SPEAKER', 'SCANNER', 'OTHER'
    )),
    CONSTRAINT ck_assets_status CHECK (status IN ('IN_SERVICE', 'IN_STORAGE', 'RETIRED')),
    CONSTRAINT ck_assets_retired CHECK (
        (status = 'RETIRED' AND retired_at IS NOT NULL)
        OR (status <> 'RETIRED' AND retired_at IS NULL)
    )
);

CREATE UNIQUE INDEX uq_assets_tag ON assets (lower(asset_tag));
CREATE INDEX idx_assets_department ON assets (department_id);
CREATE INDEX idx_assets_category ON assets (category);
CREATE INDEX idx_assets_status ON assets (status);

CREATE TABLE computer_specifications (
    id               UUID         PRIMARY KEY,
    asset_id         UUID         NOT NULL UNIQUE REFERENCES assets (id),
    form_factor      VARCHAR(20)  NOT NULL,
    processor        VARCHAR(150),
    memory           VARCHAR(80),
    storage          VARCHAR(80),
    operating_system VARCHAR(120),
    hostname         VARCHAR(120),
    mac_address      VARCHAR(40),
    CONSTRAINT ck_computer_form_factor CHECK (form_factor IN ('DESKTOP', 'AIO', 'LAPTOP'))
);

CREATE OR REPLACE FUNCTION enforce_computer_specification()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    asset_category VARCHAR(30);
BEGIN
    SELECT category INTO asset_category FROM assets WHERE id = NEW.asset_id;
    IF asset_category IS DISTINCT FROM 'COMPUTER' THEN
        RAISE EXCEPTION 'Computer specifications belong only to computer assets';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_computer_specifications_category
    BEFORE INSERT OR UPDATE ON computer_specifications
    FOR EACH ROW
    EXECUTE FUNCTION enforce_computer_specification();

CREATE TABLE asset_assignments (
    id              UUID         PRIMARY KEY,
    asset_id        UUID         NOT NULL REFERENCES assets (id),
    personnel_id    UUID         NOT NULL REFERENCES personnel (id),
    assigned_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    released_at     TIMESTAMPTZ,
    assigned_by     UUID         NOT NULL REFERENCES user_accounts (id),
    released_by     UUID         REFERENCES user_accounts (id),
    release_reason  VARCHAR(300),
    CONSTRAINT ck_assignment_window CHECK (released_at IS NULL OR released_at >= assigned_at),
    CONSTRAINT ck_assignment_release_actor CHECK (
        (released_at IS NULL AND released_by IS NULL)
        OR (released_at IS NOT NULL AND released_by IS NOT NULL)
    )
);

-- One active custodian per asset. Historical rows stay when released_at is set.
CREATE UNIQUE INDEX uq_asset_assignments_one_active
    ON asset_assignments (asset_id)
    WHERE released_at IS NULL;

CREATE INDEX idx_asset_assignments_personnel ON asset_assignments (personnel_id);
CREATE INDEX idx_asset_assignments_asset ON asset_assignments (asset_id, assigned_at DESC);

CREATE OR REPLACE FUNCTION protect_assignment_history()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.asset_id IS DISTINCT FROM NEW.asset_id
        OR OLD.personnel_id IS DISTINCT FROM NEW.personnel_id
        OR OLD.assigned_at IS DISTINCT FROM NEW.assigned_at
        OR OLD.assigned_by IS DISTINCT FROM NEW.assigned_by THEN
        RAISE EXCEPTION 'Historical assignment identity cannot be overwritten';
    END IF;
    IF OLD.released_at IS NOT NULL AND (
        OLD.released_at IS DISTINCT FROM NEW.released_at
        OR OLD.released_by IS DISTINCT FROM NEW.released_by
        OR OLD.release_reason IS DISTINCT FROM NEW.release_reason
    ) THEN
        RAISE EXCEPTION 'A closed assignment cannot be overwritten';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_asset_assignments_protect
    BEFORE UPDATE ON asset_assignments
    FOR EACH ROW
    EXECUTE FUNCTION protect_assignment_history();

CREATE OR REPLACE FUNCTION reject_inventory_delete()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Historical inventory records cannot be deleted';
END;
$$;

CREATE TRIGGER trg_assets_no_delete
    BEFORE DELETE ON assets
    FOR EACH ROW
    EXECUTE FUNCTION reject_inventory_delete();

CREATE TRIGGER trg_asset_assignments_no_delete
    BEFORE DELETE ON asset_assignments
    FOR EACH ROW
    EXECUTE FUNCTION reject_inventory_delete();

CREATE SEQUENCE recommendation_no_seq START 1;

CREATE TABLE recommendations (
    id                  UUID         PRIMARY KEY,
    recommendation_no   VARCHAR(40)  NOT NULL UNIQUE,
    department_id       UUID         NOT NULL REFERENCES departments (id),
    personnel_id        UUID         REFERENCES personnel (id),
    purpose             VARCHAR(500) NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    issued_at           TIMESTAMPTZ,
    issued_by           UUID         REFERENCES user_accounts (id),
    created_by          UUID         NOT NULL REFERENCES user_accounts (id),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_recommendations_status CHECK (status IN ('DRAFT', 'ISSUED')),
    CONSTRAINT ck_recommendations_issued CHECK (
        (status = 'ISSUED' AND issued_at IS NOT NULL AND issued_by IS NOT NULL)
        OR (status = 'DRAFT' AND issued_at IS NULL AND issued_by IS NULL)
    )
);

CREATE INDEX idx_recommendations_department ON recommendations (department_id);
CREATE INDEX idx_recommendations_created ON recommendations (created_at DESC);

CREATE TABLE recommendation_lines (
    id                 UUID         PRIMARY KEY,
    recommendation_id  UUID         NOT NULL REFERENCES recommendations (id),
    asset_id           UUID         NOT NULL REFERENCES assets (id),
    line_no            INTEGER      NOT NULL,
    remarks            VARCHAR(300),
    CONSTRAINT uq_recommendation_line_no UNIQUE (recommendation_id, line_no),
    CONSTRAINT uq_recommendation_asset UNIQUE (recommendation_id, asset_id),
    CONSTRAINT ck_recommendation_line_no CHECK (line_no > 0)
);

CREATE OR REPLACE FUNCTION reject_issued_recommendation_update()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.status = 'ISSUED' THEN
        RAISE EXCEPTION 'Issued recommendations cannot be overwritten';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_recommendations_issued
    BEFORE UPDATE ON recommendations
    FOR EACH ROW
    EXECUTE FUNCTION reject_issued_recommendation_update();

CREATE OR REPLACE FUNCTION reject_issued_recommendation_delete()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF OLD.status = 'ISSUED' THEN
        RAISE EXCEPTION 'Issued recommendations cannot be deleted';
    END IF;
    RETURN OLD;
END;
$$;

CREATE TRIGGER trg_recommendations_no_delete
    BEFORE DELETE ON recommendations
    FOR EACH ROW
    EXECUTE FUNCTION reject_issued_recommendation_delete();

CREATE OR REPLACE FUNCTION reject_issued_line_change()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    parent_status VARCHAR(20);
    parent_id UUID;
BEGIN
    parent_id := COALESCE(NEW.recommendation_id, OLD.recommendation_id);
    SELECT status INTO parent_status FROM recommendations WHERE id = parent_id;
    IF parent_status = 'ISSUED' THEN
        RAISE EXCEPTION 'Issued recommendation lines cannot be changed';
    END IF;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_recommendation_lines_issued
    BEFORE INSERT OR UPDATE OR DELETE ON recommendation_lines
    FOR EACH ROW
    EXECUTE FUNCTION reject_issued_line_change();

CREATE TABLE audit_logs (
    id              UUID         PRIMARY KEY,
    occurred_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    actor_id        UUID,
    actor_username  VARCHAR(100) NOT NULL,
    action          VARCHAR(60)  NOT NULL,
    entity_type     VARCHAR(60)  NOT NULL,
    entity_id       UUID,
    details         TEXT,
    client_ip       VARCHAR(64)
);

CREATE INDEX idx_audit_logs_occurred ON audit_logs (occurred_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id);

CREATE TABLE directory_sync_cursors (
    feed          VARCHAR(40) PRIMARY KEY,
    cursor_value  TEXT,
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
