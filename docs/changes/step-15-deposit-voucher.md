# 입금전표

종이 입금전표를 보고 `공통` 메뉴에 입금전표를 추가했다. 작성, 임시저장, 상신, 접수와 승인, 반려, 복사, PDF는 다른 문서와 같은 흐름을 쓴다. 문서번호는 `입금-2027-001`처럼 붙는다.

## 종이 양식과 화면

| 종이 | 화면과 PDF |
|---|---|
| No. / 날짜 | 문서번호 / 전표일자(PDF에는 작성일) |
| 科目 | 계정과목(필수) |
| 貴下 | 입금처 |
| 相對科目, 摘要, 金額 | 입금 내역의 상대과목, 적요, 금액. 8줄까지 |
| 合計 | 합계. 서버가 계산한다 |
| 記帳 | 넣지 않았다. 출금전표에도 없다 |
| 社長~係 결재란 | 다른 문서와 같은 접수자·대표 결재란 |

## 바뀐 파일

- `db/migration/V18__deposit_voucher.sql`: 문서와 결재라인에서 쓸 수 있는 종류에 `DEPOSIT`을 추가
- `voucher/DepositForm.java`, `DepositService.java`: 입력값과 저장. 테이블은 출금전표와 같은 `voucher_details`, `voucher_lines`를 쓴다
- `document/DocumentType.java`: 종류 추가. 메뉴, 검색, 결재라인 목록은 여기서 자동으로 나온다
- `document/DocumentFormController.java`, `line/LineController.java`: 주소에 `deposit` 추가
- `templates/document/fields-deposit.html`, `templates/paper/paper.html`: 입력 화면과 A4 양식
- `mapper/CardVoucherMapper.xml`, `PeriodMapper.xml`: 회계전표 목록과 세무사무실 엑셀의 분개에 포함

## 읽어 볼 코드

- `PeriodMapper.xml`의 `findLines`: 입금전표는 출금전표와 반대로 **상대과목이 차변, 계정과목이 대변**이다. 예시 종이처럼 은행에서 현금을 찾았다면 계정과목은 보통예금, 상대과목은 현금이다.

## 확인 방법

- 화면: 공통 → 입금전표 → 신규
- DB: `SELECT * FROM voucher_lines WHERE side = 'DEBIT' ORDER BY document_id DESC;`
- 테스트: `DocumentOutputTest`(PDF), `CardPeriodTest`(회계전표 목록과 분개)

## 알아둘 점

- 종이에서는 상대과목을 비워 두기도 했지만, 분개에 차변이 필요해서 상신할 때는 필수로 했다. 임시저장은 비워 두어도 된다.
- 계정과목과 상대과목은 회계 메뉴의 목록에서 추천하고, 목록에 없는 이름도 쓸 수 있다.
