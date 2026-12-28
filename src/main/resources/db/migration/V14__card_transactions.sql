-- 카드사에서 받은 명세서 파일. 원본은 files 폴더에 그대로 두고 지우지 않는다.
CREATE TABLE card_statements (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    issuer          VARCHAR(30)  NOT NULL,
    original_name   VARCHAR(255) NOT NULL,
    stored_name     VARCHAR(60)  NOT NULL,
    sha256          CHAR(64)     NOT NULL,
    status          VARCHAR(10)  NOT NULL DEFAULT 'PREVIEW' CHECK (status IN ('PREVIEW', 'IMPORTED', 'CANCELED')),
    mapping         JSONB        NOT NULL,           -- 어느 열이 사용일이고 금액인지
    declared_total  BIGINT,                          -- 명세서에 적힌 합계. 담당자가 입력한다
    imported_total  BIGINT,
    imported_count  INTEGER,
    skip_reason     VARCHAR(500),                    -- 오류가 있는 행을 빼고 등록한 이유
    uploaded_by     BIGINT       NOT NULL REFERENCES users (id),
    uploaded_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    imported_at     TIMESTAMPTZ
);
-- 같은 파일을 동시에 두 번 등록하지 못한다
CREATE UNIQUE INDEX ux_card_statements_imported ON card_statements (sha256) WHERE status = 'IMPORTED';

CREATE TABLE card_statement_rows (
    statement_id  BIGINT       NOT NULL REFERENCES card_statements (id),
    row_no        INTEGER      NOT NULL,             -- 파일에서 몇 번째 줄인지
    cells         JSONB        NOT NULL,
    result        VARCHAR(10)  CHECK (result IN ('OK', 'DUPLICATE', 'ERROR', 'SKIP')),
    message       VARCHAR(300),
    PRIMARY KEY (statement_id, row_no)
);

-- 카드사마다 마지막으로 쓴 열 설정
CREATE TABLE statement_formats (
    issuer      VARCHAR(30)  PRIMARY KEY,
    mapping     JSONB        NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 카드 이용내역. 명세서에 없는 값은 만들지 않고 NULL로 둔다.
CREATE TABLE card_transactions (
    id               BIGINT        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    card_id          BIGINT        NOT NULL REFERENCES corporate_cards (id),
    statement_id     BIGINT        NOT NULL REFERENCES card_statements (id),
    row_no           INTEGER       NOT NULL,
    used_on          DATE          NOT NULL,
    approval_no      VARCHAR(30),
    kind             VARCHAR(15)   NOT NULL CHECK (kind IN ('APPROVAL', 'CANCEL', 'PARTIAL_CANCEL')),
    original_id      BIGINT        REFERENCES card_transactions (id),   -- 취소라면 처음 승인된 거래
    merchant_name    VARCHAR(100),
    business_no      VARCHAR(12),
    amount           BIGINT        NOT NULL,                            -- 원화. 취소는 음수다
    supply_amount    BIGINT,
    vat_amount       BIGINT,
    vat_source       VARCHAR(10)   CHECK (vat_source IN ('STATEMENT', 'MANUAL')),
    currency         VARCHAR(3),
    foreign_amount   NUMERIC(15,2),
    user_id          BIGINT        REFERENCES users (id),               -- 실제로 쓴 사람. 공용카드는 비어 있을 수 있다
    purpose          VARCHAR(200),
    vendor_name      VARCHAR(100),
    account_name     VARCHAR(50),
    evidence_status  VARCHAR(15)   NOT NULL DEFAULT 'NONE'
                     CHECK (evidence_status IN ('NONE', 'SUBMITTED', 'NEEDS_REVIEW', 'SUPPLEMENT', 'LOST', 'REVIEWED')),
    lost_reason      VARCHAR(500),
    proof_status     VARCHAR(15)   NOT NULL DEFAULT 'UNKNOWN'           -- 세법상 적격증빙인지. 사람만 바꾼다
                     CHECK (proof_status IN ('UNKNOWN', 'QUALIFIED', 'NOT_QUALIFIED', 'ASK_TAX_OFFICE')),
    vat_status       VARCHAR(15)   NOT NULL DEFAULT 'UNKNOWN'
                     CHECK (vat_status IN ('UNKNOWN', 'DEDUCTIBLE', 'NON_DEDUCTIBLE')),
    dedupe_key       VARCHAR(250)  NOT NULL UNIQUE,                     -- 같은 거래를 두 번 등록하지 못한다
    version          INTEGER       NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    UNIQUE (statement_id, row_no),
    CHECK ((kind = 'APPROVAL' AND amount > 0) OR (kind <> 'APPROVAL' AND amount < 0))
);
CREATE INDEX ix_card_transactions_month ON card_transactions (used_on, id);
CREATE INDEX ix_card_transactions_user ON card_transactions (user_id, used_on);
CREATE INDEX ix_card_transactions_original ON card_transactions (original_id);
CREATE INDEX ix_card_transactions_approval ON card_transactions (card_id, approval_no);