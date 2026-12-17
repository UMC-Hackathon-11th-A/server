# ⚖️ 도파민 재판소 Server

재판 글과 투표, 의견 등의 기능을 제공하기 위한 도파민 재판소의 백엔드 서버입니다.

> 현재 프로젝트 초기 설정 및 기능 개발 단계입니다.

## 기술 스택

- Java 21
- Spring Boot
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

### 3. 서버 실행

Windows PowerShell:

```powershell
.\gradlew.bat bootRun
```

macOS / Linux:

```bash
./gradlew bootRun
```

### 4. 테스트 및 빌드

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
- 배포 Swagger: [Swagger UI](http://15.135.10.125/swagger-ui/index.html)

> 배포 주소와 API 동작 여부는 서버 배포 상태에 따라 달라질 수 있습니다.

## 데이터베이스

- DBMS: MySQL 8.4
- ORM: Spring Data JPA

### 데이터베이스 생성

```sql
CREATE DATABASE project_db;
```

### 환경변수 설정

`.env.example`을 복사해 프로젝트 루트에 `.env`를 만들고 데이터베이스 연결 정보와 JWT 서명 키를 설정합니다.

```env
DB_HOST=localhost
DB_PORT=3306
DB_NAME=project_db
DB_USERNAME=
DB_PASSWORD=

# JWT
JWT_SECRET=
```

| 변수 | 설명 |
| --- | --- |
| `DB_HOST` | MySQL 호스트 (기본값 `localhost`) |
| `DB_PORT` | MySQL 포트 (기본값 `3306`) |
| `DB_NAME` | 사용할 데이터베이스 이름 (기본값 `project_db`) |
| `DB_USERNAME` | MySQL 사용자 이름 |
| `DB_PASSWORD` | MySQL 비밀번호 |
| `JWT_SECRET` | JWT 토큰 서명 키 (HS256 기준 32바이트 이상의 임의 문자열) |

> 실제 값을 담은 `.env` 파일은 `.gitignore`에 등록되어 있으므로 저장소에 올리지 않습니다.

## 폴더 구조

```text
server/
├── src/
│   ├── main/
│   │   ├── java/com/umc/dopamine/
│   │   │   ├── controller/        # HTTP 요청 및 응답 처리
│   │   │   ├── dto/               # 요청·응답 데이터 객체
│   │   │   ├── entity/            # 데이터 모델
│   │   │   ├── repository/        # 데이터 접근
│   │   │   ├── service/           # 비즈니스 로직
│   │   │   └── DopamineApplication.java
│   │   └── resources/
│   │       └── application.yaml   # 애플리케이션 설정
│   └── test/                      # 테스트 코드
├── CONTRIBUTING.md                # 협업 규칙
├── README.md
├── build.gradle                   # 의존성 및 빌드 설정
├── gradlew                        # Gradle Wrapper: macOS / Linux
└── gradlew.bat                    # Gradle Wrapper: Windows
```

- 빈 폴더는 Git에서 추적할 수 있도록 `.gitkeep`을 사용합니다.
- 기능 구현에 따라 패키지와 파일은 추가될 수 있습니다.

## 협업 규칙

브랜치 전략, 커밋 컨벤션, 코딩 컨벤션 및 PR 규칙은
[CONTRIBUTING.md](./CONTRIBUTING.md)를 참고해 주세요.

## 관련 링크

- [웹 저장소](https://github.com/UMC-Hackathon-11th-A/web)
- [ERD Cloud](https://www.erdcloud.com/d/Yh28BreBE5BX5kkpF)