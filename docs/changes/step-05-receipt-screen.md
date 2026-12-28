# 결재라인 등록 화면과 접수 화면

> 접수자를 정하는 방법과 접수할 문서의 조회 범위는 `step-06-receiver-role.md`에서 바뀌었다. 이 문서의 1차 접수자 설명은 예전 것이다.

`step-04-receipt.md`에서 만든 두 화면을 새로 짰다. 신청 → 접수 → 사장님 승인 흐름은 그대로다.

## 1. 바뀐 파일

| 위치 | 하는 일 |
|---|---|
| `db/migration/V4__line_approver.sql` | 결재라인의 승인자 테이블, `documents.approver_id` |
| `line/`, `templates/line/list.html`, `form.html` | 결재라인 목록, 등록, 고치기, 지우기 |
| `receipt/ReceiptController.java`, `templates/receipt/list.html` | 조회 조건, 왼쪽 두 목록, 오른쪽 문서 |
| `templates/document/buttons.html`의 `receive` | 입력전환, 접수, 반려 버튼 |
| `document/`, `approval/ApprovalService.java` | 정한 사장님에게만 결재가 가게 함 |
| `js/app.js` | 입력전환. 합계 계산은 작성 화면과 함께 쓰게 밖으로 뺌 |

## 2. 접수 화면에서 문서를 누르면

1. 주소가 `/receipts?id=문서번호`가 되고 `ReceiptController.receipts()`가 받는다.
2. `DocumentService.searchReceipts()`를 두 번 불러 왼쪽의 `신청 중`과 `결재 진행 중`을 만든다.
3. `DocumentService.view()`가 볼 수 있는 사람인지 확인하고 문서를 읽는다.
4. 종이와 신청서를 모두 그려 두고, `입력전환`은 둘 중 하나만 보이게 한다.

## 3. 주요 SQL

```sql
-- 사장님의 결재할 문서: 나로 정했거나 아무도 정하지 않은 것
SELECT * FROM documents d
 WHERE d.status = 'PENDING' AND (d.approver_id IS NULL OR d.approver_id = ?);
```

## 4. 꼭 읽어야 할 코드

1. `LineService.save()`: 고를 수 있는 사람인지 서버에서 다시 확인
2. `DocumentService.submit()`: 접수자와 승인자를 문서에 복사
3. `Document.isWaitingFor()`: 이 사장님이 결재할 차례인지

## 5. 직접 확인하기

1. 관리 권한으로 `결재라인` → `결재라인 등록`에서 신청서, 1차 접수자, 사장님을 고른다.
2. 다른 직원으로 그 신청서를 올린다.
3. 접수자로 `접수`에서 문서를 고르고 `입력전환`, `접수`를 눌러 본다.

테스트는 `ReceiptFlowTest`에 있다.

## 6. 정한 것과 한계

- 신청서마다 결재라인은 하나다. 등록하지 않은 신청서는 바로 사장님에게 간다.
- 사장님 승인을 `없음`으로 정하면 마지막 접수로 결재가 끝난다(`ApprovalService.completeByReceiver()`). 승인 완료 PDF가 만들어지고 대표 칸은 없다. `V5__without_approval.sql`이 이 설정을 담는다.
- 그 접수자가 직접 신청한 문서는 접수할 사람이 없으므로 사장님이 승인한다.
- 입력전환으로 보는 신청서는 읽기만 한다. 접수자는 내용을 고칠 수 없다.
- 접수 목록은 각각 최근 20건까지 보인다. 더 있으면 안내가 나오고 조회 조건으로 좁힌다.
- 끝난 문서는 조회 조건의 `접수한 문서`에서 승인이나 반려를 고르면 나온다.
- 전에 정한 2차, 3차 접수자는 그대로 동작하지만, 그 결재라인을 고쳐 저장하면 1차만 남는다.
- 올린 뒤에 정한 사장님의 로그인이 막히면, 신청자가 취소하고 다시 올려야 한다.
