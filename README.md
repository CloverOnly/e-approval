# 파페리코 (e-approval)

> **Oracle 운영 전환:** 신규 기본 프로필은 Oracle입니다. 모아줘와 독립적인 DB 컨테이너(1522)를 이용합니다.
> 설치 및 실행은 [Oracle 운영 배포 안내](docs/oracle-deployment.md)를 참고하세요.
> 운영 웹 주소는 `https://paperiko.cloveronly.com`입니다(외부 연결 준비 중). [웹 운영 배포 안내](docs/paperiko-web-deployment.md)를 참고하세요.
> 아래 PostgreSQL 개발 절차는 기존 DB 백업 및 회귀 테스트를 위한 방법이며, 실행할 때 `SPRING_PROFILES_ACTIVE=postgresql`을 명시해야 합니다.


회사 결재 문서를 전자로 신청하고 승인하는 시스템입니다.

## 지금 되는 것과 안 되는 것

- 되는 것: 출장·휴가·구매신청서와 입금·출금·대체전표 작성, 임시저장, 사진 첨부, A4 미리보기, 상신, 회수, 승인과 서명, 반려, 복사, 문서함 검색, 서명이 들어간 PDF, 계정·연차·공휴일 관리, 내 정보의 인사카드, 법인카드 명세서와 영수증, 카드 전표, 월 마감과 세무사무실 제출자료
- 아직 없는 것: 이메일 알림, 로그인 5번 실패 잠금, 법인통장 내역 정산, 백업, 외부 접속. 순서는 [docs/할일.md](docs/할일.md)에 있습니다.
## 처음 실행하기

준비물: Docker Desktop, JDK 17 이상, VS Code 확장 `Extension Pack for Java`와 `Spring Boot Extension Pack`

1. VS Code에서 이 폴더를 열고 터미널(PowerShell)을 엽니다.
2. 설정 파일을 복사하고 `.env`의 비밀번호 두 개를 바꿉니다.

   ```powershell
   Copy-Item .env.example .env
   ```

3. DB를 켭니다.

   ```powershell
   docker compose up -d
   ```

4. 프로그램을 실행합니다. 처음에는 필요한 파일과 Java 17를 내려받느라 시간이 걸립니다.

   ```powershell
   $env:SPRING_PROFILES_ACTIVE = "postgresql"
   .\gradlew.bat bootRun
   ```

5. <http://localhost:8080>에서 `.env`에 적은 관리자 계정으로 로그인하고 비밀번호를 바꿉니다.
6. `관리` 메뉴에서 직원과 사장님 계정을 만듭니다. 로그인할 때는 사번을 쓰며, 사번은 `00000001`처럼 숫자 8자리입니다(`.env`의 최초 관리자만 예외). 승인은 `사장님(승인)` 권한이 있는 계정만 할 수 있습니다. 신청서를 접수할 사람에게는 `접수` 권한을 줍니다. `결재라인` 메뉴에서는 신청서마다 사장님 승인이 필요한지 정합니다.
7. `관리` 메뉴에서 공휴일을 등록합니다. 등록하지 않으면 휴가 일수에 공휴일이 포함됩니다.
8. `회계` 메뉴에서 전표에 쓰는 계정과목과 상대과목 목록, 거래처(사업자 정보, 연락처, 입금 계좌)를 관리합니다. `관리`나 `회계` 권한이 있는 계정에만 보입니다.
9. 법인카드를 쓰려면 관리자가 `법인카드`에서 카드와 담당 직원을 등록하고, 회계를 맡을 사람에게 `회계` 권한을 줍니다. 그 사람은 `회계 설정`에서 계정을 정한 뒤 `카드 이용내역`에서 명세서를 올립니다.

회사 이름은 `src/main/resources/application.yml`의 `company-name`에서 바꿉니다. 사진, 서명, PDF는 `files` 폴더에 저장되므로 DB와 함께 보관해야 합니다.

테스트는 `.\gradlew.bat test`로 실행합니다. DB가 필요한 테스트는 아래처럼 **테스트 전용 DB**를 알려줄 때만 실행되고, 아니면 건너뜁니다. 자료가 쌓이므로 실제로 쓰는 DB를 넣지 마세요.

```powershell
docker compose exec db createdb -U approval approval_test   # 처음 한 번만
$env:TEST_DB_URL = 'jdbc:postgresql://localhost:5432/approval_test'
$env:TEST_DB_PASSWORD = '.env의 DB_PASSWORD'
.\gradlew.bat test
```

Docker를 쓰지 않으면 PostgreSQL을 직접 설치하고 `approval` 사용자와 DB를 만든 뒤, 비밀번호를 `.env`와 같게 맞춥니다.

## Git 시작하기

```powershell
git init -b main
git add .
git status
git commit -m "시작: 전자결재 프로젝트 뼈대"
```

`git status`에 `.env`가 보이면 커밋하지 마세요.

## 코드 읽는 순서

출장신청서에서 결재 올리기를 누르면 이 순서로 지나갑니다.

1. `templates/document/form.html`, `fields-trip.html`: 입력 화면
2. `document/DocumentFormController.java`: 요청을 받고 입력값 확인
3. `document/DocumentService.java`: 문서 6종의 공통 규칙
4. `trip/TripService.java`: 출장신청서에만 있는 내용
5. `mapper/DocumentMapper.xml`, `TripMapper.xml`: SQL
6. `db/migration`: 테이블

승인은 `approval/ApprovalService.java`, A4 양식은 `templates/paper/paper.html`에 있습니다. 자세한 설명은 [docs/changes/step-02-03.md](docs/changes/step-02-03.md)를 보세요.
로그인은 `config/SecurityConfig.java`와 `user/LoginUserDetailsService.java`를 보면 됩니다.

## 규칙

- 비밀번호는 `.env`에만 둡니다.
- 적용된 `V1`, `V2` 파일은 고치지 않고 `V3__이름.sql`을 추가합니다.
- SQL에 값을 넣을 때는 `#{}`만 씁니다.
