-- 접수자를 결재라인에서 정하지 않고, 접수 권한이 있는 사람이면 누구나 접수한다.
ALTER TABLE user_roles DROP CONSTRAINT user_roles_role_check;
ALTER TABLE user_roles ADD CONSTRAINT user_roles_role_check
    CHECK (role IN ('STAFF', 'CEO', 'ADMIN', 'RECEIVER'));

-- 지금까지 접수자로 정해져 있던 사람은 계속 접수할 수 있게 한다
INSERT INTO user_roles (user_id, role)
SELECT user_id, 'RECEIVER' FROM approval_lines
UNION
SELECT r.receiver_id, 'RECEIVER' FROM document_receipts r JOIN documents d ON d.id = r.document_id
 WHERE d.status = 'RECEIVING' AND r.received_at IS NULL;

-- 미리 만들어 둔 접수 순서는 더 쓰지 않는다. 이제 접수하거나 반려할 때 한 행을 넣는다.
-- 반려된 문서의 빈 행은 누가 반려했는지를 나타내므로 남긴다. approval_lines는 예전 자료로만 둔다.
DELETE FROM document_receipts r WHERE r.received_at IS NULL AND EXISTS (SELECT 1 FROM documents d WHERE d.id = r.document_id AND d.status <> 'REJECTED');
