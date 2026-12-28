-- 문서 5종, 첨부 사진, 서명, 승인 기록에 필요한 테이블을 추가한다.

-- 관리자가 정해 준 비밀번호는 첫 로그인 때 본인이 바꾸게 한다
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE user_signatures (
    user_id      BIGINT       PRIMARY KEY REFERENCES users (id),
    stored_name  VARCHAR(60)  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

ALTER TABLE documents ADD COLUMN title VARCHAR(300) NOT NULL DEFAULT '';        -- 문서함에 보여줄 한 줄 요약
ALTER TABLE documents ADD COLUMN applicant_signature VARCHAR(60);               -- 상신할 때의 서명 파일

-- 임시저장은 다 채우지 않아도 되므로 필수 검사는 상신할 때 서버에서 한다
ALTER TABLE trip_details ALTER COLUMN start_date DROP NOT NULL;
ALTER TABLE trip_details ALTER COLUMN end_date DROP NOT NULL;
ALTER TABLE trip_details ALTER COLUMN destination DROP NOT NULL;
ALTER TABLE trip_details ALTER COLUMN purpose DROP NOT NULL;
ALTER TABLE trip_expenses ALTER COLUMN item_name DROP NOT NULL;
ALTER TABLE trip_expenses ALTER COLUMN amount DROP NOT NULL;

CREATE TABLE leave_details (
    document_id   BIGINT       PRIMARY KEY REFERENCES documents (id),
    kind          VARCHAR(20)  NOT NULL
                  CHECK (kind IN ('ANNUAL', 'AM_HALF', 'PM_HALF', 'CONDOLENCE', 'SICK', 'OTHER')),
    start_date    DATE,
    end_date      DATE,
    reason        VARCHAR(500),
    substitute    VARCHAR(50),
    contact       VARCHAR(50),
    days          NUMERIC(4,1) NOT NULL DEFAULT 0,   -- 주말과 공휴일을 뺀 일수
    granted_days  NUMERIC(4,1) NOT NULL DEFAULT 0,   -- 상신할 때의 총 연차
    used_days     NUMERIC(4,1) NOT NULL DEFAULT 0,   -- 상신할 때까지 승인된 연차
    CHECK (end_date >= start_date)
);

CREATE TABLE leave_balances (
    user_id       BIGINT       NOT NULL REFERENCES users (id),
    leave_year    INTEGER      NOT NULL,
    granted_days  NUMERIC(4,1) NOT NULL CHECK (granted_days >= 0),
    PRIMARY KEY (user_id, leave_year)
);

CREATE TABLE holidays (
    holiday_on  DATE        PRIMARY KEY,
    name        VARCHAR(50) NOT NULL
);

CREATE TABLE purchase_details (
    document_id  BIGINT       PRIMARY KEY REFERENCES documents (id),
    shop         VARCHAR(100),
    due_date     DATE,
    pay_method   VARCHAR(20)  NOT NULL CHECK (pay_method IN ('CORPORATE_CARD', 'TRANSFER', 'OTHER')),
    reason       VARCHAR(500),
    memo         VARCHAR(200)
);

CREATE TABLE purchase_items (
    document_id  BIGINT  NOT NULL REFERENCES purchase_details (document_id),
    line_no      INTEGER NOT NULL,
    item_name    VARCHAR(60),
    spec         VARCHAR(60),
    quantity     BIGINT  CHECK (quantity >= 0),
    unit_price   BIGINT  CHECK (unit_price >= 0),
    PRIMARY KEY (document_id, line_no)
);

-- 출금전표와 대체전표가 함께 쓴다. 대체전표는 계정과목과 지급처가 비어 있다.
CREATE TABLE voucher_details (
    document_id   BIGINT       PRIMARY KEY REFERENCES documents (id),
    account_name  VARCHAR(50),
    payee         VARCHAR(100)
);

CREATE TABLE voucher_lines (
    document_id   BIGINT      NOT NULL REFERENCES voucher_details (document_id),
    side          VARCHAR(6)  NOT NULL CHECK (side IN ('DEBIT', 'CREDIT')),   -- 차변, 대변
    line_no       INTEGER     NOT NULL,
    account_name  VARCHAR(50),
    description   VARCHAR(100),
    amount        BIGINT      CHECK (amount >= 0),
    PRIMARY KEY (document_id, side, line_no)
);

-- 파일은 서버 폴더에 있고 여기에는 정보만 둔다
CREATE TABLE attachments (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id    BIGINT       NOT NULL REFERENCES documents (id),
    original_name  VARCHAR(255) NOT NULL,
    stored_name    VARCHAR(60)  NOT NULL,
    size_bytes     BIGINT       NOT NULL,
    sha256         CHAR(64)     NOT NULL,
    width          INTEGER      NOT NULL,
    height         INTEGER      NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_attachments_document ON attachments (document_id, id);

-- 승인할 때의 서명, PDF, 해시를 함께 남긴다
ALTER TABLE approvals ADD COLUMN approver_name  VARCHAR(50);
ALTER TABLE approvals ADD COLUMN signature      VARCHAR(60);
ALTER TABLE approvals ADD COLUMN pdf_file       VARCHAR(60);
ALTER TABLE approvals ADD COLUMN content_sha256 CHAR(64);
ALTER TABLE approvals ADD COLUMN pdf_sha256     CHAR(64);
ALTER TABLE approvals ADD COLUMN ip             VARCHAR(45);
-- 한 문서는 한 번만 승인된다. 코드에 실수가 있어도 DB가 막는다.
CREATE UNIQUE INDEX ux_approvals_approved ON approvals (document_id) WHERE result = 'APPROVED';

CREATE TABLE audit_logs (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id  BIGINT      NOT NULL REFERENCES documents (id),
    user_id      BIGINT      NOT NULL REFERENCES users (id),
    action       VARCHAR(20) NOT NULL,
    ip           VARCHAR(45),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_logs_document ON audit_logs (document_id, id);
