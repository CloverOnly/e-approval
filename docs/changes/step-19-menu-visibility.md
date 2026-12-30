# 메뉴 관리

관리자가 화면에서 왼쪽 메뉴를 숨기거나 표시한다. 코드에 정해 두었던 출장신청서·구매신청서 숨김도 이 설정으로 옮겼다.

## 바뀐 파일

- `db/migration/V20__hidden_menus.sql`, `menu/`, `mapper/MenuMapper.xml`, `templates/menu/list.html`: 메뉴 관리
- `templates/fragments.html`, `common/CommonModelAdvice.java`: 숨긴 메뉴를 빼고 그린다
- `document/DocumentType.java`: 숨긴 종류를 없앴다. 보여줄 종류는 `MenuService.visibleTypes`에서 읽는다
- `static/css/app.css`: 아래 메뉴가 하나도 없는 묶음은 이름도 숨긴다

## 알아둘 점

- 설정은 모든 사용자에게 똑같이 적용된다. 사람이나 권한별로 따로 정하지 않는다.
- 메뉴만 감춘다. 주소나 대시보드의 링크로는 들어갈 수 있으므로, 사용을 막으려면 권한을 바꾼다.
- 숨긴 신청서와 전표는 문서 검색과 결재라인 등록의 종류 목록에서도 빠진다. 이미 쓴 문서는 그대로 열린다.
- 메뉴 관리는 숨길 수 없다.
- 메뉴를 새로 만들면 `fragments.html`과 `MenuItem`에 함께 넣는다.

## 확인 방법

- 화면: 시스템 관리 → 메뉴 관리 (관리자 권한 필요)
- 테스트: `MenuTest`
