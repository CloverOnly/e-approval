-- 문서 5종, 첨부 사진, 서명, 승인 기록에 필요한 테이블을 추가한다.

-- 관리자가 정해 준 비밀번호는 첫 로그인 때 본인이 바꾸게 한다
ALTER TABLE users ADD must_change_password NUMBER(1) DEFAULT 0 NOT NULL CHECK (must_change_password IN (0, 1));

CREATE TABLE user_signatures (
    user_id      NUMBER(19)       PRIMARY KEY REFERENCES users (id),
    stored_name  VARCHAR2(60 CHAR)  NOT NULL,
    updated_at   TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);

ALTER TABLE documents ADD title VARCHAR2(300 CHAR);        -- 문서함에 보여줄 한 줄 요약
ALTER TABLE documents ADD applicant_signature VARCHAR2(60 CHAR);               -- 상신할 때의 서명 파일

-- 임시저장은 다 채우지 않아도 되므로 필수 검사는 상신할 때 서버에서 한다
ALTER TABLE trip_details MODIFY (start_date NULL);
ALTER TABLE trip_details MODIFY (end_date NULL);
ALTER TABLE trip_details MODIFY (destination NULL);
ALTER TABLE trip_details MODIFY (purpose NULL);
ALTER TABLE trip_expenses MODIFY (item_name NULL);
ALTER TABLE trip_expenses MODIFY (amount NULL);

CREATE TABLE leave_details (
    document_id   NUMBER(19)       PRIMARY KEY REFERENCES documents (id),
    kind          VARCHAR2(20 CHAR)  NOT NULL
                  CHECK (kind IN ('ANNUAL', 'AM_HALF', 'PM_HALF', 'CONDOLENCE', 'SICK', 'OTHER')),
    start_date    DATE,
    end_date      DATE,
    reason        VARCHAR2(500 CHAR),
    substitute    VARCHAR2(50 CHAR),
    contact       VARCHAR2(50 CHAR),
    days          NUMBER(4,1) DEFAULT 0 NOT NULL,   -- 주말과 공휴일을 뺀 일수
    granted_days  NUMBER(4,1) DEFAULT 0 NOT NULL,   -- 상신할 때의 총 연차
    used_days     NUMBER(4,1) DEFAULT 0 NOT NULL,   -- 상신할 때까지 승인된 연차
    CHECK (end_date >= start_date)
);

CREATE TABLE leave_balances (
    user_id       NUMBER(19)       NOT NULL REFERENCES users (id),
    leave_year    NUMBER(10)      NOT NULL,
    granted_days  NUMBER(4,1) NOT NULL CHECK (granted_days >= 0),
    PRIMARY KEY (user_id, leave_year)
);

CREATE TABLE holidays (
    holiday_on  DATE        PRIMARY KEY,
    name        VARCHAR2(50 CHAR) NOT NULL
);

CREATE TABLE purchase_details (
    document_id  NUMBER(19)       PRIMARY KEY REFERENCES documents (id),
    shop         VARCHAR2(100 CHAR),
    due_date     DATE,
    pay_method   VARCHAR2(20 CHAR)  NOT NULL CHECK (pay_method IN ('CORPORATE_CARD', 'TRANSFER', 'OTHER')),
    reason       VARCHAR2(500 CHAR),
    memo         VARCHAR2(200 CHAR)
);

CREATE TABLE purchase_items (
    document_id  NUMBER(19)  NOT NULL REFERENCES purchase_details (document_id),
    line_no      NUMBER(10) NOT NULL,
    item_name    VARCHAR2(60 CHAR),
    spec         VARCHAR2(60 CHAR),
    quantity     NUMBER(19)  CHECK (quantity >= 0),
    unit_price   NUMBER(19)  CHECK (unit_price >= 0),
    PRIMARY KEY (document_id, line_no)
);

-- 출금전표와 대체전표가 함께 쓴다. 대체전표는 계정과목과 지급처가 비어 있다.
CREATE TABLE voucher_details (
    document_id   NUMBER(19)       PRIMARY KEY REFERENCES documents (id),
    account_name  VARCHAR2(50 CHAR),
    payee         VARCHAR2(100 CHAR)
);

CREATE TABLE voucher_lines (
    document_id   NUMBER(19)      NOT NULL REFERENCES voucher_details (document_id),
    side          VARCHAR2(6 CHAR)  NOT NULL CHECK (side IN ('DEBIT', 'CREDIT')),   -- 차변, 대변
    line_no       NUMBER(10)     NOT NULL,
    account_name  VARCHAR2(50 CHAR),
    description   VARCHAR2(100 CHAR),
    amount        NUMBER(19)      CHECK (amount >= 0),
    PRIMARY KEY (document_id, side, line_no)
);

-- 파일은 서버 폴더에 있고 여기에는 정보만 둔다
CREATE TABLE attachments (
    id             NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id    NUMBER(19)       NOT NULL REFERENCES documents (id),
    original_name  VARCHAR2(255 CHAR) NOT NULL,
    stored_name    VARCHAR2(60 CHAR)  NOT NULL,
    size_bytes     NUMBER(19)       NOT NULL,
    sha256         CHAR(64)     NOT NULL,
    width          NUMBER(10)      NOT NULL,
    height         NUMBER(10)      NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX ix_attachments_document ON attachments (document_id, id);

-- 승인할 때의 서명, PDF, 해시를 함께 남긴다
ALTER TABLE approvals ADD approver_name  VARCHAR2(50 CHAR);
ALTER TABLE approvals ADD signature      VARCHAR2(60 CHAR);
ALTER TABLE approvals ADD pdf_file       VARCHAR2(60 CHAR);
ALTER TABLE approvals ADD content_sha256 CHAR(64);
ALTER TABLE approvals ADD pdf_sha256     CHAR(64);
ALTER TABLE approvals ADD ip             VARCHAR2(45 CHAR);
-- 한 문서는 한 번만 승인된다. 코드에 실수가 있어도 DB가 막는다.
CREATE UNIQUE INDEX ux_approvals_approved ON approvals (CASE WHEN result = 'APPROVED' THEN document_id END);

CREATE TABLE audit_logs (
    id           NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id  NUMBER(19)      NOT NULL REFERENCES documents (id),
    user_id      NUMBER(19)      NOT NULL REFERENCES users (id),
    action       VARCHAR2(20 CHAR) NOT NULL,
    ip           VARCHAR2(45 CHAR),
    created_at   TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX ix_audit_logs_document ON audit_logs (document_id, id);
