CREATE TABLE settlement_evidence_types (
    code VARCHAR(24) PRIMARY KEY,
    keep_original BOOLEAN NOT NULL
);

INSERT INTO settlement_evidence_types (code, keep_original) VALUES
    ('CORPORATE_CARD', false), ('CASH_RECEIPT', false), ('ELECTRONIC_INVOICE', false),
    ('PAPER_INVOICE', true), ('SIMPLE_RECEIPT', true), ('PERSONAL_CARD', true), ('OTHER', true);

CREATE TABLE settlement_receipts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id BIGINT NOT NULL REFERENCES users(id),
    used_on DATE NOT NULL,
    merchant VARCHAR(100) NOT NULL,
    business_no VARCHAR(10),
    supply_amount BIGINT NOT NULL CHECK (supply_amount >= 0),
    tax_amount BIGINT NOT NULL CHECK (tax_amount >= 0),
    total_amount BIGINT GENERATED ALWAYS AS (supply_amount + tax_amount) STORED CHECK (total_amount > 0),
    account_name VARCHAR(50) NOT NULL,
    purpose VARCHAR(300) NOT NULL,
    pay_method VARCHAR(20) NOT NULL CHECK (pay_method IN ('CORPORATE_CARD', 'BANK_TRANSFER', 'CASH', 'PERSONAL_CARD', 'OTHER')),
    evidence_type VARCHAR(24) NOT NULL REFERENCES settlement_evidence_types(code),
    photo BYTEA NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_settlement_receipts_owner_day ON settlement_receipts(owner_id, used_on DESC, id DESC);
CREATE INDEX ix_settlement_receipts_candidate ON settlement_receipts(total_amount, used_on);

CREATE TABLE settlement_sources (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind VARCHAR(8) NOT NULL CHECK (kind IN ('BANK', 'CARD')),
    name VARCHAR(80) NOT NULL,
    UNIQUE (kind, name)
);

CREATE TABLE settlement_import_mappings (
    source_id BIGINT PRIMARY KEY REFERENCES settlement_sources(id),
    header_row INTEGER NOT NULL CHECK (header_row >= 1),
    date_column INTEGER NOT NULL CHECK (date_column >= 0),
    description_column INTEGER NOT NULL CHECK (description_column >= 0),
    debit_column INTEGER NOT NULL CHECK (debit_column >= 0),
    credit_column INTEGER CHECK (credit_column >= 0),
    reference_column INTEGER CHECK (reference_column >= 0),
    credit_positive BOOLEAN NOT NULL
);

CREATE TABLE settlement_imports (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id BIGINT NOT NULL REFERENCES settlement_sources(id),
    imported_by BIGINT NOT NULL REFERENCES users(id),
    file_name VARCHAR(255) NOT NULL,
    file_hash VARCHAR(64) NOT NULL,
    original_file BYTEA NOT NULL,
    imported_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (source_id, file_hash),
    UNIQUE (id, source_id)
);

CREATE TABLE settlement_transactions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id BIGINT NOT NULL,
    import_id BIGINT NOT NULL,
    occurred_at TIMESTAMP NOT NULL,
    description VARCHAR(300) NOT NULL,
    debit BIGINT NOT NULL CHECK (debit >= 0),
    credit BIGINT NOT NULL CHECK (credit >= 0),
    row_key VARCHAR(64) NOT NULL,
    occurrence INTEGER NOT NULL CHECK (occurrence >= 1),
    category VARCHAR(16) NOT NULL CHECK (category IN ('BANK_REVIEW', 'EXPENSE', 'CARD_PAYMENT', 'CARD_REFUND', 'DEPOSIT')),
    evidence_status VARCHAR(16) NOT NULL CHECK (evidence_status IN ('UNREVIEWED', 'MATCHED', 'MISSING', 'NOT_REQUIRED')),
    receipt_id BIGINT UNIQUE REFERENCES settlement_receipts(id),
    reviewed_by BIGINT REFERENCES users(id),
    reviewed_at TIMESTAMPTZ,
    FOREIGN KEY (import_id, source_id) REFERENCES settlement_imports(id, source_id),
    UNIQUE (source_id, row_key, occurrence),
    CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0)),
    CHECK ((evidence_status = 'MATCHED') = (receipt_id IS NOT NULL)),
    CHECK (category = 'EXPENSE' OR evidence_status IN ('UNREVIEWED', 'NOT_REQUIRED'))
);

CREATE INDEX ix_settlement_transactions_month ON settlement_transactions(occurred_at DESC, id DESC);
