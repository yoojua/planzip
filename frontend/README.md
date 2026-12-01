# plan.zip 프론트엔드 로컬 실행

React 화면이 같은 Origin의 `/api/setup`을 호출하면 Vite가 Spring MVC에 전달한다. 처음 준비하는 PC에는 Node.js 24.12.0, npm 11.6.2, Chrome 또는 Edge, 개발용 인증서가 필요하다. Spring 서버 실행 방법은 [백엔드 가이드](../backend/README.md)에 있다.

## 1. 브라우저용 인증서 준비

Windows PowerShell에서 처음 한 번 실행한다. `mkcert`가 이미 설치되어 있으면 설치 단계는 건너뛴다.

~~~powershell
winget install --id FiloSottile.mkcert --exact
~~~

새 PowerShell에서 다음 명령을 실행한다. `mkcert -install`은 이 개발 PC가 로컬 발급 기관을 신뢰하도록 등록하므로 Windows 신뢰 확인 창이 뜰 수 있다. 아래 설정은 신뢰 대상을 Windows 저장소로 한정한다. [mkcert 공식 문서](https://github.com/FiloSottile/mkcert#supported-root-stores)

~~~powershell
$certDir = Join-Path $env:LOCALAPPDATA 'planzip\certs'
New-Item -ItemType Directory -Force -Path $certDir | Out-Null
$env:TRUST_STORES = 'system'
mkcert -install
mkcert -cert-file "$certDir\localhost.pem" -key-file "$certDir\localhost-key.pem" localhost 127.0.0.1 ::1
~~~

Vite는 위 두 파일을 기본 경로에서 읽는다. 다른 위치의 PEM 파일을 쓰려면 개발 서버를 띄울 터미널에서 `$env:PLANZIP_TLS_CERT`와 `$env:PLANZIP_TLS_KEY`에 각 파일의 절대 경로를 지정한다. 인증서와 개인 키는 PC마다 생성하여 저장소 밖에 둔다. `mkcert -CAROOT`에 있는 CA 개인 키도 해당 PC에만 보관한다. 배포 빌드는 인증서 없이 실행할 수 있다.

## 2. 화면과 API 실행

백엔드 가이드에 따라 Spring을 먼저 실행한다. 두 번째 PowerShell에서 저장소 루트로 이동한 뒤 실행한다.

~~~powershell
Set-Location .\frontend
npm.cmd ci
npm.cmd run dev
~~~

Chrome에서 `https://localhost:5173`을 열면 **연결됨**과 **plan.zip 서버가 ready로 응답했습니다.**가 표시된다. 개발자 도구의 Network 탭을 연 뒤 **다시 확인**을 눌러 `GET /api/setup`의 URL, HTTP 200, JSON 응답 및 `X-Request-Id`를 확인한다. 같은 ID로 Spring 로그를 찾을 수 있다. 서버는 해당 터미널에서 `Ctrl+C`로 종료한다.

| 증상 | 확인 순서 |
| --- | --- |
| Vite 시작 시 인증서 파일을 찾을 수 없음 | 위 명령으로 생성한 두 파일의 이름과 경로, 현재 터미널의 환경변수를 확인한다. |
| 브라우저에 인증서 경고가 뜸 | 접속 호스트가 `localhost`인지, 이 PC의 mkcert CA로 발급했는지 확인한 뒤 브라우저를 다시 연다. |
| 화면은 열리지만 연결 실패가 표시됨 | 첫 터미널에서 Spring의 8080 포트 기동 로그를 확인한다. Spring이 준비되면 화면에서 **다시 확인**을 누른다. |
| 5173 포트가 사용 중이라고 뜸 | 해당 포트를 점유한 기존 개발 서버를 확인한다. `strictPort`가 잘못된 Origin에서 실행되는 것을 방지한다. |

## 3. 코드와 요청 경로

1. `src/app/main.tsx`가 TanStack Query의 클라이언트를 만들고 페이지를 렌더링한다.
2. `src/pages/setup/SetupPage.tsx`가 대기·성공·실패 상태와 다시 확인 버튼을 표시한다.
3. `src/shared/api/setup.ts`가 상대 경로로 요청하고 상태 코드와 응답 구조를 검사한다. 의존 방향은 `app → pages → shared`다. `features`와 `entities`는 해당 기능이 생길 때 추가한다.

브라우저가 보는 화면과 API의 스킴·호스트·포트는 모두 `https`, `localhost`, `5173`이다. Vite는 TLS를 종료하고 루프백의 `http://127.0.0.1:8080/api/setup`에 전달한다. 이 구조에서는 브라우저용 별도 CORS 허용 목록 없이도 같은 Origin 요청을 보낼 수 있다. [Vite 프록시 설정](https://vite.dev/config/server-options#server-proxy)

## 타입 검사·빌드와 린트

~~~powershell
npm.cmd run lint
npm.cmd run build
~~~

빌드 명령은 TypeScript 검사 후 `dist`에 정적 파일을 만든다. HTTPS 프록시를 통한 통합 확인에는 `npm.cmd run dev`를 사용한다.
