# 왁뿌셔뿌셔 (팀 ChatChat)

Java 소켓 기반 왁뿌(왁스 뿌시기) 테마 채팅 + 미니게임. 네트워크프로그래밍 텀프로젝트.

- 백엔드(서버): 김민주
- 프론트엔드(JavaFX 클라이언트): 차연홍

## 폴더 구조

```
common/   서버와 클라이언트가 같이 쓰는 코드 (Message, Protocol, ToyCatalog, ArrowPhysics) ← 수정 전 둘이 상의하기
server/   서버 (ChatServer, ClientHandler, Room, ClawMachine, ArrowGame, TypingGame) + 콘솔 테스트 클라이언트, 자동 점검(SmokeTest)
client/   JavaFX 클라이언트 (화면: client/ui, 통신: client/net, 상태: Session)
docs/     통신 규약 (PROTOCOL.md)
```

## 실행 방법

JDK 17 이상(17, 21, 25 등)이 필요합니다. 처음 실행할 때 Gradle 9.1, JavaFX, 동글 글꼴을 자동으로 내려받으므로 인터넷이 연결되어 있어야 합니다.

```
gradlew :server:run       서버 실행 (포트 5000)
gradlew :client:run       클라이언트 실행 (여러 개 띄우면 여러 사용자)
gradlew :server:console   화면 없는 콘솔 클라이언트
gradlew :server:smokeTest 실제 소켓으로 로그인/채팅/뽑기/화살 게임 흐름 자동 점검
```

Windows는 `gradlew.bat`, macOS/Linux는 `./gradlew`를 씁니다.
- IntelliJ: 저장소 폴더를 열면 Gradle 프로젝트로 인식합니다. 오른쪽 Gradle 탭에서 위 작업을 실행합니다.
- Eclipse: `File → Import → Gradle → Existing Gradle Project`에서 저장소 폴더를 고릅니다. (Eclipse에 기본으로 들어 있는 Buildship 사용) `Gradle Tasks` 창에서 `server > application > run`, `client > application > run`을 실행합니다.

## 왁뿌 뽑기

- ←/→ 키(또는 ◀ ▶ 버튼)로 집게를 움직이고 스페이스(또는 '여기서 뽑기!')로 내립니다.
- 기계 안에는 왁뿌 장난감 6종이 2~3개씩 들어 있습니다. 배치와 성공 여부는 **서버가 정합니다**.
- 왁뿌볼 중앙에 맞출수록 잘 잡힙니다. 레어/전설은 왁스가 미끌미끌해서 더 잘 미끄러집니다.
- 같은 방 사람들은 서버의 기계 하나를 같이 씁니다. 누가 뽑으면 다른 사람 화면에서도 그 왁뿌볼이 사라지고 새것이 채워집니다.
- 방에 들어가 있지 않으면 나만의 기계를 씁니다.
- 뽑은 왁뿌는 도감에 쌓이고(서버 `data/collections.txt`에 저장), 채팅방에서 이모티콘으로 보낼 수 있습니다.

| 번호 | 왁뿌 | 등급 |
|---|---|---|
| 0 | 딸기 왁뿌볼 | 일반 |
| 1 | 민트초코 왁뿌볼 | 일반 |
| 2 | 버터 말랑이 | 일반 |
| 3 | 라벤더 젤리볼 | 레어 |
| 4 | 솜사탕 구름 | 레어 |
| 5 | 무지개 왁뿌볼 | 전설 |

왁뿌 그림은 모두 코드(`client/ui/ToyArt.java`)로 직접 그린 오리지널 디자인입니다.
`client/src/main/resources/client/toys/0.png`처럼 번호별 PNG를 넣으면 그 그림으로 바뀝니다. (이미지 파일은 저장소에 올리지 않습니다)

## 방 친구들과 미니게임

채팅방 오른쪽 '방 친구들과 미니게임'에서 엽니다. 누군가 시작하면 같은 방 사람 모두의 화면이 게임으로 바뀝니다.

- **화살 표적**: 마우스로 조준하고 클릭(또는 ←/→, 스페이스)해서 화살을 쏩니다. 사탕 막대와 벽에 튕겨 표적을 맞히면 1점 + 튕긴 횟수만큼 보너스. 60초 점수 대결. 혼자서도 연습할 수 있습니다.
- **왁스 깨기 타자 퀴즈**: 한컴타자연습 '산성비'처럼 단어가 적힌 말랑이가 하늘에서 떨어집니다. 바닥에 닿기 전에 입력하고 Enter를 누르면 '파삭' 깨집니다. 같은 단어는 먼저 친 사람이 1점. 2명 이상일 때 시작할 수 있습니다.

점수 판정은 모두 서버가 합니다.

## 디자인, 글꼴, 소리

- 테마: 파스텔 사탕색. 색과 스타일은 `client/src/main/resources/client/app.css`의 `.root` 변수에서 바꿉니다.
- 글꼴: 모든 글자를 [동글(Dongle)](https://fonts.google.com/specimen/Dongle)(SIL Open Font License) 하나로 통일했습니다. 동글은 글자가 작게 보이는 글꼴이라 `Theme.SCALE`만큼 크기를 키워 쓰고, 화면 제목은 글자마다 다른 파스텔색에 진한 보라 테두리를 두른 사탕 글씨(`Theme.candyTitle`)와 구름 배지(`Theme.cloudBadge`)로 꾸몄습니다.
- 리소스 정책: 글꼴·이미지 같은 리소스 파일은 저작권 문제로 저장소에 올리지 않습니다.
  - **(임시) 키보드 효과음 `client/src/main/resources/client/sounds/key-1~6.wav`는 팀 작업 편의를 위해 잠시 올려 두었습니다. 최종 제출 전에 반드시 지웁니다.** 파일이 없으면 코드로 만든 '딸깍' 소리가 대신 납니다. 동글 글꼴은 처음 빌드할 때 Gradle(`client/build.gradle`의 `downloadFonts`)이 Google Fonts 공식 저장소에서 자동으로 내려받고, 받지 못하면 설치된 한글 글꼴로 실행됩니다. 왁뿌 그림, 아이콘, 효과음은 모두 코드로 만들어서 별도 파일이 없습니다.
- 효과음: 왁스가 '파삭' 깨지는 소리, '뿅', '뭉' 소리를 소리 파일 없이 코드(`client/ui/SoundFx.java`)로 만들어 재생합니다.

## 통신 규약

한 줄 = 메시지 하나, 형식은 `종류|방이름|보낸사람|내용`, UTF-8.
전체 목록은 [docs/PROTOCOL.md](docs/PROTOCOL.md)에 있습니다. 상수는 `common/Protocol.java`에 모여 있습니다.

## 테스트 시 옵션

서버 실행 시 옵션으로 바꿀 수 있습니다. 예: `gradlew :server:run -Dclaw.win=100`

- `-Dclaw.win=100` 왁뿌볼에 닿기만 하면 무조건 성공 (연출 확인용)
- `-Dclaw.cooldown=0` 연속 뽑기 간격 없애기
- `-Dcollection.file=경로` 도감 저장 파일 위치
- `-Dtyping.seconds=20` 왁스 깨기 타자 퀴즈 시간 줄이기
- `-Darrow.seconds=20` 화살 표적 게임 시간 줄이기
- `-Darrow.min=2` 화살 표적 게임 최소 인원 (기본 1명)
