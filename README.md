# 치이카와톡 (팀 ChatChat)

Java 소켓 기반 치이카와 테마 채팅 + 미니게임. 네트워크프로그래밍 팀프로젝트.

- 백엔드(서버): 김민주
- 프론트엔드(Swing 클라이언트): 차연홍

## 폴더 구조

```
src/
  common/      서버와 클라이언트가 같이 쓰는 코드 (Message, Protocol) ← 둘 다 수정 전 상의하기
  server/      서버 (김민주)
  client/      Swing 클라이언트 (차연홍)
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

게임 메시지(인형 쟁탈전, 화살 표적 맞히기, 풀뽑기 타자 퀴즈)는 구현하면서 이 표에 추가한다.
