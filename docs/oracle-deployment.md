# 파페리코 ERP 독립 Oracle 배포

## 구성

모아줘 저장소의 운영 문서를 참고했다. 모아줘는 Ubuntu 서버의 127.0.0.1:1521/FREEPDB1과 MOA_APP 계정을 사용한다. 파페리코는 **다른 컨테이너, 다른 DB 파일, 다른 계정**을 사용한다.

| 항목 | 모아줘(기존, 변경 금지) | 파페리코(신규) |
|---|---|---|
| 호스트 | yjsv (192.168.0.27) | 같은 서버 |
| 포트(로컬만) | 1521 | 1522 |
| 서비스 | FREEPDB1 | FREEPDB1(별도 컨테이너 내부) |
| 앱 계정 | MOA_APP | PAPERICO_APP |
| Podman 컨테이너 | moa-oracle | paperico-oracle |
| 데이터 볼륨 | 기존 볼륨 | paperico-oracle-data |
| 라이선스 | 기존 구성 | Oracle Free |

Oracle Free 설치 전 서버의 가용 메모리/디스크를 확인한다. 새 컨테이너는 DB 메모리 외에도 OS/컨테이너 자원이 필요하다. DB 포트를 외부에 노출하지 않는다.

## 실제 서버 구성 (2026-12-31 확인)

Ubuntu 서버는 Docker가 아닌 **rootless Podman**을 사용한다. 모아줘와 파페리코 모두 기존 Oracle 공식 이미지를 재사용한다. 실제 파페리코 컨테이너는 paperico-oracle, 로컬 포트 1522, 볼륨 paperico-oracle-data로 생성되어 healthy 상태이며, FREEPDB1의 PAPERICO_APP 계정도 생성되었다. 비밀번호는 서버의 ~/.config/paperico-oracle/app.env에 저장되어 있다. 기존 MOA 컨테이너는 수정하지 않는다.

Windows 개발 PC에서 프로젝트의 다음 스크립트를 실행하여 비밀번호를 출력하지 않고 .env를 갱신한 다음 SSH 터널을 개설한다.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\Connect-PapericoOracle.ps1
```

터널을 유지한 채 별도 PowerShell에서 ERP를 실행한다.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'oracle'
.\gradlew.bat bootRun
```

Flyway 마이그레이션 및 ERP 기능은 실제 연결 후 검증한다. 현재 서버에 컨테이너가 이미 있으므로 아래 대체 Docker 구성으로 중복 설치하지 않는다.

## 대체 환경에서 최초 설치 (Docker 개발 환경 전용)

1. 기존 MOA와 별도 디렉터리에 이 ERP의 소스를 배치한다. 예: /home/yj/paperico-erp. 기존 MOA 파일, .env 및 볼륨은 수정하지 않는다.
2. 배치된 디렉터리에서 아래 명령으로 서버 환경 파일을 준비한다. 기존 파일이 있으면 덮어쓰지 않는다.

```bash
cd /home/yj/paperico-erp
umask 077
test -f .env || cp .env.example .env
chmod 600 .env
nano .env
```

.env에 다음 키를 입력한다. 비밀번호는 서로 다른 강력한 값을 사용하고, Git이나 채팅에 올리지 않는다. compose .env 및 Spring properties 양쪽에서 안전하게 해석할 수 있는 충분히 긴 영숫자 비밀번호를 권장한다.

```dotenv
ERP_ORACLE_HOST=127.0.0.1
ERP_ORACLE_PORT=1522
ERP_ORACLE_SERVICE=FREEPDB1
ERP_ORACLE_PASSWORD=<새로운 앱 비밀번호>
ERP_ORACLE_ADMIN_PASSWORD=<새로운 관리자 비밀번호>
ADMIN_LOGIN_ID=<ERP 초기 관리자 아이디>
ADMIN_PASSWORD=<ERP 초기 관리자 비밀번호>
```

3. 새 포트가 이미 사용 중이면 중단한다. 기존 MOA 컨테이너를 중지하거나 제거하지 않는다.

```bash
docker ps --format '{{.Names}} {{.Ports}}'
ss -ltn | grep ':1522 ' || true
free -h
df -h .
docker compose -f compose.oracle.yaml up -d --wait --wait-timeout 600
docker compose -f compose.oracle.yaml ps
```

4. JDK 17 및 Gradle 의존성이 준비되었으면 앱을 빌드하고 실행한다. 기본 Oracle 프로필에서 Flyway가 ERP 전용 계정에 신규 테이블을 생성한다.

```bash
bash gradlew clean bootJar
SPRING_PROFILES_ACTIVE=oracle java -jar build/libs/e-approval-0.0.1-SNAPSHOT.jar
```

별도 터미널에서 로컬 HTTP 주소 127.0.0.1:8080을 확인한다. 서비스 자동 실행은 실제 경로, JDK 위치, 역방향 프록시를 확인한 다음 구성한다. 인증 없이 접속되는지 여부만으로 DB 검증이 끝난 것은 아니다.

## 개발 PC에서 접속(SSH 터널)

서버에 DB가 먼저 준비된 후 Windows에서 별도 터미널을 열어 연결한다.

```powershell
ssh -N -L 11522:127.0.0.1:1522 yj@192.168.0.27
```

개발 PC .env에는 ERP_ORACLE_HOST=127.0.0.1, ERP_ORACLE_PORT=11522, ERP_ORACLE_SERVICE=FREEPDB1 및 ERP_ORACLE_PASSWORD를 설정한다. 기존 1521 포트(MOA)는 사용하지 않는다. 실제 운영 DB로 개발 테스트를 실행하지 말고 별도 시험용 DB를 준비한다.

## 데이터와 검증

- Oracle 마이그레이션은 신규 스키마 전용이며 PostgreSQL 마이그레이션 파일은 유지한다. 기존 PostgreSQL 자료가 있다면 **전환 전에 백업, 별도 데이터 이관, 행 수·금액·승인 및 파일 해시 대조가 필요하다.** 본 구성만 실행하면 자료가 자동 이관되지 않는다.
- 영수증, 승인 PDF, 서명 등 files 폴더는 DB와 함께 백업한다. 기존 V12에는 일부 레거시 BLOB 컬럼도 있으므로 DB 사용량을 확인한다.
- Oracle Free는 사용자 데이터 12GB 제한 및 공식 지원/패치 제한이 있으므로 장기 운영 계획에 반영한다.
- 실제 테스트는 ERP 전용 시험 DB에서 Oracle 마이그레이션 20개, 로그인, 결재번호 동시 생성, 전표 작성/승인, 영수증 업로드, 명세서 수입, 회계 마감, PDF 및 백업/복원을 검증한다.
- 테스트가 끝나기 전 운영 자료를 입력하거나 PostgreSQL을 제거하지 않는다.
- PostgreSQL 기존 개발 환경은 `SPRING_PROFILES_ACTIVE=postgresql`로 실행할 수 있다. 두 DB에 동시에 쓰지 않는다.
- 데이터 볼륨을 지우는 `docker compose down -v`는 운영에서 금지한다.
