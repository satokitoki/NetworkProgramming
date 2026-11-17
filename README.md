# 치이카와톡 (팀 ChatChat)

Java 소켓 기반 치이카와 테마 채팅 + 미니게임. 네트워크프로그래밍 텀프로젝트.

- 백엔드(서버): 김민주
- 프론트엔드(JavaFX 클라이언트): 차연홍

| 채팅 | 인형뽑기 |
|---|---|
| ![채팅](docs/screenshots/chat.png) | ![인형뽑기](docs/screenshots/claw.png) |
| **화살 표적** | **풀뽑기 타자 퀴즈** |
| ![화살 표적](docs/screenshots/arrow.png) | ![풀뽑기 타자 퀴즈](docs/screenshots/typing.png) |

## 폴더 구조

```
common/   서버와 클라이언트가 같이 쓰는 코드 (Message, Protocol, DollCatalog) ← 수정 전 둘이 상의하기
server/   서버 (ChatServer, ClientHandler, Room, 게임들) + 콘솔 테스트 클라이언트, 자동 점검(SmokeTest)
client/   JavaFX 클라이언트 (화면: client/ui, 통신: client/net, 상태: Session)
docs/     통신 규약 (PROTOCOL.md)
```

## 실행 방법

JDK 17 이상이 필요합니다. 처음 실행할 때 Gradle과 JavaFX를 자동으로 내려받습니다.

```
gradlew :server:run       서버 실행 (포트 5000)
gradlew :client:run       클라이언트 실행 (여러 개 띄우면 여러 사용자)
gradlew :server:console   화면 없는 콘솔 클라이언트
gradlew :server:smokeTest 실제 소켓으로 로그인/채팅/인형뽑기/화살 게임 흐름 자동 점검
```

Windows는 `gradlew.bat`, macOS/Linux는 `./gradlew`를 씁니다.
IntelliJ에서는 저장소 폴더를 열면 Gradle 프로젝트로 인식합니다. 오른쪽 Gradle 탭에서 위 작업을 실행할 수 있습니다.

## 인형뽑기

- ←/→ 키(또는 ◀ ▶ 버튼)로 집게를 움직이고 스페이스(또는 '여기서 뽑기!')로 내립니다.
- 기계 안에는 치이카와 인형 6종이 2~3개씩 들어 있습니다. 인형 배치와 성공 여부는 **서버가 정합니다**.
- 인형 중앙에 맞출수록 잘 잡힙니다. 레어/전설 인형은 더 잘 미끄러집니다.
- 같은 방 사람들은 서버의 기계 하나를 같이 씁니다. 누가 뽑으면 다른 사람 화면에서도 그 인형이 사라지고 새 인형이 채워집니다.
- 방에 들어가 있지 않으면 나만의 기계를 씁니다.
- 뽑은 인형은 도감에 쌓이고(서버 `data/collections.txt`에 저장), 채팅방에서 이모티콘으로 보낼 수 있습니다.

### 인형 이미지 넣기

치이카와 캐릭터 그림은 저장소에 포함하지 않았습니다. 지금은 색깔별 기본 봉제인형이 보입니다.
`client/src/main/resources/client/dolls/` 폴더에 번호별 PNG(투명 배경, 정사각형 권장)를 넣으면 자동으로 그 그림이 쓰입니다.

| 번호 | 인형 | 등급 |
|---|---|---|
| 0 | 치이카와 | 일반 |
| 1 | 하치와레 | 일반 |
| 2 | 우사기 | 일반 |
| 3 | 쿠리만쥬 | 레어 |
| 4 | 모몽가 | 레어 |
| 5 | 랏코 | 전설 |

예: `client/src/main/resources/client/dolls/0.png`

## 방 친구들과 미니게임

채팅방 오른쪽 '방 친구들과 미니게임'에서 엽니다. 누군가 시작하면 같은 방 사람 모두의 화면이 게임으로 바뀝니다.

- **화살 표적**: 마우스로 조준하고 클릭(또는 ←/→, 스페이스)해서 화살을 쏩니다. 벽과 장애물에 튕겨 표적을 맞히면 1점 + 튕긴 횟수만큼 보너스. 60초 동안 점수 대결. 혼자서도 연습할 수 있습니다.
- **풀뽑기 타자 퀴즈**: 한컴타자연습 '산성비'처럼 하늘에서 단어가 떨어집니다. 땅에 닿기 전에 입력하고 Enter. 같은 단어는 먼저 친 사람이 1점. 2명 이상일 때 시작할 수 있습니다.

점수 판정은 모두 서버가 합니다.

## 디자인, 글꼴

- 색과 스타일: `client/src/main/resources/client/app.css`
- 글꼴: 본문 [Pretendard](https://github.com/orioncactus/pretendard), 제목/버튼/숫자 [Jua](https://fonts.google.com/specimen/Jua). 둘 다 SIL Open Font License라 함께 배포할 수 있고, 라이선스 파일이 `client/src/main/resources/client/fonts/`에 있습니다. 컴퓨터에 따로 설치하지 않아도 됩니다.

## 통신 규약

한 줄 = 메시지 하나, 형식은 `종류|방이름|보낸사람|내용`, UTF-8.
전체 목록은 [docs/PROTOCOL.md](docs/PROTOCOL.md)에 있습니다. 상수는 `common/Protocol.java`에 모여 있습니다.

## 테스트 시 옵션

서버 실행 시 옵션으로 바꿀 수 있습니다. 예: `gradlew :server:run -Dclaw.win=100`

- `-Dclaw.win=100` 인형에 닿기만 하면 무조건 성공 (연출 확인용)
- `-Dclaw.cooldown=0` 연속 뽑기 간격 없애기
- `-Dcollection.file=경로` 도감 저장 파일 위치
- `-Dtyping.seconds=20` 풀뽑기 타자 퀴즈 시간 줄이기
- `-Darrow.seconds=20` 화살 표적 게임 시간 줄이기
- `-Darrow.min=2` 화살 표적 게임 최소 인원 (기본 1명)
