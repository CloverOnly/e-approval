# 법인카드, 명세서, 영수증 (회계 1차)

카드사 명세서를 올려 카드 내역을 만들고, 직원이 자기 내역에 영수증을 올린다. 카드 등록은 `관리`, 나머지 회계 업무는 새로 만든 `회계` 권한이 맡는다. 직원은 자기 내역만 본다.

## 바뀐 파일

- `db/migration/V13`~`V15`: `ACCOUNTANT` 권한, 법인카드와 담당 기간, 회계 이력, 명세서, 카드 내역, 영수증, 제출 요청
- `corpcard/`: 카드(`CorporateCard*`), 내역(`Transaction*`), 회계 설정(`AccountingSetting*`), 권한 확인(`AccountingAccess`)
- `corpcard/statement/`: 파일 읽기(`StatementReader`), 줄 해석(`StatementParser`), 등록(`StatementService`)
- `evidence/`: 영수증 저장과 연결(`EvidenceService`), 직원 화면(`MyCardController`)
- `audit/`: 회계 이력. DB 트리거가 수정과 삭제를 막는다
- `templates/corpcard/`, `templates/evidence/`: 화면
- `config/SecurityConfig.java`, `templates/admin.html`: 새 권한
- `templates/fragments.html`, `home.html`, `app.css`, `app.js`: 메뉴, 미제출 건수, 표, 여러 건 선택

## 버튼을 눌렀을 때

- 명세서 올리기: `statements.html` → `StatementController.upload` → `StatementService.upload` → `card_statements`, `card_statement_rows`
- N건 등록: `statement.html` → `StatementService.register` → `TransactionMapper.insert` → `card_transactions`
- 영수증 올리기: `my-detail.html` → `MyCardController.attach` → `EvidenceService.attach` → `files` 폴더와 `evidences`

## 읽어 볼 코드

- `StatementParser`: 없는 값은 채우지 않고 비워 둔다. 같은 내역이 파일에서 몇 번째인지까지 넣은 `dedupe_key`로 중복을 찾는다.
- `TransactionMapper.xml`의 `settled`, `needed`, `missing`: 화면의 건수와 목록이 같은 조건을 쓴다.
- `corpcard/parts.html`의 `evidenceBadge`: `th:replace`는 같은 태그의 `th:if`보다 먼저 처리된다. 그래서 조건을 조각 안에 둔다.

## 확인 방법

- DB: `SELECT used_on, merchant_name, amount, evidence_status FROM card_transactions ORDER BY id DESC;`
- 테스트: `CardStatementTest`, `CardEvidenceTest`

## 한계

- 카드번호는 끝 네 자리만 저장한다. 번호 전체가 들어 있는 명세서는 받지 않는다.
- PDF는 칸마다 선이 그려진 표만 읽는다(`PdfTableReader`). 스캔한 종이와 암호가 걸린 PDF는 받지 않는다. 우리카드 이용대금명세서로 시험했다.
- 연도가 없는 날짜(11.02)는 올린 날에서 가장 가까운 지난 날짜로 본다. 1년이 넘은 명세서는 연도가 틀리므로 미리보기에서 확인한다.
- `납부하실 금액` 열이 있으면 그 열을 결제금액으로 쓴다. 할인과 해외 이용 수수료가 반영되어 명세서 합계와 맞는다. 할부 명세서는 아직 시험하지 않았다.
- 다른 카드사 파일로는 아직 시험하지 않았다. 열 이름이 다르면 화면에서 열을 직접 고르고, 다음부터는 그 설정을 쓴다.
- 서버가 이 PC에서만 열리므로 휴대폰으로는 아직 접속할 수 없다.
- 제출 요청은 홈과 메뉴에만 보인다. 이메일은 보내지 않는다.