# 회계 메뉴와 상대과목 관리

위쪽 메뉴에 "회계"를 추가하고, 그 안에서 출금전표의 상대과목 목록을 추가·수정·삭제한다. ADMIN만 쓸 수 있다.

## 바뀐 파일

- `db/migration/V9__counter_accounts.sql`: 테이블을 만들고 지금까지 추천하던 15개를 넣는다
- `accounting/CounterAccount*.java`, `mapper/CounterAccountMapper.xml`: 목록 관리
- `templates/accounting/counter-accounts.html`: 관리 화면
- `templates/fragments.html`: "회계" 메뉴와 왼쪽 메뉴
- `document/DocumentFormController.java`, `form.html`, `fields-payment.html`: 상대과목 칸이 DB 목록을 쓴다
- `common/BusinessExceptionHandler.java`: 오류가 나면 상대과목 화면으로 돌아온다
- `static/css/app.css`: 목록 한 줄을 끝까지 채우는 `.full-row`

## 추가 버튼을 눌렀을 때

`counter-accounts.html` → `CounterAccountController.add` → `CounterAccountService.add`(빈칸, 50자, 중복 확인) → `CounterAccountMapper.insert` → `counter_accounts`

## 읽어 볼 코드

- `CounterAccountService.add`: 먼저 조회하지 않고 DB의 `UNIQUE` 제약으로 중복을 막는다. 두 사람이 동시에 추가해도 안전하다.
- `counter-accounts.html`의 `th:formaction`: 한 form에서 버튼마다 다른 주소로 보낸다.
- `SecurityConfig`: `/admin/**`가 ADMIN 전용이라 이 화면도 따로 설정하지 않아도 막힌다.

## 확인 방법

- 화면: 회계 → 상대과목에서 추가한 뒤, 출금전표의 상대과목 칸에 나오는지 본다.
- DB: `SELECT id, name FROM counter_accounts ORDER BY id;`
- 테스트: `CounterAccountTest` (테스트용 DB를 알려주는 방법은 `README.md`)

## 알아둘 점

- 목록은 추천이다. 전표에는 목록에 없는 이름도 직접 쓸 수 있다.
- 전표에는 이름이 글자로 저장되어, 목록을 고치거나 지워도 예전 전표는 그대로다.
- 출금전표의 계정과목과 대체전표의 차변·대변 계정과목은 아직 `voucher/AccountNames.java`의 목록을 쓴다.
