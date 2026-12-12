# 크라우드펀딩 (CrowdFunding)

Java + Gradle + MySQL 로 만드는 크라우드펀딩 콘솔 프로그램입니다.
서버와 클라이언트가 공통 프로토콜(`global`)로 요청과 응답을 주고받는 구조입니다.

- DB 실행 방법은 [crowdfunding-db/README.md](crowdfunding-db/README.md)를 보세요.

## 폴더 구조

```
CrowdFunding
├─ build.gradle                 의존성·빌드 설정 (팀 공용)
├─ settings.gradle
├─ gradlew, gradlew.bat         Gradle Wrapper (Gradle 설치 없이 빌드)
├─ gradle/wrapper/              Wrapper 가 사용할 Gradle 버전
├─ crowdfunding-db/             MySQL Docker 설정 (docker-compose, 초기 스키마 SQL)
└─ src
   ├─ main
   │  ├─ java
   │  │  ├─ global/             클라이언트·서버 공통 코드
   │  │  ├─ server/             서버 코드
   │  │  ├─ client/             클라이언트 코드 (CLI 화면)
   │  │  └─ testMainCHJ.java    CHJ 담당 기능 직접 입력 테스트
   │  └─ resources
   │     ├─ config/             DB 연결 설정 (db.properties, mybatis-config.xml)
   │     └─ images/             프로젝트·리워드 이미지
   └─ test/java/                JUnit 테스트
```

### `global` - 클라이언트와 서버가 같이 쓰는 프로토콜

```
global/protocol
├─ HandlingCode.java    요청 종류 (예: 301 리워드 신청, 331 프로젝트 상세보기)
├─ SuccessCode.java     성공 응답 코드
├─ ErrorCode.java       실패 응답 코드 (예: 4002 서포터만 가능, 4303 수량 부족)
├─ dto/                 요청(...Request) / 응답(...Response) DTO
│  └─ item/             응답 안의 목록 한 줄 (SupportItem, ReviewItem, RewardItem)
└─ type/                프로토콜에서 쓰는 enum (FundingState, DetailAction, SupportListFilter)
```

### `server` - 요청을 받아 처리하는 쪽

```
server
├─ Main.java            팀 공용 콘솔 테스트 (test01, test05 ~ test10)
├─ handler/             요청 하나를 받아 처리하고 HandlerResult(성공 코드+응답 / 실패 코드)로 돌려줌
├─ service/             업무 규칙, 트랜잭션 처리
├─ persistence/
│  ├─ PooledDataSource.java          JDBC 커넥션 풀 (DBCP)
│  ├─ MyBatisConnectionFactory.java  MyBatis SqlSessionFactory, 매퍼 등록
│  ├─ dao/              DB 접근 (JDBC 또는 MyBatis 매퍼 호출)
│  ├─ dto/              DB 조회 결과를 담는 객체
│  ├─ mapper/           MyBatis 매퍼 인터페이스 (어노테이션, @Results/@ResultMap/@SelectKey)
│  └─ provider/         매퍼가 실행할 SQL 을 만드는 클래스 (mapper XML 대신)
├─ domain/              서버 내부 도메인 (UserRole, ProgressStatus, ApprovalStatus, Project)
├─ error/               FundingException(ErrorCode 를 담은 예외), ErrorHandler(예외 → 실패 응답)
├─ exception/           공용 예외 (BusinessException, DataAccessException 등)
├─ util/                ServerLog(요청 처리 과정을 서버 콘솔에 출력), PasswordUtil
└─ view/                서버 쪽 콘솔 화면 (ProjectView, UserView 등)
```

### `client` - 사용자가 보는 화면

```
client/view
├─ ConsoleInput.java    콘솔 입력 (숫자·문자열·예/아니오)
├─ TablePrinter.java    목록을 표로 출력 (한글 폭은 JLine 으로 계산)
├─ ResultView.java      성공/실패 응답 메시지 출력
└─ ...ClientView.java   기능별 입력·결과 화면
```

## 요청 처리 흐름

```
[client/view]  입력 → 요청 DTO 생성
      │   (통신 계층: 별도 담당)
      ▼
[server/handler]  유저 유형 검사(RoleGuard) → 서비스 호출 → HandlerResult
      ▼
[server/service]  업무 규칙 검사, 트랜잭션(커밋/롤백)
      ▼
[server/persistence]  DAO → MyBatis 매퍼 → SQL Provider → MySQL
      ▲
      └─ 실패 시 FundingException → ErrorHandler 가 ErrorCode 로 응답
[client/view]  응답 DTO → 결과 출력 (목록은 표)
```

처리 단계는 `ServerLog` 가 서버 콘솔에 남깁니다.

```
[20:12:18.597][main] <요청 수신>  : 리워드 신청 (user=6, supporter) projectId=4, rewardId=6, 수량=1
[20:12:18.601][main]   -> 트랜잭션 시작 (autoCommit=false)
[20:12:18.610][main]   -> 리워드 행 잠금 요청: SELECT ... FOR UPDATE (rewardId=6)
...
[20:12:18.640][main] <처리 성공>  : 리워드 신청 supportId=21, 금액=30000 ...
```

## 실행

- 팀 공용 테스트: `server/Main.java` 의 `main()` 에서 실행할 테스트의 주석을 풀고 실행
- CHJ 담당 기능 테스트: `src/main/java/testMainCHJ.java` 실행 (메뉴에서 직접 입력)
- 명령줄 빌드 (PowerShell)

```powershell
.\gradlew build
```
