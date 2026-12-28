# 4단계 일부: 접수와 결재라인

> 접수자를 정하는 방법은 `step-06-receiver-role.md`에서 바뀌었다. 이 문서의 1차 접수자 설명은 예전 것이다.

신청 → 접수(결재라인 순서대로) → 사장님 승인으로 바꿨다. 신청자 서명은 받지 않는다.

## 1. 바뀐 파일

| 위치 | 하는 일 |
|---|---|
| `db/migration/V3__receipts.sql` | `접수 대기(RECEIVING)` 상태, 결재라인과 접수 테이블 |
| `line/`, `templates/line.html` | 결재라인 화면 (`/admin/lines`, 관리 권한) |
| `receipt/`, `templates/receipt/list.html` | 접수 화면 (`/receipts`), 접수와 반려 |
| `templates/document/buttons.html` | 5종이 함께 쓰는 버튼. 제목 줄 오른쪽 위에 나온다 |
| `document/DocumentService.java` | 올릴 때 결재라인을 문서에 복사, 접수자에게 보기 허용 |
| `paper/PaperService.java`, `paper/paper.html` | 결재란을 접수자들과 대표 칸으로 바꿈 |
| `css/app.css` | 스크롤 막대 자리를 비워 두어 화면 흔들림을 막음 |

## 2. "접수하고 서명"을 누르면

1. `ReceiptController.receive()`
2. `ReceiptService.receive()`: 문서를 잠그고 상태, 버전, 차례 확인
3. `SignatureService.signatureForSigning()`: 서명 준비
4. `ReceiptMapper.receive()`: 접수 시각과 서명 저장
5. 마지막 접수자였으면 `DocumentMapper.changeStatus()`: `RECEIVING` → `PENDING`

## 3. 주요 SQL

```sql
-- 아직 접수하지 않은 단계 중 가장 앞사람이 지금 차례다
SELECT receiver_id FROM document_receipts
 WHERE document_id = ? AND received_at IS NULL ORDER BY step_no LIMIT 1;
```

## 4. 꼭 읽어야 할 코드

1. `DocumentService.submit()`: 결재라인을 문서에 복사하는 이유
2. `ReceiptService.waitingFor()`: 차례가 아닌 사람을 막는 방법
3. `PaperService.signs()`: 결재란 칸을 만드는 순서

## 5. 직접 확인하기

1. 관리 권한으로 `결재라인`에서 출장신청서의 1차 접수자를 정한다.
2. 다른 직원으로 출장신청서를 올린다.
3. 접수자로 로그인해 `접수`에서 서명하고, 사장님으로 승인한 뒤 PDF를 받는다.

```sql
SELECT * FROM approval_lines ORDER BY doc_type, step_no;
SELECT document_id, step_no, receiver_name, received_at FROM document_receipts ORDER BY document_id DESC, step_no;
```

테스트는 `ReceiptFlowTest`에 있다.

## 6. 정한 것과 한계

- 결재라인은 문서 종류마다 정하고 접수자는 3명까지다. 비워 두면 바로 사장님에게 간다.
- 이미 올린 문서는 올릴 때의 결재라인을 그대로 쓴다.
- 접수자 본인이 신청하면 그 단계는 건너뛴다.
- 접수자도 반려할 수 있다. 다시 올리면 처음부터 접수한다.
- 접수자가 바뀌거나 로그인이 막히면, 신청자가 취소하고 다시 올려야 새 결재라인이 적용된다.
- 예전에 승인된 PDF는 바뀌지 않는다. `documents.applicant_signature` 열은 예전 자료라 남겨 두었고 더는 쓰지 않는다.
