-- 1~2단계에 필요한 테이블만 만든다. 이미 적용한 파일은 고치지 말고 V2__이름.sql을 새로 추가한다.

CREATE TABLE users (
    id             NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    login_id       VARCHAR2(50 CHAR)  NOT NULL UNIQUE,
    password_hash  VARCHAR2(100 CHAR) NOT NULL,
    name           VARCHAR2(50 CHAR)  NOT NULL,
    position_name  VARCHAR2(50 CHAR),
    enabled NUMBER(1)      DEFAULT 1 NOT NULL CHECK (enabled IN (0, 1)),
    created_at     TIMESTAMP(6) WITH TIME ZONE  DEFAULT CURRENT_TIMESTAMP NOT NULL
);

CREATE TABLE user_roles (
    user_id  NUMBER(19)      NOT NULL REFERENCES users (id),
    role     VARCHAR2(10 CHAR) NOT NULL CONSTRAINT user_roles_role_check CHECK (role IN ('STAFF', 'CEO', 'ADMIN')),
    PRIMARY KEY (user_id, role)
);

-- 모든 결재 문서의 공통 정보
CREATE TABLE documents (
    id               NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    doc_type         VARCHAR2(20 CHAR) NOT NULL CONSTRAINT documents_doc_type_check CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'PAYMENT', 'TRANSFER')),
    doc_no           VARCHAR2(30 CHAR) UNIQUE,              -- 상신할 때 붙는다
    status           VARCHAR2(10 CHAR) DEFAULT 'DRAFT' NOT NULL
                     CONSTRAINT documents_status_check CHECK (status IN ('DRAFT', 'PENDING', 'APPROVED', 'REJECTED')),
    writer_id        NUMBER(19)      NOT NULL REFERENCES users (id),
    writer_name      VARCHAR2(50 CHAR) NOT NULL,            -- 나중에 직위가 바뀌어도 문서는 그대로 두려고 복사한다
    writer_position  VARCHAR2(50 CHAR),
    written_on       DATE        NOT NULL,
    total_amount     NUMBER(19)      DEFAULT 0 NOT NULL CHECK (total_amount >= 0),
    version          NUMBER(10)     DEFAULT 0 NOT NULL,  -- 보는 중에 내용이 바뀐 문서를 승인하지 않게 막는다
    submitted_at     TIMESTAMP(6) WITH TIME ZONE,
    created_at       TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at       TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CHECK (status = 'DRAFT' OR (doc_no IS NOT NULL AND submitted_at IS NOT NULL))
);
CREATE INDEX ix_documents_writer ON documents (writer_id, created_at DESC);
CREATE INDEX ix_documents_status ON documents (status, submitted_at);

CREATE TABLE trip_details (
    document_id   NUMBER(19)       PRIMARY KEY REFERENCES documents (id),
    start_date    DATE         NOT NULL,
    end_date      DATE         NOT NULL,
    destination   VARCHAR2(100 CHAR) NOT NULL,
    visit_place   VARCHAR2(100 CHAR),
    companions    VARCHAR2(100 CHAR),
    transport     VARCHAR2(50 CHAR),
    purpose       VARCHAR2(200 CHAR) NOT NULL,
    plan          VARCHAR2(1000 CHAR),
    CHECK (end_date >= start_date)
);

CREATE TABLE trip_expenses (
    document_id  NUMBER(19)      NOT NULL REFERENCES trip_details (document_id),
    line_no      NUMBER(10)     NOT NULL,
    item_name    VARCHAR2(30 CHAR) NOT NULL,
    amount       NUMBER(19)      NOT NULL CHECK (amount >= 0),
    note         VARCHAR2(200 CHAR),
    PRIMARY KEY (document_id, line_no)
);

-- 문서번호 순번. 상신할 때 이 행을 잠가 번호가 겹치지 않게 한다.
CREATE TABLE document_sequences (
    doc_type  VARCHAR2(20 CHAR) NOT NULL,
    doc_year  NUMBER(10)     NOT NULL,
    last_no   NUMBER(10)     DEFAULT 0 NOT NULL,
    PRIMARY KEY (doc_type, doc_year)
);

CREATE TABLE approvals (
    id           NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    document_id  NUMBER(19)      NOT NULL REFERENCES documents (id),
    approver_id  NUMBER(19)      NOT NULL REFERENCES users (id),
    result       VARCHAR2(10 CHAR) NOT NULL CHECK (result IN ('APPROVED', 'REJECTED')),
    reason       VARCHAR2(500 CHAR),
    decided_at   TIMESTAMP(6) WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CHECK (result = 'APPROVED' OR reason IS NOT NULL)
);
CREATE INDEX ix_approvals_document ON approvals (document_id);
