# 내 정보를 인사카드로

비밀번호와 서명만 있던 `내 정보` 화면 위쪽에 인사카드를 넣었다.

- 왼쪽에 증명사진, 오른쪽에 이름·사번·직위·부서·입사일(근속 기간)·고용 형태·담당 업무
- 아래에 인적사항, 비상연락처, 학력·경력·자격증(각 10줄까지)
- 이름, 사번, 직위는 관리 화면에서 정한 값을 보여주기만 한다. 나머지는 본인이 적고, 모두 비워 둘 수 있다.
- 비밀번호는 오른쪽 위 `비밀번호 변경` 버튼을 누르면 뜨는 창에서 바꾼다. 처음 로그인해 비밀번호를 바꾸기 전에는 창 대신 화면에 비밀번호 칸만 보인다.

## 항목을 고른 기준

근로기준법 시행령 제20조의 근로자명부 항목(성명, 성별, 생년월일, 주소, 이력, 업무, 고용일)에 회사 인사카드에 흔한 연락처, 비상연락처, 학력, 자격증을 더했다. 퇴직 정보와 계약기간은 넣지 않았으므로 이 화면이 근로자명부를 대신하지는 않는다. 주민등록번호와 가족사항은 이 시스템에서 쓸 곳이 없어 받지 않는다.

## 코드

- `db/migration/V8__employee_cards.sql`: 테이블 `employee_cards`, `employee_histories`
- `card/EmployeeCard.java`, `CardHistory.java`: 입력값과 검사
- `card/EmployeeCardService.java`: 저장과 사진. 사진은 첨부 사진과 같은 `PhotoProcessor`로 다시 그려 저장한다
- `user/ProfileController.java`, `templates/profile.html`, `profile-lines.html`: 화면
- `card/AdminCardController.java`, `templates/admin-card.html`: 관리자가 보는 화면
- `application.yml`: 개인정보가 SQL 로그에 남지 않게 `card`의 로그를 info로 했다

## 알아둘 점

- 인사카드와 사진은 본인과 `관리` 권한이 있는 사람만 볼 수 있다. 관리자는 `관리 > 계정 > 인사카드 보기`에서 보기만 하고 고치지는 못한다.
- 사진을 바꿔도 예전 파일은 `files` 폴더에 남는다.
