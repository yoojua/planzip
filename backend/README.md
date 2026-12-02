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

### 3.1. PowerShell에서 준비 폴더 열기

이 예시에서는 Compose 설정과 개발용 비밀번호 파일을 저장소 밖의 같은 폴더에 둔다. Docker Desktop을 실행하고 PowerShell에서 다음 명령을 입력한다.

~~~powershell
$infraDir = Join-Path $env:LOCALAPPDATA 'planzip\infra'
New-Item -ItemType Directory -Path $infraDir -Force | Out-Null
Set-Location $infraDir
Get-Location
~~~

경로가 `C:\Users\JUA\AppData\Local\planzip\infra`로 표시되면 준비가 끝났다. 이후 명령은 이 폴더에서 실행한다.

### 3.2. 비밀번호 파일 2개와 compose.yaml 준비하기

**① 파일을 만든다.** 아래 명령은 없는 파일만 생성하므로 이전에 입력한 비밀번호와 설정을 그대로 사용할 수 있다.

~~~powershell
foreach ($file in 'mysql-root.txt', 'mysql-app.txt', 'compose.yaml') {
    if (-not (Test-Path -LiteralPath $file)) {
        New-Item -ItemType File -Path $file | Out-Null
    }
}
~~~

**② MySQL 비밀번호를 저장한다.** 먼저 `notepad .\mysql-root.txt`로 관리자용 파일을 열고, 관리자 비밀번호만 한 줄로 입력한다. 따옴표나 `password=` 접두어 없이 입력하고 마지막 글자 바로 뒤에서 `Ctrl+S`로 저장한다. 인코딩은 UTF-8(BOM 없음)을 사용한다.

이어서 `notepad .\mysql-app.txt`를 열어 다른 비밀번호를 같은 방법으로 저장한다. 이 값은 아래에서 SQL을 실행하거나 DBeaver로 접속할 때 쓰는 **`planzip` 앱 계정의 비밀번호**다. 이미 초기화한 MySQL 볼륨에서는 이 파일을 바꿔도 기존 계정의 비밀번호가 자동 변경되지 않는다.

**③ `notepad .\compose.yaml`을 열고 다음 내용을 저장한다.** MySQL은 첫 기동 때 `planzip` 데이터베이스와 앱 계정을 만들고, 데이터를 `mysql_data` 볼륨에 보관한다. Redis는 후속 인증 챕터에서 Refresh 상태를 보관하며 이 로컬 설정에서는 재시작하면 데이터가 비워진다. [Compose 시크릿](https://docs.docker.com/compose/how-tos/use-secrets/) · [MySQL 이미지 환경 설정](https://hub.docker.com/_/mysql)

~~~yaml
name: planzip-local
services:
  mysql:
    image: mysql:8.0.46
    ports:
      - "127.0.0.1:3307:3306"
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

`127.0.0.1:3307:3306`에서 `3307`은 Windows에서 접속할 포트이고, `3306`은 컨테이너 안에서 MySQL이 사용하는 포트다. 두 서비스 모두 이 PC의 루프백 주소에만 포트를 공개한다. [Docker 포트 설정](https://docs.docker.com/engine/network/port-publishing/)

**④ 파일 이름과 설정을 확인한다.**

~~~powershell
Get-ChildItem -File | Select-Object Name, Length
docker compose config --quiet
~~~

세 파일의 이름이 위와 같고 각각의 `Length`가 0보다 큰지 확인한다. Compose 검사에서 오류 메시지 없이 프롬프트로 돌아오면 다음 단계로 진행한다.

### 3.3. 컨테이너 실행과 접속 확인

**① 두 서비스를 실행한다.**

~~~powershell
docker compose up -d
docker compose ps
~~~

`mysql`과 `redis` 두 행에서 상태가 `Up`인지 확인한다. MySQL의 포트 표시는 `127.0.0.1:3307->3306/tcp`, Redis는 `127.0.0.1:6379->6379/tcp`다.

이전에 `127.0.0.1:3306`에서 `ports are not available` 오류가 났고 Redis만 떠 있다면, `compose.yaml`의 MySQL 포트가 위 예시처럼 `127.0.0.1:3307:3306`으로 저장됐는지 확인한다. 다음 명령으로 MySQL에만 변경을 적용한다.

~~~powershell
docker compose up -d mysql
docker compose ps
~~~

**② 앱 계정으로 SQL을 실행한다.**

~~~powershell
docker compose exec mysql mysql -u planzip -p -D planzip -e "SELECT 1;"
~~~

`Enter password:`가 뜨면 `mysql-app.txt`에 저장한 비밀번호를 입력하고 Enter를 누른다. 입력하는 동안 화면에 글자나 별표가 표시되지 않는 것이 정상이다. 결과 표에 **`1`**이 나오면 앱 계정으로 `planzip` 데이터베이스에 접속해 SQL을 실행한 것이다. 이 명령은 컨테이너 안에서 실행되므로 Windows 포트를 지정할 필요가 없다.

첫 기동 직후 연결 오류가 나면 `docker compose logs --tail 30 mysql`로 초기화 상태를 확인하고, 서버가 준비된 뒤 SQL 명령을 다시 실행한다. Windows의 DBeaver에서는 호스트 `127.0.0.1`, 포트 **`3307`**, 데이터베이스와 사용자 `planzip`, 앱 계정 비밀번호로 접속한다.

**③ Redis 응답을 확인한다.**

~~~powershell
docker compose exec redis redis-cli PING
~~~

**MySQL에서 `1`, Redis에서 `PONG`이 나오면 검증 완료다.** 실습이 끝나면 같은 폴더에서 `docker compose stop`으로 두 서비스를 멈춘다.

개발 비밀번호와 인증서 개인 키는 이 PC의 저장소 외부에 둔다. 이후 배포 환경은 별도의 비밀값을 주입하고, 프론트엔드에 전달되는 `VITE_*` 변수에는 공개 가능한 값만 넣는다.
