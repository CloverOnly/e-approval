-- 카드사에서 받은 명세서 파일. 원본은 files 폴더에 그대로 두고 지우지 않는다.
CREATE TABLE card_statements (
    id              NUMBER(19)       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    issuer          VARCHAR2(30 CHAR)  NOT NULL,
    original_name   VARCHAR2(255 CHAR) NOT NULL,
    stored_name     VARCHAR2(60 CHAR)  NOT NULL,
    sha256          CHAR(64)     NOT NULL,
    status          VARCHAR2(10 CHAR)  DEFAULT 'PREVIEW' NOT NULL CHECK (status IN ('PREVIEW', 'IMPORTED', 'CANCELED')),
    mapping         CLOB        NOT NULL,           -- 어느 열이 사용일이고 금액인지
    declared_total  NUMBER(19),                          -- 명세서에 적힌 합계. 담당자가 입력한다
    imported_total  NUMBER(19),
    imported_count  NUMBER(10),
    skip_reason     VARCHAR2(500 CHAR),                    -- 오류가 있는 행을 빼고 등록한 이유
    uploaded_by     NUMBER(19)       NOT NULL REFERENCES users (id),
    uploaded_at     TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL,
    imported_at     TIMESTAMP(6) WITH TIME ZONE
);
-- 같은 파일을 동시에 두 번 등록하지 못한다
CREATE UNIQUE INDEX ux_card_statements_imported ON card_statements (CASE WHEN status = 'IMPORTED' THEN sha256 END);

CREATE TABLE card_statement_rows (
    statement_id  NUMBER(19)       NOT NULL REFERENCES card_statements (id),
    row_no        NUMBER(10)      NOT NULL,             -- 파일에서 몇 번째 줄인지
    cells         CLOB        NOT NULL,
    result        VARCHAR2(10 CHAR)  CHECK (result IN ('OK', 'DUPLICATE', 'ERROR', 'SKIP')),
    message       VARCHAR2(300 CHAR),
    PRIMARY KEY (statement_id, row_no)
);

-- 카드사마다 마지막으로 쓴 열 설정
CREATE TABLE statement_formats (
    issuer      VARCHAR2(30 CHAR)  PRIMARY KEY,
    mapping     CLOB        NOT NULL,
    updated_at  TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);

-- 카드 이용내역. 명세서에 없는 값은 만들지 않고 NULL로 둔다.
CREATE TABLE card_transactions (
    id               NUMBER(19)        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    card_id          NUMBER(19)        NOT NULL REFERENCES corporate_cards (id),
    statement_id     NUMBER(19)        NOT NULL REFERENCES card_statements (id),
    row_no           NUMBER(10)       NOT NULL,
    used_on          DATE          NOT NULL,
    approval_no      VARCHAR2(30 CHAR),
    kind             VARCHAR2(15 CHAR)   NOT NULL CHECK (kind IN ('APPROVAL', 'CANCEL', 'PARTIAL_CANCEL')),
    original_id      NUMBER(19)        REFERENCES card_transactions (id),   -- 취소라면 처음 승인된 거래
    merchant_name    VARCHAR2(100 CHAR),
    business_no      VARCHAR2(12 CHAR),
    amount           NUMBER(19)        NOT NULL,                            -- 원화. 취소는 음수다
    supply_amount    NUMBER(19),
    vat_amount       NUMBER(19),
    vat_source       VARCHAR2(10 CHAR)   CHECK (vat_source IN ('STATEMENT', 'MANUAL')),
    currency         VARCHAR2(3 CHAR),
    foreign_amount   NUMBER(15,2),
    user_id          NUMBER(19)        REFERENCES users (id),               -- 실제로 쓴 사람. 공용카드는 비어 있을 수 있다
    purpose          VARCHAR2(200 CHAR),
    vendor_name      VARCHAR2(100 CHAR),
    account_name     VARCHAR2(50 CHAR),
    evidence_status  VARCHAR2(15 CHAR)   DEFAULT 'NONE' NOT NULL
                     CHECK (evidence_status IN ('NONE', 'SUBMITTED', 'NEEDS_REVIEW', 'SUPPLEMENT', 'LOST', 'REVIEWED')),
    lost_reason      VARCHAR2(500 CHAR),
    proof_status     VARCHAR2(15 CHAR)   DEFAULT 'UNKNOWN' NOT NULL           -- 세법상 적격증빙인지. 사람만 바꾼다
                     CHECK (proof_status IN ('UNKNOWN', 'QUALIFIED', 'NOT_QUALIFIED', 'ASK_TAX_OFFICE')),
    vat_status       VARCHAR2(15 CHAR)   DEFAULT 'UNKNOWN' NOT NULL
                     CHECK (vat_status IN ('UNKNOWN', 'DEDUCTIBLE', 'NON_DEDUCTIBLE')),
    dedupe_key       VARCHAR2(250 CHAR)  NOT NULL UNIQUE,                     -- 같은 거래를 두 번 등록하지 못한다
    version          NUMBER(10)       DEFAULT 0 NOT NULL,
    created_at       TIMESTAMP(6) WITH TIME ZONE   DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UNIQUE (statement_id, row_no),
    CHECK ((kind = 'APPROVAL' AND amount > 0) OR (kind <> 'APPROVAL' AND amount < 0))
);
CREATE INDEX ix_card_transactions_month ON card_transactions (used_on, id);
CREATE INDEX ix_card_transactions_user ON card_transactions (user_id, used_on);
CREATE INDEX ix_card_transactions_original ON card_transactions (original_id);
CREATE INDEX ix_card_transactions_approval ON card_transactions (card_id, approval_no);