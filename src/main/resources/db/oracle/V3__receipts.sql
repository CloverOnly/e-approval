-- 사장님 결재 앞에 접수 단계를 넣는다. 결재라인이 없는 문서는 전처럼 바로 사장님에게 간다.

ALTER TABLE documents DROP CONSTRAINT documents_status_check;
ALTER TABLE documents ADD CONSTRAINT documents_status_check
    CHECK (status IN ('DRAFT', 'RECEIVING', 'PENDING', 'APPROVED', 'REJECTED'));

-- 결재라인: 문서 종류마다 누가 어떤 순서로 접수하는지
CREATE TABLE approval_lines (
    doc_type  VARCHAR2(20 CHAR) NOT NULL CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'PAYMENT', 'TRANSFER')),
    step_no   NUMBER(10)     NOT NULL,
    user_id   NUMBER(19)      NOT NULL REFERENCES users (id),
    PRIMARY KEY (doc_type, step_no),
    UNIQUE (doc_type, user_id)
);

-- 문서마다 복사해 둔 결재라인과 접수 서명. 나중에 결재라인을 바꿔도 이미 올린 문서는 그대로다.
CREATE TABLE document_receipts (
    document_id        NUMBER(19)      NOT NULL REFERENCES documents (id),
    step_no            NUMBER(10)     NOT NULL,
    receiver_id        NUMBER(19)      NOT NULL REFERENCES users (id),
    receiver_name      VARCHAR2(50 CHAR) NOT NULL,
    signature          VARCHAR2(60 CHAR),
    ip                 VARCHAR2(45 CHAR),
    received_at        TIMESTAMP(6) WITH TIME ZONE,                -- 비어 있으면 아직 접수하지 않았다
    PRIMARY KEY (document_id, step_no),
    CHECK (received_at IS NULL OR signature IS NOT NULL)
);
CREATE INDEX ix_document_receipts_receiver ON document_receipts (receiver_id);
