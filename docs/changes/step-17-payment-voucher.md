# 출금전표 양식 변경

출금전표 위쪽의 계정과목과 지급처를 없애고, 출금 내역의 상대과목을 계정과목으로 바꿨다. 이제 내역에 계정과목, 적요, 금액만 쓴다.

## 바뀐 파일

- `templates/document/fields-payment.html`, `templates/paper/paper.html`: 입력 화면과 A4 양식
- `voucher/PaymentForm.java`, `PaymentService.java`: 내역을 차변(`DEBIT`)으로 저장한다
- `mapper/PeriodMapper.xml`: 세무사무실 엑셀의 분개. 대변은 회계 설정의 예금 계정으로 채운다
- `document/DocumentForm.java`, `DocumentService.java`: 고치거나 복사하기 전에 예전 양식을 새 양식으로 바꾸는 `prepareForEdit`

## 예전 양식으로 쓴 전표

- DB의 내용은 바꾸지 않았다. 문서를 열면 계정과목, 지급처, 상대과목이 결재받은 모습 그대로 보이고 분개도 예전과 같다.
- 고치거나 복사하면 새 양식이 된다. 위쪽의 계정과목은 내역으로 옮기고, 지급처와 상대과목은 버린다.

## 확인 방법

- 화면: 공통 → 출금전표 → 신규
- 테스트: `CardPeriodTest`(분개, 예전 양식), `DocumentOutputTest`(PDF)

## 알아둘 점

- 새 양식에는 돈이 나간 곳을 쓰는 칸이 없다. 현금으로 낸 전표도 분개의 대변은 예금 계정으로 나온다.
- 회계 설정에서 예금 계정을 정하지 않으면 분개의 대변 계정과목이 빈칸으로 나온다.
