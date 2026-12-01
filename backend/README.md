# plan.zip 백엔드 로컬 실행

JDK 21과 Gradle Wrapper 9.9.2로 Spring Boot 4.2.0 애플리케이션 하나를 실행한다. 02장의 `GET /api/setup`은 브라우저에서 Spring까지 요청이 도착했는지 확인한다. 이 경로에는 DB 접속 정보나 인증 비밀값이 필요하지 않다.

## 1. Spring 실행

저장소 루트에서 PowerShell을 열고 실행한다. 처음에는 Wrapper와 의존성을 내려받기 위한 인터넷 연결이 필요하다.

~~~powershell
Set-Location .\backend
.\gradlew.bat test bootJar
.\gradlew.bat bootRun
~~~

`127.0.0.1:8080`에서 시작한다. 다른 터미널의 `curl.exe -i http://127.0.0.1:8080/api/setup`으로 직접 확인할 수 있다. 브라우저로 두 프로젝트를 함께 확인하려면 [프론트엔드 가이드](../frontend/README.md)를 따른다. 서버는 실행 터미널에서 `Ctrl+C`로 종료한다.

| 요청 | 확인할 결과 |
| --- | --- |
| `GET /api/setup` | HTTP 200, `{"application":"plan.zip","status":"ready"}`, 응답 헤더 `X-Request-Id` |
| `GET /api/unknown` | HTTP 404, `application/problem+json`, 본문의 `requestId`와 응답 헤더의 ID 일치 |
| `POST /api/setup` | HTTP 405, `Allow`에 GET 포함 |

`bootstrap.web` 패키지에서 `SetupController`가 첫 응답을 만들고 `RequestIdFilter`가 요청마다 UUID를 발급한다. 오류 시 `ApiErrorController`가 원래 HTTP 상태를 유지하고 같은 ID를 반환한다. 응답의 ID를 검색하면 그 요청의 서버 로그를 찾을 수 있다.

## 2. 모듈 경계

모든 모듈은 단일 Spring 프로세스로 배포한다. 모듈 이름은 업무 소유권을 나타낸다.

| 모듈 | 소유하는 책임 |
| --- | --- |
| identity | 회원, 로그인, 인증 상태 |
| planning | 버킷리스트, 만다라트, 비전보드 등 계획 |
| focus | 집중 타이머와 집중 기록 |
| community | 게시글·댓글·좋아요 |
| media | 파일과 업로드 생명주기 |
| dashboard · administration | 업무 모듈이 공개한 기능을 조합하는 조회·관리 |

예를 들어 `planning`이 파일 정보를 필요로 하면 `media.api`의 서비스에 파일 ID를 전달하고 DTO를 받는다. `media.infrastructure`의 Repository나 JPA Entity를 참조하면 저장 구조 변경이 호출 모듈까지 전파된다. `ModuleBoundaryTest`는 타 모듈 내부 참조, `shared`에서 업무 모듈로의 의존, 최상위 패키지 사이의 순환을 검사한다. 업무 코드는 해당 기능의 챕터에서 추가한다.

## 3. MySQL과 Redis 직접 준비

아래는 개발자가 직접 실행할 로컬 인프라 예시다. MySQL에는 업무 데이터를 유지하고, Redis는 후속 인증 챕터에서 Refresh 상태를 저장한다. 이 구성의 Redis는 재시작 시 상태가 비워진다. 두 서비스의 호스트 포트는 루프백에만 공개한다. [Docker 포트 설정](https://docs.docker.com/engine/network/port-publishing/)

1. PowerShell에서 아래 명령으로 저장소 밖의 준비 폴더를 연다.

~~~powershell
$infraDir = Join-Path $env:LOCALAPPDATA 'planzip\infra'
New-Item -ItemType Directory -Path $infraDir -Force | Out-Null
Set-Location $infraDir
~~~

2. 그 폴더에 `mysql-root.txt`와 `mysql-app.txt`를 만들고, 각각 다른 개발용 비밀번호를 한 줄로 저장한다(UTF-8, BOM 없음). 같은 폴더에 아래 내용을 `compose.yaml`로 저장한다. 각 서비스는 필요한 비밀번호 파일만 마운트한다. [Compose 시크릿](https://docs.docker.com/compose/how-tos/use-secrets/) · [MySQL 이미지 환경 설정](https://hub.docker.com/_/mysql)

~~~yaml
name: planzip-local
services:
  mysql:
    image: mysql:8.0.46
    ports:
      - "127.0.0.1:3306:3306"
    environment:
      MYSQL_DATABASE: planzip
      MYSQL_USER: planzip
      MYSQL_ROOT_PASSWORD_FILE: /run/secrets/mysql_root
      MYSQL_PASSWORD_FILE: /run/secrets/mysql_app
    secrets:
      - mysql_root
      - mysql_app
    volumes:
      - mysql_data:/var/lib/mysql
  redis:
    image: redis:8.2.11-alpine
    command: ["redis-server", "--save", "", "--appendonly", "no"]
    ports:
      - "127.0.0.1:6379:6379"
secrets:
  mysql_root:
    file: ./mysql-root.txt
  mysql_app:
    file: ./mysql-app.txt
volumes:
  mysql_data:
~~~

3. 같은 PowerShell에서 실행한다. MySQL은 첫 기동 시 초기화가 끝날 때까지 잠시 걸린다.

~~~powershell
docker compose up -d
docker compose ps
docker compose exec mysql mysql -u planzip -p -D planzip -e "SELECT 1"
docker compose exec redis redis-cli PING
~~~

MySQL 프롬프트에 앱 계정의 비밀번호를 입력해 `1`을, Redis에서 `PONG`을 확인한다. DBeaver는 호스트 `127.0.0.1`, 포트 `3306`, 데이터베이스·사용자 `planzip`으로 접속한다. 사용 후 `docker compose stop`으로 멈춘다. 기존 MySQL 볼륨에는 최초 초기화 때의 계정과 비밀번호가 유지된다.

개발 비밀번호와 인증서 개인 키는 이 PC의 저장소 외부에 둔다. 이후 배포 환경은 별도의 비밀값을 주입하고, 프론트엔드에 전달되는 `VITE_*` 변수에는 공개 가능한 값만 넣는다.
