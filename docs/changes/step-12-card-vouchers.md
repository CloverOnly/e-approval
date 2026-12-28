# 카드 내역으로 전표 만들기 (회계 2차)

고른 카드 내역으로 대체전표 초안을 만든다. 새 문서 종류를 만들지 않아 상신, 접수, 승인, 서명 PDF는 기존 기능을 그대로 쓴다.

## 바뀐 파일

- `db/migration/V16__card_vouchers.sql`: 내역과 전표의 연결, 취소 전표, 카드대금
- `corpcard/voucher/CardVoucherService.java`: 초안 만들기, 초안 버리기, 취소 전표, 카드대금
- `corpcard/voucher/CardVoucherCheck.java`: 상신·복사 전 확인, 승인된 뒤 처리
- `corpcard/voucher/VoucherBundleService.java`, `evidence/EvidencePages.java`: 전표와 영수증을 합친 PDF
- `document/DocumentDetailService.java`, `DocumentService.java`, `voucher/TransferService.java`: 위 확인을 부르는 자리
- `document/DocumentController.java`, `templates/document/detail.html`: 결재 화면에 카드 내역과 영수증 표시

## 버튼을 눌렀을 때

- 대체전표 초안 만들기: `transactions.html` → `CardVoucherController.create` → `CardVoucherService.create` → `DocumentService.saveDraft` → `documents`, `voucher_lines`, `card_voucher_links`
- 결재 올리기: `DocumentService` → `TransferService.checkLinks` → `CardVoucherCheck`. 카드 사용액과 전표 금액이 다르면 올라가지 않는다.

## 읽어 볼 코드

- `V16`의 `ux_card_voucher_links_*` 부분 유일 인덱스: 두 사람이 동시에 눌러도 내역 하나에 전표는 하나다.
- `CardVoucherCheck.afterApproved`: 취소 전표가 승인되면 연결이 풀려 새 전표를 만들 수 있다.
- `EvidencePages`: 긴 영수증은 줄이지 않고 겹치게 나누어 여러 쪽에 넣는다.

## 확인 방법

- DB: `SELECT * FROM card_voucher_links ORDER BY id DESC;`
- 테스트: `CardVoucherTest`. 합친 PDF는 `build/pdf-check/bundle-*.png`로 볼 수 있다.

## 알아둘 점

- 카드 채무, 부가세, 예금 계정을 회계 설정에서 정하기 전에는 전표를 만들 수 없다. 부가세 공제 여부가 미확인인 내역도 마찬가지다.
- 회계 권한이 있으면 다른 사람이 쓴 출금·대체전표도 볼 수 있다. 초안은 쓴 사람만 본다.
- 승인된 카드 전표는 복사할 수 없다. 고치려면 취소 전표를 승인받고 새로 만든다.
- 글꼴에 없는 글자(이모지 등)는 PDF에서 네모로 나온다.