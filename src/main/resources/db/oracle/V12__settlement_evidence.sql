CREATE TABLE settlement_evidence_types (
    code VARCHAR2(24 CHAR) PRIMARY KEY,
    keep_original NUMBER(1) NOT NULL CHECK (keep_original IN (0, 1))
);

INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('CORPORATE_CARD', 0);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('CASH_RECEIPT', 0);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('ELECTRONIC_INVOICE', 0);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('PAPER_INVOICE', 1);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('SIMPLE_RECEIPT', 1);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('PERSONAL_CARD', 1);
INSERT INTO settlement_evidence_types (code, keep_original) VALUES ('OTHER', 1);

CREATE TABLE settlement_receipts (
    id NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id NUMBER(19) NOT NULL REFERENCES users(id),
    used_on DATE NOT NULL,
    merchant VARCHAR2(100 CHAR) NOT NULL,
    business_no VARCHAR2(10 CHAR),
    supply_amount NUMBER(19) NOT NULL CHECK (supply_amount >= 0),
    tax_amount NUMBER(19) NOT NULL CHECK (tax_amount >= 0),
    total_amount GENERATED ALWAYS AS (supply_amount + tax_amount) VIRTUAL CHECK (total_amount > 0),
    account_name VARCHAR2(50 CHAR) NOT NULL,
    purpose VARCHAR2(300 CHAR) NOT NULL,
    pay_method VARCHAR2(20 CHAR) NOT NULL CHECK (pay_method IN ('CORPORATE_CARD', 'BANK_TRANSFER', 'CASH', 'PERSONAL_CARD', 'OTHER')),
    evidence_type VARCHAR2(24 CHAR) NOT NULL REFERENCES settlement_evidence_types(code),
    photo BLOB NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE INDEX ix_settlement_receipts_owner_day ON settlement_receipts(owner_id, used_on DESC, id DESC);
CREATE INDEX ix_settlement_receipts_candidate ON settlement_receipts(total_amount, used_on);

CREATE TABLE settlement_sources (
    id NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    kind VARCHAR2(8 CHAR) NOT NULL CHECK (kind IN ('BANK', 'CARD')),
    name VARCHAR2(80 CHAR) NOT NULL,
    UNIQUE (kind, name)
);

CREATE TABLE settlement_import_mappings (
    source_id NUMBER(19) PRIMARY KEY REFERENCES settlement_sources(id),
    header_row NUMBER(10) NOT NULL CHECK (header_row >= 1),
    date_column NUMBER(10) NOT NULL CHECK (date_column >= 0),
    description_column NUMBER(10) NOT NULL CHECK (description_column >= 0),
    debit_column NUMBER(10) NOT NULL CHECK (debit_column >= 0),
    credit_column NUMBER(10) CHECK (credit_column >= 0),
    reference_column NUMBER(10) CHECK (reference_column >= 0),
    credit_positive NUMBER(1) NOT NULL CHECK (credit_positive IN (0, 1))
);

CREATE TABLE settlement_imports (
    id NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id NUMBER(19) NOT NULL REFERENCES settlement_sources(id),
    imported_by NUMBER(19) NOT NULL REFERENCES users(id),
    file_name VARCHAR2(255 CHAR) NOT NULL,
    file_hash VARCHAR2(64 CHAR) NOT NULL,
    original_file BLOB NOT NULL,
    imported_at TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UNIQUE (source_id, file_hash),
    UNIQUE (id, source_id)
);

CREATE TABLE settlement_transactions (
    id NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id NUMBER(19) NOT NULL,
    import_id NUMBER(19) NOT NULL,
    occurred_at TIMESTAMP NOT NULL,
    description VARCHAR2(300 CHAR) NOT NULL,
    debit NUMBER(19) NOT NULL CHECK (debit >= 0),
    credit NUMBER(19) NOT NULL CHECK (credit >= 0),
    row_key VARCHAR2(64 CHAR) NOT NULL,
    occurrence NUMBER(10) NOT NULL CHECK (occurrence >= 1),
    category VARCHAR2(16 CHAR) NOT NULL CHECK (category IN ('BANK_REVIEW', 'EXPENSE', 'CARD_PAYMENT', 'CARD_REFUND', 'DEPOSIT')),
    evidence_status VARCHAR2(16 CHAR) NOT NULL CHECK (evidence_status IN ('UNREVIEWED', 'MATCHED', 'MISSING', 'NOT_REQUIRED')),
    receipt_id NUMBER(19) UNIQUE REFERENCES settlement_receipts(id),
    reviewed_by NUMBER(19) REFERENCES users(id),
    reviewed_at TIMESTAMP(6) WITH TIME ZONE,
    FOREIGN KEY (import_id, source_id) REFERENCES settlement_imports(id, source_id),
    UNIQUE (source_id, row_key, occurrence),
    CHECK ((debit > 0 AND credit = 0) OR (credit > 0 AND debit = 0)),
    CHECK ((evidence_status = 'MATCHED' AND receipt_id IS NOT NULL) OR (evidence_status <> 'MATCHED' AND receipt_id IS NULL)),
    CHECK (category = 'EXPENSE' OR evidence_status IN ('UNREVIEWED', 'NOT_REQUIRED'))
);

CREATE INDEX ix_settlement_transactions_month ON settlement_transactions(occurred_at DESC, id DESC);
