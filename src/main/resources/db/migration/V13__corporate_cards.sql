-- 회계 담당 권한. 카드 내역과 증빙은 이 권한이 있는 사람만 전체를 본다.
ALTER TABLE user_roles DROP CONSTRAINT user_roles_role_check;
ALTER TABLE user_roles ADD CONSTRAINT user_roles_role_check
    CHECK (role IN ('STAFF', 'CEO', 'ADMIN', 'RECEIVER', 'ACCOUNTANT'));

-- 법인카드. 전체 카드번호, 유효기간, CVC는 저장할 칸을 만들지 않는다.
CREATE TABLE corporate_cards (
    id          BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    issuer      VARCHAR(30)  NOT NULL,
    card_name   VARCHAR(50)  NOT NULL,
    last4       CHAR(4)      NOT NULL CHECK (last4 ~ '^[0-9]{4}$'),
    card_type   VARCHAR(10)  NOT NULL CHECK (card_type IN ('PERSONAL', 'SHARED')),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    issued_on   DATE,
    memo        VARCHAR(500),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (issuer, last4)
);

-- 담당 직원 이력. 명세서를 올리면 사용일의 담당자를 찾는다. ended_on은 담당한 마지막 날이다.
CREATE TABLE corporate_card_holders (
    id          BIGINT  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    card_id     BIGINT  NOT NULL REFERENCES corporate_cards (id),
    user_id     BIGINT  NOT NULL REFERENCES users (id),
    started_on  DATE    NOT NULL,
    ended_on    DATE,
    CHECK (ended_on >= started_on)
);
CREATE INDEX ix_corporate_card_holders_card ON corporate_card_holders (card_id, started_on);
CREATE UNIQUE INDEX ux_corporate_card_holders_now ON corporate_card_holders (card_id) WHERE ended_on IS NULL;

-- 문서가 아닌 회계 자료의 처리 기록. 문서의 기록은 전처럼 audit_logs에 남긴다.
CREATE TABLE accounting_audit_logs (
    id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_type  VARCHAR(20)  NOT NULL,
    entity_id    BIGINT       NOT NULL,
    user_id      BIGINT       NOT NULL REFERENCES users (id),
    action       VARCHAR(50)  NOT NULL,
    before_data  JSONB,
    after_data   JSONB,
    reason       VARCHAR(500),
    ip           VARCHAR(45),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_accounting_audit_logs_entity ON accounting_audit_logs (entity_type, entity_id, id);

-- 처리 기록은 추가만 할 수 있다. 코드에 실수가 있어도 DB가 막는다.
CREATE FUNCTION forbid_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% 기록은 고치거나 지울 수 없습니다.', TG_TABLE_NAME;
END $$;
CREATE TRIGGER accounting_audit_logs_append_only BEFORE UPDATE OR DELETE ON accounting_audit_logs
    FOR EACH ROW EXECUTE FUNCTION forbid_change();

-- 회계 담당자가 정하는 값. 정하지 않은 값은 행이 없다.
CREATE TABLE accounting_settings (
    setting_key    VARCHAR(30)  PRIMARY KEY,
    setting_value  VARCHAR(100) NOT NULL
);

-- 계정과목마다 담당자가 정한 부가세 공제 기본값. 시스템이 미리 정해 두지 않는다.
CREATE TABLE account_tax_defaults (
    account_name  VARCHAR(50) PRIMARY KEY,
    vat_status    VARCHAR(15) NOT NULL CHECK (vat_status IN ('DEDUCTIBLE', 'NON_DEDUCTIBLE'))
);