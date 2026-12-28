# 회계 메뉴에서 거래처 관리

"회계" 메뉴에 "거래처"를 추가했다. 사업자 정보, 연락처, 입금 계좌를 등록하고, 등록한 이름은 출금전표의 지급처 칸과 구매신청서의 구매처 칸에서 고를 수 있다. 관리 화면은 ADMIN만 쓸 수 있다.

## 바뀐 파일

- `db/migration/V11__vendors.sql`: `vendors` 테이블
- `vendor/Vendor*.java`, `mapper/VendorMapper.xml`: 거래처 관리
- `templates/vendor/list.html`, `form.html`: 목록과 등록·수정 화면
- `templates/fragments.html`: 회계의 왼쪽 메뉴
- `document/DocumentFormController.java`, `form.html`, `fields-payment.html`, `fields-purchase.html`: 거래처 이름 추천
- `common/BusinessExceptionHandler.java`: 오류가 나면 거래처 목록으로 돌아온다
- `application.yml`: 계좌번호가 SQL 로그에 남지 않게 한다

## 저장 버튼을 눌렀을 때

`vendor/form.html` → `VendorController.add` → `VendorService.add` → `VendorMapper.insert` → `vendors`

## 읽어 볼 코드

- `VendorService.getById`: 거래처 한 곳의 내용을 모두 불러온다. 나중에 다른 화면에서 거래처 정보를 채울 때도 이것을 쓴다.
- `VendorService.findNames`: 문서 작성 화면은 모든 직원이 보므로 이름만 준다.
- `VendorService.formatBusinessNo`: 사업자등록번호를 `000-00-00000`으로 맞춰 저장한다.

## 확인 방법

- 화면: 회계 → 거래처 → 거래처 등록에서 저장한 뒤, 목록에서 눌러 내용이 그대로 나오는지, 출금전표의 지급처 칸에 이름이 나오는지 본다.
- DB: `SELECT * FROM vendors ORDER BY name;`
- 테스트: `VendorTest`

## 알아둘 점

- 목록은 추천이다. 등록하지 않은 거래처도 문서에 직접 쓸 수 있고, 거래처를 고치거나 지워도 예전 문서는 그대로다.
- 이름과 사업자등록번호는 각각 겹칠 수 없다.
- 문서에는 아직 이름만 들어간다. 계좌나 사업자등록번호를 넣으려면 문서의 칸과 A4 양식을 먼저 정해야 한다.
