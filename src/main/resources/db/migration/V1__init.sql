-- 1~2단계에 필요한 테이블만 만든다. 이미 적용한 파일은 고치지 말고 V2__이름.sql을 새로 추가한다.

CREATE TABLE users (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login_id       VARCHAR(50)  NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    name           VARCHAR(50)  NOT NULL,
    position_name  VARCHAR(50),
    enabled        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_roles (
    user_id  BIGINT      NOT NULL REFERENCES users (id),
    role     VARCHAR(10) NOT NULL CHECK (role IN ('STAFF', 'CEO', 'ADMIN')),
    PRIMARY KEY (user_id, role)
);

-- 모든 결재 문서의 공통 정보
CREATE TABLE documents (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    doc_type         VARCHAR(20) NOT NULL CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'PAYMENT', 'TRANSFER')),
    doc_no           VARCHAR(30) UNIQUE,              -- 상신할 때 붙는다
    status           VARCHAR(10) NOT NULL DEFAULT 'DRAFT'
                     CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED')),
    writer_id        BIGINT      NOT NULL REFERENCES users (id),
    writer_name      VARCHAR(50) NOT NULL,            -- 나중에 직위가 바뀌어도 문서는 그대로 두려고 복사한다
    writer_position  VARCHAR(50),
    written_on       DATE        NOT NULL,
    total_amount     BIGINT      NOT NULL DEFAULT 0 CHECK (total_amount >= 0),
    version          INTEGER     NOT NULL DEFAULT 0,  -- 보는 중에 내용이 바뀐 문서를 승인하지 않게 막는다
    submitted_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (status = 'DRAFT' OR (doc_no IS NOT NULL AND submitted_at IS NOT NULL))
);
CREATE INDEX ix_documents_writer ON documents (writer_id, created_at DESC);
CREATE INDEX ix_documents_status ON documents (status, submitted_at);

CREATE TABLE trip_details (
    document_id   BIGINT       PRIMARY KEY REFERENCES documents (id),
    start_date    DATE         NOT NULL,
    end_date      DATE         NOT NULL,
    destination   VARCHAR(100) NOT NULL,
    visit_place   VARCHAR(100),
    companions    VARCHAR(100),
    transport     VARCHAR(50),
    purpose       VARCHAR(200) NOT NULL,
    plan          VARCHAR(1000),
    CHECK (end_date >= start_date)
);

CREATE TABLE trip_expenses (
    document_id  BIGINT      NOT NULL REFERENCES trip_details (document_id),
    line_no      INTEGER     NOT NULL,
    item_name    VARCHAR(30) NOT NULL,
    amount       BIGINT      NOT NULL CHECK (amount >= 0),
    note         VARCHAR(200),
    PRIMARY KEY (document_id, line_no)
);

-- 문서번호 순번. 상신할 때 이 행을 잠가 번호가 겹치지 않게 한다.
CREATE TABLE document_sequences (
    doc_type  VARCHAR(20) NOT NULL,
    doc_year  INTEGER     NOT NULL,
    last_no   INTEGER     NOT NULL DEFAULT 0,
    PRIMARY KEY (doc_type, doc_year)
);

CREATE TABLE approvals (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id  BIGINT      NOT NULL REFERENCES documents (id),
    approver_id  BIGINT      NOT NULL REFERENCES users (id),
    result       VARCHAR(10) NOT NULL CHECK (result IN ('APPROVED', 'REJECTED')),
    reason       VARCHAR(500),
    decided_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (result = 'APPROVED' OR reason IS NOT NULL)
);
CREATE INDEX ix_approvals_document ON approvals (document_id);
