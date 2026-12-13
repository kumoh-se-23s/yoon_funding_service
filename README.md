# 크라우드펀딩 (CrowdFunding)

서버와 클라이언트가 공통 프로토콜(`global`)로 요청과 응답을 주고받는 구조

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

### `global/network` - TCP 통신 프로토콜 (바이너리 헤더 + 데이터)

```
global/network
├─ Protocol.java        헤더 상수 (Type, Group, Code, 최대 블록 수 등)
├─ Message.java         메시지 하나 = 고정 헤더 4B + SubHeads + 데이터 (bitsToByte / byteToBits, readFully)
├─ MessageIO.java       More Message 비트가 0 이 될 때까지 이어 읽기 / 여러 메시지 보내기
├─ MessageCode.java     HandlingCode ↔ (Group, Code) 대응표
├─ DtoCodec.java        요청·응답 DTO ↔ 블록 변환 (필드 하나 = 데이터 하나)
├─ Response.java        클라이언트가 받은 결과 (성공 코드 + 응답 DTO / 실패 코드)
└─ ResultBody.java      결과-실패 메시지의 데이터 (ErrorCode 번호)
```

메시지 형식 (팀 프로토콜 포멧 문서 기준)

```
| More(4bit) Block Count(4bit) | SubHeads Length(1B) | Type(4bit) Group(4bit) | Code(1B) |   <- 고정 헤더 4B
| 블록1 SubHeads: 데이터마다 길이 4B ... | 블록2 SubHeads ... |                             <- 4B + BlockCount × SubHeadsLength
| 블록1 데이터 ... | 블록2 데이터 ... |
```

- Type : 요청 0x1, 응답 0x2, 결과 0x3 / Group, Code 는 `MessageCode` 참고
- SubHead 는 데이터 하나의 길이 4B (int, 이미지도 그대로 담음, `0xFFFFFFFF` = null) / 한 블록에 데이터 최대 63개 / 한 메시지의 블록은 모두 같은 구조
- DTO 하나 = 블록 하나. 목록 필드는 부모 블록에 개수를 넣고, 원소는 뒤따르는 블록으로 보냄
- 같은 구조 블록은 한 메시지에 최대 15개, 넘거나 구조가 바뀌면 More Message = 1 로 다음 메시지에 이어서 보냄
- 처리 성공 -> 응답(0x2) + 같은 Group/Code + 응답 DTO / 처리 실패 -> 결과(0x3) Group 0x0 Code 0x02 + ErrorCode 번호

### `server/network`, `client/network` - 소켓

```
server
├─ ServerApp.java              서버 실행 (핸들러 등록 + 펀딩 자동 마감 스케줄 + 소켓 서버)
└─ network/
   ├─ FundingServer.java       ServerSocket. 접속마다 스레드 하나 (main 스레드는 accept 만)
   ├─ ClientSession.java       연결 하나 담당: 수신 -> 처리 -> 송신 반복, 정상/비정상 종료 처리, 로그인 정리
   ├─ RequestDispatcher.java   (Group, Code) -> 핸들러 호출, 로그인 필요 검사, 잘못된 요청 처리
   └─ SessionRegistry.java     접속 중인 로그인 사용자 (같은 계정 중복 로그인 방지)
server/handler/UserHandler.java          회원가입, 로그인, 로그아웃, 개인정보 보기/수정
server/handler/ProjectQueryHandler.java  프로젝트 기본조회(0x21), 펀딩 현황(메이커 0x3/0x24, 관리자 0x8/0x24)

client
├─ ClientApp.java              클라이언트 실행 (로그인 전 메뉴 -> 사용자 유형별 메뉴), 받은 사진은 downloads 폴더에 저장
├─ ConcurrencyClient.java      혼자서 동시 신청 상황 만들어 볼 때 쓰는 테스트용 (연결 여러 개로 같은 리워드 신청)
└─ network/ServerConnection.java   서버 연결, 요청 보내고 응답 받기, 정상 종료(shutdownOutput -> EOF -> close)
```

### `client` - 사용자가 보는 화면

```
client/view
├─ ConsoleInput.java    콘솔 입력 (숫자·문자열·예/아니오)
├─ TablePrinter.java    목록을 표로 출력 (한글 폭은 JLine 으로 계산)
├─ ResultView.java      성공/실패 응답 메시지 출력
├─ UserClientView.java  시작 메뉴, 유형별 메뉴, 회원가입·로그인·내 정보·개인정보 수정 화면
└─ ...ClientView.java   기능별 입력·결과 화면
```

## 요청 처리 흐름

```
[client/view]  입력 → 요청 DTO 생성
      ▼
[client/network]  ServerConnection.request : DTO -> 메시지 -> TCP 송신
      ▼
[server/network]  ClientSession(접속마다 스레드) -> RequestDispatcher : 메시지 -> DTO, 로그인 검사
      ▼
[server/handler]  유저 유형 검사(RoleGuard) → 서비스 호출 → HandlerResult
      ▼
[server/service]  업무 규칙 검사, 트랜잭션(커밋/롤백)
      ▼
[server/persistence]  DAO → MyBatis 매퍼 → SQL Provider → MySQL
      ▲
      └─ 실패 시 FundingException → ErrorHandler 가 ErrorCode 로 응답
[server/network]  HandlerResult -> 응답 메시지 (실패면 결과-실패 메시지) -> TCP 송신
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

### 서버 / 클라이언트 (TCP)

1. DB 를 켠다 (`crowdfunding-db/README.md`)
2. 서버 실행 : `server/ServerApp.java` 의 `main()` 실행
   - 인자 : `[포트]` (기본 5000), `--no-schedule` 을 붙이면 펀딩 자동 시작/마감을 끔
   - 시작할 때 다른 컴퓨터에서 접속할 IP 주소를 콘솔에 출력
3. 클라이언트 실행 : 각 컴퓨터에서 `client/ClientApp.java` 의 `main()` 실행 (한 컴퓨터에서 여러 개 띄워도 됨)
   - 인자 : `[서버IP] [포트]` (기본 `localhost 5000`)
   - IntelliJ : Run -> Edit Configurations -> Program arguments 에 `192.168.0.10 5000` 처럼 입력
   - 사진 보기를 하면 클라이언트 실행 위치의 `downloads/` 폴더에 저장되고 창으로 보여줌
4. 동시 신청 : 여러 컴퓨터에서 같은 리워드를 신청하면 서버가 접속마다 스레드로 처리하고 리워드 행 잠금으로 수량 넘게 안 팔리게 막음
   - 컴퓨터가 한 대뿐일 때는 `client/ConcurrencyClient.java` 로 같은 상황을 만들어 볼 수 있음

다른 컴퓨터에서 접속할 때는 서버 컴퓨터의 Windows 방화벽에서 TCP 5000 포트를 허용해야 합니다.

```powershell
# 관리자 PowerShell (서버 컴퓨터)
New-NetFirewallRule -DisplayName "CrowdFunding 5000" -Direction Inbound -Protocol TCP -LocalPort 5000 -Action Allow
```

### 콘솔 테스트

- 팀 공용 테스트: `server/Main.java` 의 `main()` 에서 실행할 테스트의 주석을 풀고 실행
- CHJ 담당 기능 테스트: `src/main/java/testMainCHJ.java` 실행 (메뉴에서 직접 입력)
- 명령줄 빌드 (PowerShell)

```powershell
.\gradlew build
```
