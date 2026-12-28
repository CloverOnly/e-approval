# 공지사항과 대시보드 정리

대시보드의 월별 상신 차트를 없애고 그 자리에 공지사항 목록을 넣었다. 최근 문서 목록 세 개는 숨겼고, 상단 로고의 배경색을 없앴다.

## 바뀐 파일

- `db/migration/V19__notices.sql`, `notice/`, `mapper/NoticeMapper.xml`, `templates/notice/`: 공지사항
- `config/SecurityConfig.java`, `user/User.java`: 공지 작성 권한
- `common/HomeController.java`, `templates/home.html`: 대시보드
- `static/css/app.css`: 로고와 공지 목록

## 알아둘 점

- 공지는 모든 직원이 읽고, 관리자(ADMIN)와 사장님(CEO)만 쓰고 고치고 지운다. 권한은 `SecurityConfig`와 `User.isNoticeWriter`를 함께 고친다.
- 대시보드에는 최근 10건이 나오고, 나머지는 공지사항 메뉴에서 본다.
- 최근 접수 대기, 최근 결재 요청, 내 문서 최근 결재 현황은 `HomeController`의 `SHOW_RECENT_DOCUMENTS`를 `true`로 바꾸면 다시 보인다.

## 확인 방법

- 테스트: `NoticeTest`, `HomeTest`
