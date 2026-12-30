-- 사장님 승인 없이 접수로 끝나는 결재라인. approver_id가 NULL인 행이 "승인 없음"이다.
-- 행 자체가 없으면 전처럼 사장님 누구나 승인한다.
ALTER TABLE approval_line_approvers MODIFY (approver_id NULL);

-- 올릴 때 복사해 둔다. FALSE면 마지막 접수로 승인이 끝난다.
ALTER TABLE documents ADD needs_approval NUMBER(1) DEFAULT 1 NOT NULL CHECK (needs_approval IN (0, 1));
