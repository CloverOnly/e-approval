# 파페리코 ERP 웹 운영 배포

확정 도메인: **https://paperiko.cloveronly.com**

기존 모아줘의 운영 서버와 HTTPS 터널 방식을 참고한다. 기존 서비스, DB, 도메인, 터널의 기존 라우팅은 변경하지 않는다. 신규 호스트명에 대한 라우팅만 추가한다. 8081 포트 및 실제 터널 관리 방식은 서버에서 조회하여 확인한 뒤 진행한다.

| 항목 | 모아줘(기존) | 파페리코 ERP |
| --- | --- | --- |
| 운영 서버 | yjsv / 192.168.0.27 | 동일 |
| 서비스 주소 | https://moa.cloveronly.com | https://paperiko.cloveronly.com |
| 웹 포트(로컬) | 4317 | 8081 (사용 가능 확인 필요) |
| 앱 디렉터리 | /home/yj/moa | /home/yj/paperiko-erp |
| Git 저장소 | 기존 moa 저장소 | https://github.com/CloverOnly/e-approval.git |
| 운영 소스 | 기존 디렉터리 | /home/yj/paperiko-erp/source |
| 사용자 서비스 | moa.service | paperiko-erp.service |
| Oracle 포트(로컬) | 1521 | 1522 |
| Oracle 계정 | MOA_APP | PAPERICO_APP |

## 1. 운영 서버 사전 점검 (변경 없음)

기존 SSH 접속 방식으로 운영 서버에 로그인한 뒤 실행한다.

```bash
hostname
id -un
java -version
systemctl --user is-active moa.service moa-tunnel.service
systemctl --user show moa-tunnel.service -p FragmentPath --value
ss -ltn | grep -E ':(4317|8081|1522)[[:space:]]' || true
podman ps --format '{{.Names}} {{.Status}} {{.Ports}}'
free -h
df -h "$HOME"
loginctl show-user "$USER" -p Linger
```

이미 설치한 JRE 17에 더해 서버에서 Git 소스를 빌드하기 위한 JDK 17(컴파일러)을 준비한다. Ubuntu에서는 `sudo apt update` 후 `sudo apt install openjdk-17-jdk-headless git`을 실행하고 `java -version`, `javac -version`을 확인한다. 기존 시스템 Java 설정을 임의로 바꾸거나 모아줘 서비스를 변경하지 않는다. 신규 포트가 이미 사용 중이거나 메모리/디스크가 부족하면 배포를 중단한다. 기존 Oracle 컨테이너 `paperico-oracle`과 포트 1522를 사용하고 새 DB를 만들지 않는다.

## 2. Git 저장소 기반 최초 설치

개발 PC에서 Java 17로 검증하고 변경 내용을 리뷰한다. 기존 작업 중인 변경사항을 임의로 커밋하거나 푸시하지 않는다. 배포할 내용을 승인한 후 GitHub `main`에 커밋·푸시하고 그 전체 SHA를 기록한다.

```powershell
.\gradlew.bat test bootJar
git status --short
git rev-parse HEAD
```

Oracle 통합 테스트는 전용 시험 DB에서 수행한다. 운영 계정을 테스트에 연결하지 않는다. 기존 PostgreSQL 자료나 로컬 `files` 자료가 필요하면 먼저 일관된 백업 및 이관 검증을 실시한다. 이 과정은 자동 이관하지 않는다. 서버에서 `bootJar`를 실행하는 것은 사전 시험 환경에서의 테스트를 대체하지 않는다.

서버에 접속해 최초 디렉터리를 준비한다.

```bash
umask 077
install -d -m 700 "$HOME/paperiko-erp" "$HOME/paperiko-erp/files" "$HOME/.config/systemd/user"
```

설치된 JDK 17의 실제 절대 경로를 확인한 후 `~/paperiko-erp/java` 심볼릭 링크를 만든다. 이미 링크가 있다면 임의 변경하지 말고 실제 JDK 설치 경로를 확인한다.

```bash
JAVA_DIR=$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")
if [ ! -e "$HOME/paperiko-erp/java" ] && [ ! -L "$HOME/paperiko-erp/java" ]; then
    ln -s "$JAVA_DIR" "$HOME/paperiko-erp/java"
fi
"$HOME/paperiko-erp/java/bin/javac" -version
```

기존 모아줘와 별개의 Git 저장소 읽기 권한을 준비한다(비공개 저장소라면 ERP 전용 읽기 전용 deploy key 또는 승인된 자격 증명). 토큰을 명령어 URL에 넣거나 기존 모아줘 키/강제 명령을 변경하지 않는다. 다음 명령은 저장소의 접근 권한이 준비되어 있고 Java 17 변경 및 배포 파일이 `main`에 반영된 경우에 실행한다.

```bash
cd "$HOME/paperiko-erp"
git clone --branch main https://github.com/CloverOnly/e-approval.git source
git -C source rev-parse HEAD
```

SSH 전용 Git 접근이 구성된 경우 `git@github.com:CloverOnly/e-approval.git`을 대신 사용할 수 있다. 이미 `source`가 있으면 재클론하거나 삭제하지 않고 저장소와 상태부터 확인한다. 이제부터 JAR는 서버가 Git 커밋에서 직접 생성하므로 SCP로 전달할 필요가 없다. `.env`와 `files`는 Git 소스 디렉터리 외부에 보관한다.

```bash
cd "$HOME/paperiko-erp"
if [ ! -e .env ]; then install -m 600 source/deploy/server.env.example .env; fi
chmod 600 .env
nano .env
```

`.env`에 전용 DB 비밀번호를 비공개로 설정한다. DB 주소는 `127.0.0.1:1522/FREEPDB1`이다. 개발 PC의 SSH 터널 포트 11522를 사용하지 않는다. 초기 관리자도 강력한 고유 암호를 사용하고 기존 DB에 계정이 있는 경우 그 계정으로 로그인한다.

## 3. 최초 실행 및 자동 실행

기존 자료가 있으면 DB와 `files`를 먼저 일관되게 백업하고 복구 방법을 확인한다. Flyway는 앱 시작 시 스키마를 변경할 수 있으므로 앱 JAR만 되돌려도 DB 변경이 취소되는 것은 아니다. 리뷰와 테스트를 통과한 승인 SHA가 백업까지 확인된 경우에만 배포한다.

```bash
cd "$HOME/paperiko-erp"
install -m 700 source/scripts/paperiko-release.sh "$HOME/paperiko-erp/paperiko-release"
install -m 644 source/deploy/paperiko-erp.service "$HOME/.config/systemd/user/paperiko-erp.service"
systemctl --user daemon-reload
# 개발 PC에서 확인한 승인된 전체 SHA를 입력한다.
read -r -p 'Approved main SHA: ' APPROVED_SHA
./paperiko-release check "$APPROVED_SHA"
# 백업/복원 검증 및 운영 배포 승인 후에만 다음 두 줄을 실행한다.
printf '%s\n' "$APPROVED_SHA" > .backup-approved-sha
./paperiko-release deploy "$APPROVED_SHA"
```

배포 스크립트는 승인 SHA가 원격 `main`의 현재 끝인지 확인하고, 해당 커밋을 별도 임시 폴더에 추출해 Java 17 JAR를 빌드한다. 기존 JAR가 있으면 보존하고 ERP 서비스만 시작/재시작한 뒤 로컬 로그인 페이지 HTTP 200을 확인한다. 실패 시 `.release-in-progress`가 남아 재배포를 막는다. 이전 JAR와 DB/파일 상태를 확인하고 복구한 뒤 운영자가 기록을 정리한다. 모아줘 서비스나 Oracle 컨테이너는 변경하지 않는다.

`Linger=yes` 상태인지 확인한다. 그렇지 않으면 별도의 관리자 권한으로 설정 여부를 협의한다. 재부팅 후에도 구동하는지 검증한다.

## 4. HTTPS 도메인 연결 (외부 공개 전 승인 및 검증)

현재 `moa-tunnel.service`의 실제 터널 제공자와 관리 방식을 확인한다. 기존 터널에 신규 호스트명을 추가할 수 있다면 아래 **매핑만** 추가한다. 모아줘 항목, 기존 인증정보 및 기본 라우팅은 보존한다. 관리형 터널이면 관리 콘솔에서 등록한다.

| 설정 | 값 |
| --- | --- |
| 공개 호스트명 | `paperiko.cloveronly.com` |
| Origin 서비스 | `http://127.0.0.1:8081` |
| 사용자 접속 | HTTPS |

회사 회계자료가 있는 서비스이므로 직원 허용 목록 등 터널의 접근 정책(가능하면 MFA)을 먼저 구성한다. README에 로그인 실패 잠금 미구현으로 명시되어 있으므로 제한 없는 외부 공개는 보류한다. TLS/forwarded header의 정상 전달, 유효한 인증서, 안전한 쿠키, 로그아웃, 권한별 접근 제한을 검증한다. 앱의 웹 포트 8081 및 Oracle 포트 1522는 인터넷에 직접 노출하지 않는다. 터널의 요청 크기 제한과 영수증 다중 업로드도 검증한다.

```bash
curl --silent --show-error -I https://paperiko.cloveronly.com/login
systemctl --user is-active moa.service moa-tunnel.service paperiko-erp.service
```

접근 정책이 있는 경우 인증된 브라우저에서 최종 확인한다. 모아줘 사용자 접속도 다시 점검한다. 로그인, 신규 결재, 사용자별 문서 접근 제한, 첨부파일/PDF, 카드 내역, DB 저장, 백업 및 복원 검증 후 직원에게 안내한다.

## 5. 이후 업데이트

새 기능은 검증 후 GitHub `main`에 반영하고 새 커밋 SHA로 `paperiko-release check` → 백업 확인 → `paperiko-release deploy`를 반복한다. 운영 폴더의 JAR가 자동 교체되고 서비스만 재시작된다. 배포 도구/서비스 파일 변경은 리뷰 후 별도로 설치한다. 서버 Git 소스를 직접 수정하지 않는다.

`.github/workflows/paperiko-production-deploy.yml`은 모아줘처럼 수동 승인 형태의 GitHub Actions 배포를 준비한 파일이다. 다음 구성 전에는 실행하지 않는다.

- ERP 전용 self-hosted runner (`self-hosted`, `linux`, `paperiko-deploy`) 등록
- ERP 전용 SSH 키와 `paperiko-release` SSH 별칭(호스트 키 고정), Ubuntu 서버에서 `~/paperiko-erp/paperiko-release`만 실행할 수 있는 강제 명령 구성
- GitHub 저장소 접근 범위 및 runner 권한 제한, 배포 SHA 및 백업 승인 절차 확인
- Actions의 `check` 모드부터 실행한 후 검증된 커밋만 `deploy` 모드로 요청

기존 모아줘의 runner, SSH 키/별칭/강제 명령 및 배포 스크립트를 임의 변경하지 않는다.
