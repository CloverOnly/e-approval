-- 결재라인에서 승인할 사장님도 정한다. 비어 있으면 전처럼 사장님 권한이 있는 누구나 승인할 수 있다.

CREATE TABLE approval_line_approvers (
    doc_type     VARCHAR(20) PRIMARY KEY CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'PAYMENT', 'TRANSFER')),
    approver_id  BIGINT      NOT NULL REFERENCES users (id)
);

-- 올릴 때 복사해 둔 승인자. 나중에 결재라인을 바꿔도 이미 올린 문서는 그대로다.
ALTER TABLE documents ADD COLUMN approver_id BIGINT REFERENCES users (id);
