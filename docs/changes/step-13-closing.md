# 월 마감과 세무사무실 제출자료 (회계 3차)

사용일이 속한 달을 기준으로 빠진 것을 확인하고 마감한다. 마감한 달의 카드 내역, 영수증, 전표는 고칠 수 없다.

## 바뀐 파일

- `db/migration/V17__accounting_periods.sql`: 마감 상태, 마감·해제 이력, 제출자료를 만든 기록
- `closing/PeriodService.java`, `PeriodGuard.java`: 마감 전 확인, 마감, 해제, 수정 차단
- `closing/TaxExportService.java`, `ExcelWriter.java`: ZIP, 한 PDF, 엑셀
- `corpcard/TransactionCheck.java`, `TransactionMapper.xml`: 마감 전 확인 조건. 카드 이용내역의 검색에서도 쓴다
- `templates/closing/`: 화면

## 버튼을 눌렀을 때

- 마감하기: `periods.html` → `PeriodController.close` → `PeriodService.close` → `accounting_periods`, `period_events`
- 전부 ZIP으로 받기: `exports.html` → `PeriodController.zip` → `TaxExportService.zip` → `tax_exports`

## 읽어 볼 코드

- `PeriodGuard.requireOpen`과 `PeriodService.close`: 고치는 쪽은 `FOR SHARE`, 마감하는 쪽은 `FOR UPDATE`로 잠근다. 고치는 도중에는 마감이 기다린다.
- `ExcelWriter.write`: `=1+1` 같은 가맹점 이름이 수식으로 실행되지 않게 글자로 넣는다.

## 확인 방법

- DB: `SELECT * FROM period_events ORDER BY id;`
- 테스트: `CardPeriodTest`

## 알아둘 점

- 문제가 남아 있어도 이유를 적으면 마감할 수 있다. 그때 남은 문제의 건수와 이유를 이력에 남긴다.
- ZIP에는 승인된 전표만 들어간다. 영수증과 엑셀 목록에는 그 달의 내역이 모두 들어간다.
- 마감 전에 만든 파일은 이름이 `마감전_`으로 시작한다. `파일목록.txt`에 파일마다 SHA-256 값이 있다.
- 엑셀의 항목과 순서는 세무사무실 양식에 맞춘 것이 아니다. 양식을 받으면 `TaxExportService.workbook`에서 바꾼다.
- 사장님 승인 없이 회계 담당자가 마감한다.