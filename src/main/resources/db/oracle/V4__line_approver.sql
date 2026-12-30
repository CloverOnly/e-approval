-- 결재라인에서 승인할 사장님도 정한다. 비어 있으면 전처럼 사장님 권한이 있는 누구나 승인할 수 있다.

CREATE TABLE approval_line_approvers (
    doc_type     VARCHAR2(20 CHAR) PRIMARY KEY CONSTRAINT approval_line_approvers_doc_type_check CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'PAYMENT', 'TRANSFER')),
    approver_id  NUMBER(19)      NOT NULL REFERENCES users (id)
);

-- 올릴 때 복사해 둔 승인자. 나중에 결재라인을 바꿔도 이미 올린 문서는 그대로다.
ALTER TABLE documents ADD approver_id NUMBER(19) REFERENCES users (id);
