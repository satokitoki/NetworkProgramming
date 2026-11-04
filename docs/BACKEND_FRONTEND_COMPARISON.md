# 백엔드 / 프론트 대조 결과 (수정 전 기록)

이 문서는 통합 전 차이를 남긴 기록입니다. 아래 불일치는 현재 프론트에 반영했습니다.
최신 실행법과 계약은 frontend/README.md 및 docs/BACKEND_HANDOFF.md를 참고하세요.

확인일: 2026-11-04
백엔드: origin/main 72510cd / 프론트: frontend/chat-connection a956c07

원격 백엔드를 fetch하고 임시 폴더에 추출하여 확인했습니다.
프론트 소스에 병합하거나 백엔드를 수정하지 않았습니다.

## 결론

TCP, UTF-8, 줄바꿈 구분 방식과 기본 포트 5000은 같습니다.
로그인/방 입장 순서와 메시지 필드가 달라 지금 상태로는 바로 채팅할 수 없습니다.
기존 화면과 ChatConnection 통신 계층은 활용할 수 있습니다.

| 항목 | 백엔드 | 현재 프론트 | 필요한 작업 |
| --- | --- | --- | --- |
| 기본 통신 | TCP / UTF-8 / 한 줄 | 동일 | 유지 |
| 로그인 | LOGIN 후 LOGIN_OK/FAIL | TCP 접속 즉시 전송 허용 | 로그인 요청, 결과 처리, 활성화 시점 수정 |
| 메시지 | 종류/방/발신자/내용을 파이프로 구분 | 닉네임: 내용 | common.Message와 Protocol 사용 |
| 방 관리 | 목록/입장/퇴장/참여자 목록 | 고정 라운지 화면 | 방 선택/생성/입장/퇴장/참여자 UI |
| 발신자 | 서버가 로그인 닉네임으로 확정 | 문자열 앞에 닉네임 삽입 | 응답의 sender로 내 말풍선 판별 |
| 이모티콘 | EMOJI 번호 중계 | 미구현 | 선택 UI 및 번호별 이미지 계약 |
| 운세 | 같은 날짜/닉네임에 같은 결과, 방 전체 중계 | 준비 중 카드 | FORTUNE 요청/결과 UI |
| 미니게임 | 예정된 메시지 주석만 존재 | 준비 중 메뉴 | 게임 프로토콜 별도 합의 |
| 소스 구조 | src/common, src/server, src/client | frontend/src/chatchat/client | 공통 코드와 실행 경로 통일 |

## 실제 서버 검증 결과

백엔드를 Java 17 대상으로 컴파일하고 임시 포트의 실제 서버로 검증했습니다.
검증 후 테스트 소켓과 해당 서버 프로세스를 종료했습니다.

- 기존 프론트 방식으로 전송 → ERROR|||먼저 로그인하세요.
- 정상 로그인, 방 생성/입장, 참여자 목록 응답: 통과
- 두 사용자 한글 채팅, 내용 안의 파이프 보존, 서버의 발신자 확정: 통과
- 이모티콘 번호 중계: 통과 (이미지 렌더링 검증 아님)
- 같은 사용자 운세 반복 일치, 방 전체 운세 중계: 통과
- 중복 닉네임 거부, 방 퇴장, 퇴장 후 채팅 차단: 통과

두 사용자는 테스트 소켓입니다. 실제 Swing UI와의 연결 및 게임은 아직 검증하지 않았습니다.
기존 프론트 테스트는 임시 에코 서버 대상이므로 팀 서버 호환성을 보장하지 않습니다.

## 프론트가 따라야 할 흐름

1. TCP 연결
2. LOGIN||연홍| 전송
3. LOGIN_OK 확인 (LOGIN_FAIL이면 사유 표시)
4. ROOM_LIST 수신 및 방 선택
5. ROOM_JOIN|라운지|| 전송
6. 해당 방 USER_LIST에 내 닉네임이 들어온 것을 확인하고 채팅 활성화
7. CHAT|라운지||안녕하세요 전송
8. CHAT|라운지|연홍|안녕하세요 수신 후 내 말풍선 표시

주의:
- ROOM_JOIN_OK와 ROOM_EXIT_OK는 없습니다. SYSTEM/USER_LIST/ERROR와 로컬 방 상태를 조합해야 합니다.
- 닉네임/방 이름에는 쉼표, 파이프, CR/LF를 허용하지 않아야 합니다.
- Message.parse()는 최대 4필드만 나누어 payload 안의 파이프를 보존합니다.
- 운세는 개인 전용 응답이 아니라 방 전체에 공유됩니다.
- 현재 서버는 별도 이미지 에셋이 아닌 이모티콘 번호만 중계합니다.

## 코드 근거

백엔드 (72510cd):
- src/common/Protocol.java:11 — 기본 포트 및 메시지 종류
- src/common/Message.java:25 — parse/toLine
- src/server/ClientHandler.java:58 — 로그인 전 차단
- src/server/ClientHandler.java:73 — 로그인과 중복 검사
- src/server/ClientHandler.java:88 — 방 입장
- src/server/ClientHandler.java:109 — 방 소속 검사와 발신자 확정
- src/server/ClientHandler.java:119 — 운세의 방 전체 중계

프론트 (a956c07):
- frontend/src/chatchat/client/ChatWindow.java:272 — 접속 즉시 전송 활성화
- frontend/src/chatchat/client/ChatWindow.java:280 — ': ' 기준 수신 해석
- frontend/src/chatchat/client/ChatWindow.java:336 — 닉네임: 내용 전송
- frontend/run.ps1 및 .vscode/settings.json — frontend/src만 컴파일

## 다음 작업

1. 백엔드/공통 코드를 보존하며 원격 main 통합
2. src/common/Message.java와 Protocol.java를 복제하지 않고 공통 원본으로 사용
3. 컴파일 및 IDE 소스 경로 정리
4. 로그인 → 방 입장 → 채팅 연결
5. 오류 처리, 참여자 목록, 운세, 이모티콘 UI 연결
6. 실제 서버와 두 클라이언트로 통합 검증
7. 인형뽑기/화살 맞히기/풀뽑기 타자 게임 규칙 합의
8. 현재 메뉴에 남은 인형 쟁탈전/풀뽑기 퀴즈 문구 수정
