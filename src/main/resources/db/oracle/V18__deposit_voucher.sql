-- 문서 종류에 입금전표(DEPOSIT)를 추가한다. 내용은 출금전표와 같은 voucher_details, voucher_lines에 넣는다.
-- 입금전표의 계정과목은 대변이고, 내역의 상대과목은 차변(DEBIT)이다. payee에는 입금처를 넣는다.
ALTER TABLE documents DROP CONSTRAINT documents_doc_type_check;
ALTER TABLE documents ADD CONSTRAINT documents_doc_type_check
    CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'DEPOSIT', 'PAYMENT', 'TRANSFER'));

ALTER TABLE approval_line_approvers DROP CONSTRAINT approval_line_approvers_doc_type_check;
ALTER TABLE approval_line_approvers ADD CONSTRAINT approval_line_approvers_doc_type_check
    CHECK (doc_type IN ('TRIP', 'LEAVE', 'PURCHASE', 'DEPOSIT', 'PAYMENT', 'TRANSFER'));
