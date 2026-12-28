# ERP 화면 구성 (상단 바, 아이콘 메뉴, 대시보드)

모든 화면을 남색 상단 바와 왼쪽 아이콘 메뉴로 바꾸고, 홈을 지표 카드·월별 차트·최근 결재 현황 순서의 대시보드로 바꿨다.

## 바뀐 파일

- `templates/fragments.html`: 상단 바(할 일 알림, 내 계정), 왼쪽 메뉴, 아이콘 조각
- `static/images/icons.svg`: 아이콘 모음
- `templates/home.html`: 대시보드
- `static/css/app.css`, `settlement.css`: 색과 배치. 월 지출 정산 화면도 같은 색을 쓴다
- `static/js/app.js`: 상단 메뉴를 바깥 클릭이나 Esc로 닫기
- `DocumentMapper.xml`의 `countByMonth`, `DocumentService.monthlySubmitted`: 월별 상신 건수

## 알아둘 점

- 월별 상신 현황은 사장님에게 전체 문서, 나머지 사람에게 본인 문서를 센다. 상신한 날(한국 시간)이 기준이고 회수한 문서는 빠진다.
- 아이콘을 더하려면 `icons.svg`에 `symbol`을 넣고 `~{fragments :: icon('이름')}`으로 부른다.
- 화면 위에 붙는 요소는 `top: var(--topbar)`를 쓴다. 팝업과 좁은 화면에서는 0이다.
- 매출, 재고, 생산처럼 시스템에 자료가 없는 메뉴와 지표는 넣지 않았다.

## 확인 방법

- 테스트: `HomeTest`
