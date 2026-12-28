-- 영수증과 소명자료. transaction_id가 비어 있으면 명세서보다 먼저 올린 영수증이다.
-- 지워도 표시만 하고 파일과 행은 남긴다.
CREATE TABLE evidences (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_id        BIGINT       NOT NULL REFERENCES users (id),
    transaction_id  BIGINT       REFERENCES card_transactions (id),
    kind            VARCHAR(15)  NOT NULL CHECK (kind IN ('CARD_SLIP', 'TAX_INVOICE', 'CASH_RECEIPT', 'SIMPLE', 'STATEMENT', 'OTHER')),
    used_on         DATE,
    approval_no     VARCHAR(30),
    merchant_name   VARCHAR(100),
    amount          BIGINT       CHECK (amount > 0),
    purpose         VARCHAR(200),
    original_name   VARCHAR(255) NOT NULL,
    stored_name     VARCHAR(60)  NOT NULL,
    content_type    VARCHAR(30)  NOT NULL CHECK (content_type IN ('image/jpeg', 'application/pdf')),
    size_bytes      BIGINT       NOT NULL,
    sha256          CHAR(64)     NOT NULL,
    match_type      VARCHAR(10)  CHECK (match_type IN ('DIRECT', 'AUTO', 'MANUAL')),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    removed_at      TIMESTAMPTZ,
    removed_by      BIGINT       REFERENCES users (id),
    remove_reason   VARCHAR(500),
    CHECK ((transaction_id IS NULL) = (match_type IS NULL))
);
CREATE INDEX ix_evidences_transaction ON evidences (transaction_id) WHERE removed_at IS NULL;
CREATE INDEX ix_evidences_waiting ON evidences (owner_id) WHERE transaction_id IS NULL AND removed_at IS NULL;

-- 직원에게 보낸 제출 요청과 보완 요청. 다시 올리거나 분실 사유를 쓰면 처리된 것으로 본다.
CREATE TABLE evidence_requests (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id  BIGINT       NOT NULL REFERENCES card_transactions (id),
    kind            VARCHAR(10)  NOT NULL CHECK (kind IN ('SUBMIT', 'SUPPLEMENT')),
    message         VARCHAR(500),
    requested_by    BIGINT       NOT NULL REFERENCES users (id),
    requested_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    resolved_at     TIMESTAMPTZ
);
CREATE UNIQUE INDEX ux_evidence_requests_open ON evidence_requests (transaction_id) WHERE resolved_at IS NULL;