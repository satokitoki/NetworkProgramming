# 치이카와톡 (팀 ChatChat)

Java 소켓 기반 치이카와 테마 채팅 + 미니게임. 네트워크프로그래밍 팀프로젝트.

- 백엔드(서버): 김민주
- 프론트엔드(Swing 클라이언트): 차연홍

## 폴더 구조

```
src/
  common/      서버와 클라이언트가 같이 쓰는 코드 (Message, Protocol) ← 둘 다 수정 전 상의하기
  server/      서버 (김민주)
  client/      클라이언트 위치 안내 (실제 코드는 아래 frontend/src/)
frontend/
  src/chatchat/client/  Swing 클라이언트 (차연홍)
  tests/               실제 서버 + Swing 통합 테스트
  testclient/  화면 없이 서버를 테스트하는 콘솔 클라이언트
```

## 실행 방법 (IntelliJ)

1. `server/ChatServer`의 main 실행 → 콘솔에 "서버 시작. 포트 5000" 표시
2. `testclient/ConsoleClient`의 main 실행 (여러 개 실행하면 여러 사용자)
3. 닉네임 입력 후 `/join 치이카와방` → 채팅 입력

> IntelliJ에서 ConsoleClient를 2개 이상 동시에 띄우려면: 실행 설정(Edit Configurations) → Modify options → Allow multiple instances 체크

## 통신 규칙

- 한 줄 = 메시지 하나, 형식은 `종류|방이름|보낸사람|내용`
- 문자 인코딩은 반드시 **UTF-8** (한글 깨짐 방지)
- 보낸사람은 서버가 로그인한 닉네임으로 채운다 (클라이언트가 보낸 값은 무시)

| 종류 | 방향 | 예시 | 설명 |
|---|---|---|---|
| LOGIN | C→S | `LOGIN\|\|민주\|` | 닉네임으로 로그인 |
| LOGIN_OK / LOGIN_FAIL | S→C | `LOGIN_FAIL\|\|\|이미 사용 중인 닉네임입니다.` | 로그인 결과 |
| ROOM_LIST | C→S, S→C | `ROOM_LIST\|\|\|방1,방2` | 방 목록 |
| ROOM_JOIN | C→S | `ROOM_JOIN\|치이카와방\|\|` | 방 입장 (없으면 생성) |
| ROOM_EXIT | C→S | `ROOM_EXIT\|치이카와방\|\|` | 방 퇴장 |
| USER_LIST | S→방 | `USER_LIST\|치이카와방\|\|민주,연홍` | 방 참여자 목록 |
| CHAT | C→S→방 | `CHAT\|치이카와방\|민주\|안녕` | 채팅 |
| EMOJI | C→S→방 | `EMOJI\|치이카와방\|민주\|3` | 이모티콘 번호 |
| SYSTEM | S→방 | `SYSTEM\|치이카와방\|\|연홍님이 입장했습니다.` | 안내 |
| FORTUNE | C→S, S→방 | `FORTUNE\|치이카와방\|민주\|오늘의 운세...` | 오늘의 운세 |
| ERROR | S→C | `ERROR\|\|\|참여하지 않은 방입니다` | 오류 |

게임 메시지(인형뽑기, 화살 맞히기, 풀뽑기 타자 게임)는 구현하면서 이 표에 추가한다.

## Swing 클라이언트 실행

JDK 17 이상이 필요합니다. 저장소 전체를 VS Code로 열면 서버/클라이언트 실행 구성이 있습니다.
Java 확장이 없다면 PowerShell에서 실행할 수 있습니다.

서버 (첫 번째 터미널):

    .\run-server.ps1

클라이언트 (별도 터미널, 여러 번 실행 가능):

    .\frontend\run.ps1

서버 주소/포트와 닉네임을 입력하고 '서버 접속'을 누릅니다.
로그인 성공 후 방 이름을 입력해 '입장'을 누릅니다. 없는 방은 서버가 만듭니다.
방 목록에서 참여 중인 방을 선택하면 해당 방의 대화로 전환됩니다.
다른 사용자가 새로 만든 방은 '새로고침'으로 목록에 반영합니다.
채팅/표정/운세는 방 입장이 확인된 후 사용할 수 있습니다.

- [프론트엔드 안내](frontend/README.md)
- [서버 연동 안내](docs/BACKEND_HANDOFF.md)
- 표정은 현재 번호별 텍스트 표현입니다. 치이카와 이미지 에셋은 아직 연결하지 않았습니다.
- 운세는 현재 방 전체에 공유됩니다.
- 게임 3종은 준비 중 메뉴이며 실제 게임 로직은 없습니다.
- 이전 원형 코드는 상위 폴더에 남아 있습니다. 작업/실행은 이 팀 저장소의 frontend를 기준으로 합니다.

통합 테스트 (임시 포트에서 실제 백엔드 프로세스와 Swing 두 개를 실행 후 정리):

    .\frontend\test.ps1
