CREATE TABLE app_user (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE customer (
    id         BIGSERIAL PRIMARY KEY,
    full_name  VARCHAR(160) NOT NULL,
    phone      VARCHAR(30)  NOT NULL,
    email      VARCHAR(160),
    tax_id     VARCHAR(20),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_customer_name ON customer (lower(full_name));

CREATE TABLE vehicle (
    id          BIGSERIAL PRIMARY KEY,
    customer_id BIGINT      NOT NULL REFERENCES customer (id),
    plate       VARCHAR(15) NOT NULL UNIQUE,
    make        VARCHAR(60) NOT NULL,
    model       VARCHAR(60) NOT NULL,
    model_year  INT,
    vin         VARCHAR(17)
);
CREATE INDEX idx_vehicle_customer ON vehicle (customer_id);

CREATE TABLE appointment (
    id           BIGSERIAL PRIMARY KEY,
    vehicle_id   BIGINT       NOT NULL REFERENCES vehicle (id),
    starts_at    TIMESTAMPTZ  NOT NULL,
    ends_at      TIMESTAMPTZ  NOT NULL,
    service_type VARCHAR(40)  NOT NULL,
    notes        VARCHAR(1000),
    status       VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT chk_appointment_range CHECK (ends_at > starts_at)
);
CREATE INDEX idx_appointment_range ON appointment (starts_at, ends_at);

CREATE TABLE part (
    id             BIGSERIAL PRIMARY KEY,
    sku            VARCHAR(40)    NOT NULL,
    -- Normalised SKU (no spaces, dots or dashes) used for uniqueness and matching.
    sku_key        VARCHAR(40)    NOT NULL UNIQUE,
    name           VARCHAR(160)   NOT NULL,
    stock_quantity NUMERIC(10, 2) NOT NULL DEFAULT 0,
    min_stock      NUMERIC(10, 2) NOT NULL DEFAULT 0,
    unit_cost      NUMERIC(12, 2) NOT NULL,
    sale_price     NUMERIC(12, 2) NOT NULL,
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT chk_part_stock CHECK (stock_quantity >= 0)
);

CREATE TABLE invoice_sequence (
    year       INT PRIMARY KEY,
    last_value INT NOT NULL
);

CREATE TABLE invoice (
    id             BIGSERIAL PRIMARY KEY,
    number         VARCHAR(20)    NOT NULL UNIQUE,
    fiscal_year    INT            NOT NULL,
    sequence       INT            NOT NULL,
    appointment_id BIGINT UNIQUE REFERENCES appointment (id),
    customer_id    BIGINT         NOT NULL REFERENCES customer (id),
    issued_on      DATE           NOT NULL,
    subtotal       NUMERIC(12, 2) NOT NULL,
    vat_rate       NUMERIC(5, 4)  NOT NULL,
    vat_amount     NUMERIC(12, 2) NOT NULL,
    total          NUMERIC(12, 2) NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    paid_at        TIMESTAMPTZ,
    CONSTRAINT uq_invoice_year_sequence UNIQUE (fiscal_year, sequence)
);

CREATE TABLE invoice_line (
    id          BIGSERIAL PRIMARY KEY,
    invoice_id  BIGINT         NOT NULL REFERENCES invoice (id) ON DELETE CASCADE,
    position    INT            NOT NULL,
    kind        VARCHAR(10)    NOT NULL,
    part_id     BIGINT REFERENCES part (id),
    description VARCHAR(200)   NOT NULL,
    quantity    NUMERIC(10, 2) NOT NULL,
    unit_price  NUMERIC(12, 2) NOT NULL,
    line_total  NUMERIC(12, 2) NOT NULL
);

CREATE TABLE delivery_note (
    id                  BIGSERIAL PRIMARY KEY,
    supplier_name       VARCHAR(160),
    supplier_tax_id     VARCHAR(20),
    note_number         VARCHAR(40),
    note_date           DATE,
    status              VARCHAR(20)  NOT NULL,
    extraction_provider VARCHAR(40)  NOT NULL,
    source_filename     VARCHAR(200),
    warnings            VARCHAR(2000),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    confirmed_at        TIMESTAMPTZ,
    confirmed_by        VARCHAR(160),
    version             BIGINT       NOT NULL DEFAULT 0
);
-- A supplier's delivery note can only be booked into stock once.
CREATE UNIQUE INDEX uq_delivery_note_confirmed
    ON delivery_note (supplier_tax_id, note_number)
    WHERE status = 'CONFIRMED';

CREATE TABLE delivery_note_line (
    id               BIGSERIAL PRIMARY KEY,
    delivery_note_id BIGINT         NOT NULL REFERENCES delivery_note (id) ON DELETE CASCADE,
    position         INT            NOT NULL,
    supplier_sku     VARCHAR(40),
    description      VARCHAR(200)   NOT NULL,
    quantity         NUMERIC(10, 2) NOT NULL,
    unit_price       NUMERIC(12, 2) NOT NULL,
    matched_part_id  BIGINT REFERENCES part (id),
    match_method     VARCHAR(20)    NOT NULL,
    match_confidence NUMERIC(4, 3)  NOT NULL DEFAULT 0
);
