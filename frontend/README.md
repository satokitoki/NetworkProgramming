# 치이카와톡 · ChatChat

차연홍 담당 프론트엔드의 시작 프로젝트입니다. Java 표준 라이브러리와 Swing을 사용합니다.

## 준비 환경

- JDK 17 이상 (`java -version`, `javac -version`으로 확인)
- 선택: VS Code와 Extension Pack for Java
- 외부 라이브러리나 별도 빌드 도구는 필요하지 않습니다.

## 실행

PowerShell에서 이 폴더를 연 뒤 실행합니다.

```powershell
.\run.ps1
```

스크립트 실행이 정책에 의해 제한되면 설정을 바꾸지 않고 다음 명령으로 실행할 수 있습니다.

```powershell
javac --release 17 -encoding UTF-8 -d out src/chatchat/client/*.java
java -cp out chatchat.client.ChatClientMain
```

VS Code의 Java 확장이 설치돼 있으면 `ChatClientMain.java`의 Run 또는 실행 구성을 사용할 수도 있습니다.

## 현재 범위

- 대화 표시 영역, 메시지 입력창, 전송 버튼
- 사이드바·프로필·말풍선·크림/파스텔 테마의 Swing 커스텀 UI
- 창 폭이 좁아지면 게임·운세 보조 패널을 숨겨 채팅 영역 확보
- 닉네임·서버 주소·포트 입력, 접속 및 연결 종료
- 버튼 클릭과 Enter 입력으로 메시지 전송
- 서버 없이 사용하는 별도 로컬 연습 모드
- 빈 메시지 전송 방지, 최근 메시지로 자동 스크롤
- 접속 중·접속됨·연결 실패·서버 종료 상태 표시
- 통신은 작업 스레드에서 실행하고 Swing 화면은 EDT에서 갱신

팀원 서버와의 연동 검증, 다중 채팅방, 로그인 인증, 저장 기능은 아직 구현하지 않았습니다.
기본 주소 `127.0.0.1:5000`은 같은 PC에서 테스트할 때의 예시입니다.
다른 PC의 서버에 접속하려면 팀원이 알려준 서버 주소와 포트로 바꿉니다.

## 파일 역할

- `src/chatchat/client/ChatClientMain.java`: Swing 이벤트 처리 스레드에서 창 실행
- `src/chatchat/client/ChatWindow.java`: 화면 구성, 전송 이벤트, 대화 표시
- `src/chatchat/client/ChatConnection.java`: 소켓 연결, UTF-8 메시지 송수신, 연결 종료
- `src/chatchat/client/ChatTimeline.java`: 말풍선, 긴 메시지 줄바꿈, 스크롤
- `src/chatchat/client/ChatTheme.java`: 공통 색상·폰트·커스텀 버튼
- `run.ps1`: Java 17 대상 컴파일 및 실행

## 서버 담당자와 합의할 내용

1. IP와 포트, 닉네임 전달 방법
2. 메시지 구분 방식(예: 한 줄 단위), 문자 인코딩, 요청·응답 형식
3. 접속·퇴장·오류 메시지와 채팅방 식별 방법
4. 소켓 연결·송수신 코드의 담당자

### 임시 통신 규칙 (팀 서버와 합의 필요)

- TCP 연결 후 UTF-8 문자열을 줄바꿈(`\n`)으로 구분합니다.
- 전송 예: `연홍: 안녕하세요` + 줄바꿈
- 별도 로그인 패킷은 전송하지 않습니다. 닉네임은 메시지 앞에 붙입니다.
- 서버가 송신자에게도 메시지를 중계한다는 가정으로, 보낸 메시지는 서버에서 돌아왔을 때 표시합니다.
- 수신한 한 줄에서 첫 `: ` 앞이 1~20자라면 보낸 사람 이름으로 해석합니다. 그 외에는 서버 메시지로 표시합니다.
- JSON, 객체 스트림, `writeUTF()` 방식과는 호환되지 않습니다.
- 접속 제한 시간은 4초입니다. DNS 조회 시간은 별도로 걸릴 수 있습니다.
- 접속 취소·연결 종료 시 소켓을 닫고, 이전 연결에서 늦게 도착한 화면 갱신은 무시합니다.

팀원과 규칙이 달라지면 `ChatConnection`의 인코딩·읽기·쓰기와 `ChatWindow.sendMessage()`의 메시지 조립을 수정합니다.
실제 팀 서버와는 아직 연결하지 않았습니다.
백엔드 담당자는 [서버 연동 안내](../docs/BACKEND_HANDOFF.md)를 참고하세요.

게임 3종(화살 튕기기, 인형 쟁탈전, 풀뽑기 퀴즈)과 오늘의 운세는 준비 중 메뉴로만 표시합니다.
이번 구현 범위는 채팅 화면이며 게임/운세 기능, 다중 방 생성, 이모티콘 전송은 아직 없습니다.
프로필 그림은 Java2D로 그린 오리지널 장식 아이콘이며 치이카와 공식 이미지가 아닙니다.

서버 수신 대기는 UI 스레드에서 실행하지 않습니다. 수신 내용을 표시할 때는
`appendMessage(sender, message)`를 호출하면 EDT에서 화면을 갱신합니다.

## 팀 저장소

팀 저장소는 `satokitoki/NetworkProgramming`이며, 클라이언트 코드는 `frontend/`에서 관리합니다.
VS Code에서는 이 `frontend/` 폴더를 열면 실행 구성을 사용할 수 있습니다.
`out/`은 컴파일 결과이므로 올리지 않습니다.

## 통신 테스트

`frontend/`에서 실행합니다. 외부 서버 없이 임시 루프백 서버로 UTF-8 송수신,
메시지 순서, 서버 종료 감지, 접속 실패, 종료 후 재접속 방지를 확인합니다.

```powershell
javac --release 17 -encoding UTF-8 -d out src/chatchat/client/*.java tests/chatchat/client/*.java
java -cp out chatchat.client.ConnectionIntegrationTest
java -cp out chatchat.client.WindowIntegrationTest
```

두 번째 테스트는 Swing 입력 검증, 로컬 전송, 실제 TCP 송수신, 서버 종료 후 버튼 복구,
접속 실패 후 재시도 상태를 확인하고 테스트 창을 닫습니다.

## 10주차 기록

직접 실행하여 한글 전송, Enter 전송, 공백 입력, 긴 메시지 동작을 확인하고
실행 화면과 이해한 핵심 코드를 기록하세요. 보고서에는 직접 확인한 결과와 배운 내용을 적습니다.
