# 월 지출 정산: 거래내역과 출금전표 대조

예시만 보이던 `거래내역 대조` 화면을 실제 자료로 바꿨다. 등록한 법인카드 명세서의 거래와 상신한 출금전표를 비교해, 거래는 있는데 출금전표가 없는 건을 찾는다.

## 바뀐 파일

- `settlement/SettlementService.java`, `SettlementMapper.java`, `mapper/SettlementMapper.xml`: 비교와 조회
- `settlement/SettlementController.java`, `ReconcileSearch.java`, `VoucherMatch.java`: 화면 주소, 조회조건, 구분값
- `templates/accounting/settlement.html`, `static/js/settlement.js`, `static/css/settlement.css`: 화면. 예시 거래와 영수증 고르기 창을 없앴다
- `templates/fragments.html`: 회계 담당자에게도 월 지출 정산 메뉴를 보여준다

## 조회조건

- 카드 담당자(법인카드 등록 화면의 `카드 담당자`에 입력한 값), 사용일, 영수증 첨부 여부, 구분
- 구분: 출금전표 없음, 출금전표 있음, 취소 거래

## 비교 기준

- 출금전표 내역 한 줄의 금액이 거래 금액과 같고, 작성일이 사용일 3일 전부터 31일 뒤까지여야 한다. 부분취소는 남은 금액으로 비교한다.
- 후보가 여럿이면 적요에 가맹점 이름이 있는 것, 날짜가 가까운 것 순서로 정한다. 전표 한 줄은 거래 한 건에만 쓴다.
- 작성 중이거나 반려된 전표는 없는 것으로 본다.
- 결과는 저장하지 않고 볼 때마다 다시 계산한다.

## 확인 방법

- 화면: 회계관리 → 월 지출 정산 (회계 권한 필요)
- 테스트: `SettlementTest`

## 알아둘 점

- 거래 여러 건을 합쳐 한 줄로 쓴 전표는 금액이 달라 "출금전표 없음"으로 나온다.
- 카드 이용내역에서 만든 대체전표는 출금전표가 아니므로 "출금전표 없음"이다. 대신 대체전표 번호를 함께 보여준다.
- 법인통장 업로드는 아직 예시 화면이라 비교 대상이 아니다.
