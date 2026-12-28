# 회계 메뉴에서 계정과목 관리

"회계" 메뉴에 "계정과목"을 추가했다. 상대과목과 하는 일이 같아, 코드를 복사하지 않고 한 테이블과 한 화면을 종류(`AccountKind`)로 나눠 쓴다.

## 바뀐 파일

- `db/migration/V10__accounts.sql`: `counter_accounts`를 `accounts`로 바꾸고 `kind` 열과 계정과목 15개를 추가한다. 등록해 둔 상대과목은 그대로 남는다.
- `accounting/AccountKind.java`: 목록의 종류와 화면 문구
- `accounting/Account*.java`, `mapper/AccountMapper.xml`, `templates/accounting/accounts.html`: step-08의 `CounterAccount*`를 대신한다
- `config/WebConfig.java`: 주소의 `accounts`를 `AccountKind.ACCOUNT`로 바꾼다
- `document/DocumentFormController.java`, `form.html`: 계정과목 칸도 DB 목록을 쓴다
- `voucher/AccountNames.java`: 고정 목록이 필요 없어 지웠다

## 추가 버튼을 눌렀을 때

`accounts.html` → `WebConfig`의 변환 → `AccountController.add` → `AccountService.add` → `AccountMapper.insert` → `accounts`

## 읽어 볼 코드

- `AccountController`의 `{kind:accounts|counter-accounts}`: 주소 하나로 두 화면을 처리한다.
- `V10__accounts.sql`: 자료가 있는 테이블에 `NOT NULL` 열을 추가하는 방법
- `AccountMapper.xml`의 `AND kind = #{kind}`: 다른 종류의 번호를 보내도 고쳐지지 않게 한다.

## 확인 방법

- 화면: 회계 → 계정과목에서 추가한 뒤, 출금전표의 계정과목 칸과 대체전표의 차변·대변 칸에 나오는지 본다.
- DB: `SELECT kind, id, name FROM accounts ORDER BY kind, id;`
- 테스트: `AccountTest`

## 알아둘 점

- 두 목록은 따로 관리한다. 계정과목에 추가해도 상대과목에는 생기지 않는다.
- 목록은 추천이다. 전표에는 목록에 없는 이름도 쓸 수 있고, 목록을 바꿔도 예전 전표는 그대로다.
