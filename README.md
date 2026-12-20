# 버드나무 Server

버드나무의 회원 인증, 재판 등록·검색·투표, 의견·답글·공감, 홈·숏폼 피드와 마이페이지에 필요한 API를 제공하는 서버 레포지토리입니다.

## 기술 스택

- Java 21
- Spring Boot 4.2
- Gradle
- Spring Data JPA
- MySQL Connector/J
- Springdoc OpenAPI / Swagger UI

## 프로젝트 시작하기

### 1. 사전 준비

Java 21이 필요합니다. 설치된 Java 버전은 다음 명령어로 확인할 수 있습니다.

```bash
java -version
```

프로젝트에 포함된 Gradle Wrapper를 사용하므로 Gradle을 별도로 설치하지 않아도 됩니다.

### 2. 저장소 클론

```bash
git clone https://github.com/UMC-Hackathon-11th-A/server.git
cd server
```

### 3. 로컬 MySQL과 환경 변수 준비

- DBMS: MySQL 8.4
- ORM: Spring Data JPA

#### 데이터베이스 생성

```sql
CREATE DATABASE project_db;
```

#### 환경 변수 설정

`.env.example`을 복사해 프로젝트 루트에 `.env`를 만들고 데이터베이스 연결 정보와 JWT 서명 키를 설정합니다.

```env
DB_HOST=localhost
DB_PORT=3306
DB_NAME=project_db
DB_USERNAME=
DB_PASSWORD=

# JWT
JWT_SECRET=

# 운영 크로스 사이트 설정 (로컬은 비워 두면 기본값 사용)
CORS_ALLOWED_ORIGINS=
REFRESH_COOKIE_SAME_SITE=Lax
REFRESH_COOKIE_SECURE=true
```

| 변수 | 설명 |
| --- | --- |
| `DB_HOST` | MySQL 호스트 (기본값 `localhost`) |
| `DB_PORT` | MySQL 포트 (기본값 `3306`) |
| `DB_NAME` | 사용할 데이터베이스 이름 (기본값 `project_db`) |
| `DB_USERNAME` | MySQL 사용자 이름 |
| `DB_PASSWORD` | MySQL 비밀번호 |
| `JWT_SECRET` | JWT 토큰 서명 키 (HS256 기준 32바이트 이상의 임의 문자열) |
| `CORS_ALLOWED_ORIGINS` | 브라우저에서 API 를 직접 호출할 프론트 Origin, 쉼표로 구분 (예: `https://app.example.com`). 비어 있으면 CORS 를 쓰지 않음(기본값, 로컬은 Vite 프록시 사용). 쿠키를 함께 보내므로 `*` 와 끝의 `/` 는 쓸 수 없음 |
| `REFRESH_COOKIE_SAME_SITE` | 리프레시 토큰 쿠키 SameSite: `Lax`(기본값) / `Strict` / `None`. 프론트와 API 가 다른 사이트면 `None` 이 필요하고, 이때 `REFRESH_COOKIE_SECURE` 는 `true` 여야 함(아니면 서버가 시작되지 않음) |
| `REFRESH_COOKIE_SECURE` | 리프레시 토큰 쿠키 Secure 여부: `true`(기본값). 로컬 http 에서 브라우저로 쿠키를 확인할 때만 `false` |

> 실제 값을 담은 `.env` 파일은 `.gitignore`에 등록되어 있으므로 저장소에 올리지 않습니다.

> 운영처럼 프론트(예: Vercel)와 API 도메인이 다르면 `CORS_ALLOWED_ORIGINS` 에 프론트 Origin 을, `REFRESH_COOKIE_SAME_SITE=None` 을 설정하고 API 를 HTTPS 로 제공해야 합니다. 서버는 nginx 같은 프록시 뒤에서 `X-Forwarded-*` 헤더로 원래 스킴(HTTPS)을 인식합니다(`server.forward-headers-strategy: framework`).

### 4. 서버 실행

Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

macOS / Linux:

```bash
./gradlew bootRun
```

### 5. 테스트 및 빌드

Windows PowerShell:

```powershell
.\gradlew.bat test
.\gradlew.bat build
```

macOS / Linux:

```bash
./gradlew test
./gradlew build
```

> Gradle이 Java 21을 사용할 수 있어야 합니다. DB 연결과 배포 환경 설정은 팀의 설정에 따라 달라질 수 있습니다.

## API 문서

- 로컬 Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- 배포 Swagger: [Swagger UI](https://api.umc-dopamine-a.p-e.kr/swagger-ui/index.html)

- 배포 상태 확인은 [상태 API](https://api.umc-dopamine-a.p-e.kr/api/health)에서 확인할 수 있습니다.

## 주요 동작

- 재판 작성은 제목 2~40자, 본문 1~2,000자, 서로 다른 선택지 2개를 받습니다.
- 상세 조회에서는 본문을 곧바로 볼 수 있고 판세와 의견은 투표 후 공개됩니다. 숏폼 미리보기는 조회수를 올리지 않습니다.
- 숏폼은 미투표 재판을 먼저 보여주며 전부 투표했을 때는 이미 투표한 재판을 보여줍니다. 마이페이지의 내 투표 목록은 최근 투표순입니다.
- `develop`에 변경 사항이 반영되면 GitHub Actions가 테스트·빌드 후 EC2에 배포합니다. 운영 데이터베이스는 MySQL RDS입니다.

## 칭호

투표·의견·공감 활동이 아래 조건을 충족하면 칭호가 자동으로 지급됩니다.

| 칭호 | 획득 조건 |
| --- | --- |
| 아묻따! | 작성한 활성 의견 없이 앞서는 선택지에 투표 |
| 독고다이 | 3표 이상인 재판에서 득표율이 3분의 1 이하인 선택지에 투표 |
| 프로 참견러 | 의견 1개 작성 |
| 혼돈의 제보자 | 같은 재판에 답글 2개 작성 |
| 안건 공장 | 내가 작성한 재판 2개에 각각 3표 이상 받기 |
| 계란으로 바위를… | 4표 이상인 재판에서 한 표 차로 뒤진 선택지에 투표해 동률 만들기 |
| 도를 아십니까? | 내 의견에 반대 선택지 투표자의 공감 2개 받기 |
| 황밸 | 내가 작성한 재판에서 2표 이상으로 동률 달성 |
| 제가 LA에 있을때… | 서로 다른 카테고리 2곳의 재판에 원댓글 작성 |
| 배설가 | 아직 공감이 없는 원댓글 3개 작성 |
| 이의 있음! | 공감 2개 이상·추천 상위 3개인 내 의견의 선택지가 4표 이상 재판에서 한 표 차 열세를 따라잡기 |

첫 칭호를 획득하면 대표 칭호로 자동 설정됩니다. 마이페이지의 칭호 화면에서 전체 목록과 획득 여부를 보고 대표 칭호를 변경할 수 있습니다. 발급받은 칭호와 최초 획득 시각은 보존됩니다. 투표·의견 작성 응답의 `earnedTitle`은 해당 요청을 한 회원이 새로 받은 칭호가 있을 때 첫 번째 이름을 반환합니다.

## 폴더 구조

```text
server/
├── src/
│   ├── main/
│   │   ├── java/com/umc/dopamine/
│   │   │   ├── controller/        # HTTP 요청 및 응답 처리
│   │   │   ├── dto/               # 요청·응답 데이터 객체
│   │   │   ├── entity/            # 데이터 모델
│   │   │   ├── global/            # 공통 설정·인증·오류 처리
│   │   │   ├── repository/        # 데이터 접근
│   │   │   ├── service/           # 비즈니스 로직
│   │   │   └── DopamineApplication.java
│   │   └── resources/
│   │       └── application.yaml   # 애플리케이션 설정
│   └── test/                      # 테스트 코드
├── CONTRIBUTING.md                # 협업 규칙
├── README.md
├── .env.example                   # 환경 변수 예제
├── build.gradle                   # 의존성 및 빌드 설정
├── gradlew                        # Gradle Wrapper: macOS / Linux
└── gradlew.bat                    # Gradle Wrapper: Windows
```

- 빈 폴더는 Git에서 추적할 수 있도록 `.gitkeep`을 사용합니다.
- 기능 구현에 따라 패키지와 파일은 추가될 수 있습니다.

## 개발자별 주요 담당 기능

| 담당자 | 주요 기능 |
| --- | --- |
| 제온 | 회원가입과 중복 확인, 로그인·토큰 재발급·로그아웃, 회원 탈퇴 |
| 욱 | 재판 등록, 카테고리·게시판·제목 검색, 공통 인기 점수 집계, 의견 작성·수정 |
| 제니 | 재판 상세와 조회수, 투표와 판세 공개, 내 정보 조회·닉네임 변경·대표 칭호 설정 |
| 국 | 의견·답글 조회와 정렬, 베스트 의견, 의견 삭제, 좋아요·취소 |
| 레드 | 홈 인기 게시물, 숏폼 피드와 재판 미리보기, 내 활동 요약·목록, 레벨·칭호 |

## 협업 규칙

브랜치 전략, 커밋 컨벤션, 코딩 컨벤션 및 PR 규칙은
[CONTRIBUTING.md](./CONTRIBUTING.md)를 참고해 주세요.

## 관련 링크

- [웹 저장소](https://github.com/UMC-Hackathon-11th-A/web)
- [ERD Cloud](https://www.erdcloud.com/d/hNtFEFLEezb24um7D)
