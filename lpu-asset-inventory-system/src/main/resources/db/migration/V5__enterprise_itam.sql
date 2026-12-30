-- Enterprise IT inventory: type catalog, locations, lifecycle, maintenance,
-- disposal approval, and in-app end-of-life / warranty notifications.

CREATE TABLE asset_types (
    id                      UUID         PRIMARY KEY,
    code                    VARCHAR(40)  NOT NULL,
    name                    VARCHAR(120) NOT NULL,
    asset_group             VARCHAR(30)  NOT NULL,
    useful_life_years       INTEGER      NOT NULL,
    requires_computer_spec  BOOLEAN      NOT NULL DEFAULT FALSE,
    active                  BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_asset_types_group CHECK (asset_group IN (
        'END_USER', 'PERIPHERAL', 'PRINT', 'NETWORK', 'INFRASTRUCTURE',
        'MOBILE', 'AV', 'SECURITY', 'OTHER'
    )),
    CONSTRAINT ck_asset_types_life CHECK (useful_life_years > 0 AND useful_life_years <= 30)
);

CREATE UNIQUE INDEX uq_asset_types_code ON asset_types (lower(code));

INSERT INTO asset_types (id, code, name, asset_group, useful_life_years, requires_computer_spec) VALUES
    (gen_random_uuid(), 'COMPUTER', 'Computer', 'END_USER', 5, TRUE),
    (gen_random_uuid(), 'MONITOR', 'Monitor', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'MOUSE', 'Mouse', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'KEYBOARD', 'Keyboard', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'AVR', 'AVR', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'SPEAKER', 'Speaker', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'SCANNER', 'Scanner', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'HEADSET', 'Headset', 'PERIPHERAL', 4, FALSE),
    (gen_random_uuid(), 'WEBCAM', 'Webcam', 'PERIPHERAL', 4, FALSE),
    (gen_random_uuid(), 'DOCK', 'Docking station', 'PERIPHERAL', 5, FALSE),
    (gen_random_uuid(), 'PRINTER', 'Printer', 'PRINT', 5, FALSE),
    (gen_random_uuid(), 'COPIER', 'Copier', 'PRINT', 7, FALSE),
    (gen_random_uuid(), 'SWITCH', 'Network switch', 'NETWORK', 7, FALSE),
    (gen_random_uuid(), 'ROUTER', 'Router', 'NETWORK', 7, FALSE),
    (gen_random_uuid(), 'ACCESS_POINT', 'Access point', 'NETWORK', 6, FALSE),
    (gen_random_uuid(), 'FIREWALL', 'Firewall', 'NETWORK', 7, FALSE),
    (gen_random_uuid(), 'MODEM', 'Modem', 'NETWORK', 6, FALSE),
    (gen_random_uuid(), 'SERVER', 'Server', 'INFRASTRUCTURE', 7, FALSE),
    (gen_random_uuid(), 'NAS', 'Network storage', 'INFRASTRUCTURE', 7, FALSE),
    (gen_random_uuid(), 'UPS', 'UPS', 'INFRASTRUCTURE', 5, FALSE),
    (gen_random_uuid(), 'PDU', 'PDU', 'INFRASTRUCTURE', 8, FALSE),
    (gen_random_uuid(), 'TABLET', 'Tablet', 'MOBILE', 3, FALSE),
    (gen_random_uuid(), 'PHONE', 'Phone', 'MOBILE', 3, FALSE),
    (gen_random_uuid(), 'PROJECTOR', 'Projector', 'AV', 6, FALSE),
    (gen_random_uuid(), 'DISPLAY', 'Display', 'AV', 6, FALSE),
    (gen_random_uuid(), 'CCTV', 'CCTV camera', 'SECURITY', 6, FALSE),
    (gen_random_uuid(), 'NVR', 'NVR', 'SECURITY', 6, FALSE),
    (gen_random_uuid(), 'OTHER', 'Other', 'OTHER', 5, FALSE);

CREATE TABLE locations (
    id          UUID         PRIMARY KEY,
    building    VARCHAR(120) NOT NULL,
    room        VARCHAR(80)  NOT NULL,
    notes       VARCHAR(500),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_locations_place ON locations (lower(building), lower(room));

ALTER TABLE assets DROP CONSTRAINT ck_assets_category;
ALTER TABLE assets DROP CONSTRAINT ck_assets_status;
ALTER TABLE assets DROP CONSTRAINT ck_assets_retired;

ALTER TABLE assets
    ADD COLUMN asset_type_id UUID REFERENCES asset_types (id),
    ADD COLUMN location_id UUID REFERENCES locations (id),
    ADD COLUMN vendor VARCHAR(150),
    ADD COLUMN purchase_order VARCHAR(80),
    ADD COLUMN purchase_cost NUMERIC(12, 2),
    ADD COLUMN warranty_start DATE,
    ADD COLUMN warranty_end DATE,
    ADD COLUMN useful_life_years INTEGER,
    ADD COLUMN eol_on DATE,
    ADD COLUMN condition VARCHAR(20),
    ADD COLUMN technical_details JSONB NOT NULL DEFAULT '{}'::jsonb;

UPDATE assets a
SET asset_type_id = t.id
FROM asset_types t
WHERE lower(t.code) = lower(a.category);

UPDATE assets SET status = 'IN_STOCK' WHERE status = 'IN_STORAGE';
UPDATE assets SET status = 'DISPOSED' WHERE status = 'RETIRED';

ALTER TABLE assets
    ALTER COLUMN asset_type_id SET NOT NULL,
    ALTER COLUMN category TYPE VARCHAR(40);

ALTER TABLE assets
    ADD CONSTRAINT ck_assets_status CHECK (status IN (
        'IN_STOCK', 'IN_SERVICE', 'IN_REPAIR', 'PENDING_DISPOSAL', 'DISPOSED', 'LOST'
    )),
    ADD CONSTRAINT ck_assets_disposed CHECK (
        (status = 'DISPOSED' AND retired_at IS NOT NULL)
        OR (status <> 'DISPOSED' AND retired_at IS NULL)
    ),
    ADD CONSTRAINT ck_assets_condition CHECK (
        condition IS NULL OR condition IN ('NEW', 'GOOD', 'FAIR', 'POOR')
    ),
    ADD CONSTRAINT ck_assets_life CHECK (
        useful_life_years IS NULL OR (useful_life_years > 0 AND useful_life_years <= 30)
    ),
    ADD CONSTRAINT ck_assets_warranty CHECK (
        warranty_end IS NULL OR warranty_start IS NULL OR warranty_end >= warranty_start
    ),
    ADD CONSTRAINT ck_assets_cost CHECK (purchase_cost IS NULL OR purchase_cost >= 0);

CREATE INDEX idx_assets_type ON assets (asset_type_id);
CREATE INDEX idx_assets_location ON assets (location_id);
CREATE INDEX idx_assets_warranty_end ON assets (warranty_end);
CREATE INDEX idx_assets_eol_on ON assets (eol_on);

CREATE TABLE asset_lifecycle_events (
    id           UUID         PRIMARY KEY,
    asset_id     UUID         NOT NULL REFERENCES assets (id),
    event_type   VARCHAR(40)  NOT NULL,
    occurred_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    actor_id     UUID         REFERENCES user_accounts (id),
    from_status  VARCHAR(20),
    to_status    VARCHAR(20),
    details      TEXT
);

CREATE INDEX idx_lifecycle_asset ON asset_lifecycle_events (asset_id, occurred_at DESC);

INSERT INTO asset_lifecycle_events (id, asset_id, event_type, occurred_at, to_status, details)
SELECT gen_random_uuid(), id, 'REGISTERED', created_at, status, 'Migrated from the Phase 1 register'
FROM assets;

CREATE OR REPLACE FUNCTION reject_lifecycle_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_OP = 'DELETE'
        AND current_setting('asset.allow_peripheral_delete', true) = 'on' THEN
        RETURN OLD;
    END IF;
    RAISE EXCEPTION 'Lifecycle history cannot be overwritten';
END;
$$;

CREATE TRIGGER trg_lifecycle_no_update
    BEFORE UPDATE ON asset_lifecycle_events
    FOR EACH ROW
    EXECUTE FUNCTION reject_lifecycle_mutation();

CREATE TRIGGER trg_lifecycle_no_delete
    BEFORE DELETE ON asset_lifecycle_events
    FOR EACH ROW
    EXECUTE FUNCTION reject_lifecycle_mutation();

CREATE TABLE maintenance_records (
    id                 UUID         PRIMARY KEY,
    asset_id           UUID         NOT NULL REFERENCES assets (id),
    kind               VARCHAR(20)  NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    previous_status    VARCHAR(20)  NOT NULL,
    summary            VARCHAR(300) NOT NULL,
    vendor             VARCHAR(150),
    cost               NUMERIC(12, 2),
    notes              TEXT,
    opened_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    closed_at          TIMESTAMPTZ,
    opened_by          UUID         NOT NULL REFERENCES user_accounts (id),
    closed_by          UUID         REFERENCES user_accounts (id),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_maintenance_kind CHECK (kind IN ('PREVENTIVE', 'CORRECTIVE')),
    CONSTRAINT ck_maintenance_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_maintenance_closed CHECK (
        (status = 'COMPLETED' AND closed_at IS NOT NULL AND closed_by IS NOT NULL)
        OR (status <> 'COMPLETED' AND closed_at IS NULL AND closed_by IS NULL)
    ),
    CONSTRAINT ck_maintenance_cost CHECK (cost IS NULL OR cost >= 0)
);

CREATE INDEX idx_maintenance_asset ON maintenance_records (asset_id, opened_at DESC);
CREATE INDEX idx_maintenance_status ON maintenance_records (status);

CREATE TABLE disposal_requests (
    id              UUID         PRIMARY KEY,
    asset_id        UUID         NOT NULL REFERENCES assets (id),
    reason          VARCHAR(500) NOT NULL,
    method          VARCHAR(20)  NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    requested_by    UUID         NOT NULL REFERENCES user_accounts (id),
    requested_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    reviewed_by     UUID         REFERENCES user_accounts (id),
    reviewed_at     TIMESTAMPTZ,
    completed_at    TIMESTAMPTZ,
    review_notes    VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_disposal_method CHECK (method IN ('SCRAP', 'DONATE', 'SELL', 'RETURN', 'RECYCLE')),
    CONSTRAINT ck_disposal_status CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'COMPLETED')),
    CONSTRAINT ck_disposal_review CHECK (
        (status = 'REQUESTED' AND reviewed_by IS NULL AND reviewed_at IS NULL AND completed_at IS NULL)
        OR (status = 'REJECTED' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL AND completed_at IS NULL)
        OR (status = 'APPROVED' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL AND completed_at IS NULL)
        OR (status = 'COMPLETED' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL AND completed_at IS NOT NULL)
    )
);

CREATE UNIQUE INDEX uq_disposal_open_asset
    ON disposal_requests (asset_id)
    WHERE status IN ('REQUESTED', 'APPROVED');

CREATE INDEX idx_disposal_status ON disposal_requests (status, requested_at DESC);

CREATE TABLE notification_settings (
    id                    UUID         PRIMARY KEY,
    eol_lead_days         VARCHAR(80)  NOT NULL,
    warranty_lead_days    VARCHAR(80)  NOT NULL,
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

INSERT INTO notification_settings (id, eol_lead_days, warranty_lead_days)
VALUES (gen_random_uuid(), '180,90,30,0', '90,30');

CREATE TABLE notifications (
    id              UUID         PRIMARY KEY,
    recipient_id    UUID         NOT NULL REFERENCES user_accounts (id),
    asset_id        UUID         REFERENCES assets (id),
    notice_type     VARCHAR(40)  NOT NULL,
    threshold_days  INTEGER      NOT NULL,
    title           VARCHAR(200) NOT NULL,
    body            VARCHAR(500) NOT NULL,
    read_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT ck_notifications_type CHECK (notice_type IN ('EOL', 'WARRANTY'))
);

CREATE UNIQUE INDEX uq_notifications_once
    ON notifications (recipient_id, asset_id, notice_type, threshold_days);

CREATE INDEX idx_notifications_recipient ON notifications (recipient_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications (recipient_id) WHERE read_at IS NULL;
