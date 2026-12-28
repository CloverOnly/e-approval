-- 카드 내역과 대체전표의 연결. 풀린 연결도 이력으로 남긴다.
CREATE TABLE card_voucher_links (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id  BIGINT       NOT NULL REFERENCES card_transactions (id),
    document_id     BIGINT       NOT NULL REFERENCES documents (id),
    payable_account VARCHAR(50)  NOT NULL,           -- 만들 때 쓴 카드 채무 계정. 설정이 바뀌어도 이 계정으로 금액을 맞춰 본다
    released_at     TIMESTAMPTZ,
    release_reason  VARCHAR(500)
);
-- 한 거래로 전표를 두 번 만들지 못한다. 동시에 눌러도 DB가 막는다.
CREATE UNIQUE INDEX ux_card_voucher_links_active ON card_voucher_links (transaction_id) WHERE released_at IS NULL;
CREATE INDEX ix_card_voucher_links_document ON card_voucher_links (document_id);

-- 승인된 전표를 취소하는 전표(차변과 대변을 뒤집은 것). 승인되면 원래 전표의 연결이 풀린다.
CREATE TABLE card_voucher_reversals (
    document_id           BIGINT       PRIMARY KEY REFERENCES documents (id),
    original_document_id  BIGINT       NOT NULL REFERENCES documents (id),
    reason                VARCHAR(500) NOT NULL,
    discarded_at          TIMESTAMPTZ                -- 올리기 전에 버린 초안
);
CREATE UNIQUE INDEX ux_card_voucher_reversals_original ON card_voucher_reversals (original_document_id) WHERE discarded_at IS NULL;

-- 카드대금이 통장에서 나갈 때의 전표. 비용이 아니라 카드 채무를 없앤다.
CREATE TABLE card_payments (
    id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    issuer       VARCHAR(30)  NOT NULL,
    paid_on      DATE         NOT NULL,
    amount       BIGINT       NOT NULL CHECK (amount > 0),
    payable_account VARCHAR(50) NOT NULL,
    document_id  BIGINT       NOT NULL UNIQUE REFERENCES documents (id),
    created_by   BIGINT       NOT NULL REFERENCES users (id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    discarded_at TIMESTAMPTZ
);