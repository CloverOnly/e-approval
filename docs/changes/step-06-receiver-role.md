# 접수 권한

결재라인에서 1차 접수자를 정하던 것을 없앴다. 이제 `접수` 권한이 있는 사람이면 누구나 접수한다.

## 1. 바뀐 파일

| 위치 | 하는 일 |
|---|---|
| `db/migration/V6__receiver_role.sql` | `RECEIVER` 권한 추가, 예전 접수자에게 권한 옮김 |
| `templates/admin.html`, `user/` | 계정 권한에 `접수` 추가 |
| `receipt/ReceiptService.java` | 권한 확인, 접수와 반려 |
| `line/`, `templates/line/` | 신청서와 사장님 승인만 정함 |
| `document/DocumentService.java` | 접수할 사람이 있으면 접수 대기로 올림 |

## 2. "접수"를 누르면

1. `ReceiptController.receive()`
2. `ReceiptService.requireReceiver()`: 접수 권한 확인
3. `ReceiptService.lockWaiting()`: 문서를 잠그고 상태와 버전 확인
4. `ReceiptMapper.insert()`: 접수자와 서명 저장
5. 사장님 승인이 있으면 `PENDING`, 없으면 바로 `APPROVED`

## 3. 주요 SQL

```sql
-- 접수할 문서: 작성일 조건과 건수 제한 없이 모두 보여준다
SELECT * FROM documents WHERE status = 'RECEIVING';
```

## 4. 꼭 읽어야 할 코드

1. `DocumentService.submit()`: 접수할 사람이 있는지 보고 상태를 정함
2. `ReceiptService.lockWaiting()`: 두 사람이 동시에 눌러도 한 번만 접수되는 이유

## 5. 직접 확인하기

1. `관리`에서 접수할 사람의 권한에 `접수`를 켠다.
2. 다른 직원으로 신청서를 올린다.
3. 접수 권한이 있는 사람으로 `접수`에서 접수한다.

테스트는 `ReceiptFlowTest`에 있다.

## 6. 정한 것과 한계

- 접수 권한이 없으면 관리자도 접수 화면을 볼 수 없다. 이미 있던 관리자 계정에는 `V7__admin_receiver.sql`로 권한을 넣었고, 새로 만드는 계정은 관리 화면에서 고른다.
- 접수자가 여럿이면 모두 같은 목록을 보고, 한 명만 접수하면 된다.
- 본인이 신청한 문서도 접수 권한이 있으면 본인이 접수할 수 있다. 처음에는 막았으나, 접수자가 한 명이면 그 사람의 문서가 접수 목록에 나오지 않아 바꿨다.
- 다만 사장님 승인이 `없음`인 신청서를 본인이 접수하면 사장님에게 보낸다. 혼자 신청하고 결재까지 끝내지 못하게 하기 위해서다.
- 접수할 문서는 작성일 조건과 상관없이 모두 보인다. 이름·신청서 조건은 적용된다. 작성일 조건과 20건 제한은 접수한 문서에만 쓴다.
- `approval_lines` 테이블은 예전 자료라 남겨 두었고 더는 쓰지 않는다.
