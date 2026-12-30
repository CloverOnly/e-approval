-- 영수증과 소명자료. transaction_id가 비어 있으면 명세서보다 먼저 올린 영수증이다.
-- 지워도 표시만 하고 파일과 행은 남긴다.
CREATE TABLE evidences (
    id              NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id        NUMBER(19)       NOT NULL REFERENCES users (id),
    transaction_id  NUMBER(19)       REFERENCES card_transactions (id),
    kind            VARCHAR2(15 CHAR)  NOT NULL CHECK (kind IN ('CARD_SLIP', 'TAX_INVOICE', 'CASH_RECEIPT', 'SIMPLE', 'STATEMENT', 'OTHER')),
    used_on         DATE,
    approval_no     VARCHAR2(30 CHAR),
    merchant_name   VARCHAR2(100 CHAR),
    amount          NUMBER(19)       CHECK (amount > 0),
    purpose         VARCHAR2(200 CHAR),
    original_name   VARCHAR2(255 CHAR) NOT NULL,
    stored_name     VARCHAR2(60 CHAR)  NOT NULL,
    content_type    VARCHAR2(30 CHAR)  NOT NULL CHECK (content_type IN ('image/jpeg', 'application/pdf')),
    size_bytes      NUMBER(19)       NOT NULL,
    sha256          CHAR(64)     NOT NULL,
    match_type      VARCHAR2(10 CHAR)  CHECK (match_type IN ('DIRECT', 'AUTO', 'MANUAL')),
    created_at      TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL,
    removed_at      TIMESTAMP(6) WITH TIME ZONE,
    removed_by      NUMBER(19)       REFERENCES users (id),
    remove_reason   VARCHAR2(500 CHAR),
    CHECK ((transaction_id IS NULL AND match_type IS NULL) OR (transaction_id IS NOT NULL AND match_type IS NOT NULL))
);
CREATE INDEX ix_evidences_transaction ON evidences (transaction_id, removed_at);
CREATE INDEX ix_evidences_waiting ON evidences (owner_id, transaction_id, removed_at);

-- 직원에게 보낸 제출 요청과 보완 요청. 다시 올리거나 분실 사유를 쓰면 처리된 것으로 본다.
CREATE TABLE evidence_requests (
    id              NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id  NUMBER(19)       NOT NULL REFERENCES card_transactions (id),
    kind            VARCHAR2(10 CHAR)  NOT NULL CHECK (kind IN ('SUBMIT', 'SUPPLEMENT')),
    message         VARCHAR2(500 CHAR),
    requested_by    NUMBER(19)       NOT NULL REFERENCES users (id),
    requested_at    TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL,
    resolved_at     TIMESTAMP(6) WITH TIME ZONE
);
CREATE UNIQUE INDEX ux_evidence_requests_open ON evidence_requests (CASE WHEN resolved_at IS NULL THEN transaction_id END);