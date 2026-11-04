# 프론트엔드 · 치이카와톡

Java 17 이상, Swing/Java2D 기반입니다. 외부 UI 라이브러리는 없습니다.
팀 저장소의 src/common/Message.java와 Protocol.java를 원본 그대로 함께 컴파일합니다.

## 실행

저장소 루트에서 서버와 클라이언트를 각각 별도 터미널로 실행합니다.

    .\run-server.ps1
    .\frontend\run.ps1

다른 PC의 서버에 연결하려면 서버 주소와 포트를 수정합니다.
기본값 127.0.0.1:5000은 같은 PC의 서버입니다.

1. 닉네임 입력 후 서버 접속
2. 로그인 완료 상태 확인
3. 방 이름 입력 후 입장 (없는 방은 생성)
4. Enter/보내기로 채팅, 표정 선택 후 보내기, 오늘의 운세 버튼 사용
5. 참여 중인 방은 목록 클릭으로 전환, 다른 방은 선택 후 입장
6. 방 나가기는 현재 방에서만 퇴장, 종료는 모든 방에서 연결 종료

다른 사용자가 만든 방 목록은 새로고침을 눌러 갱신합니다.
로컬 연습은 서버 없이 입력과 표정만 확인하는 모드이며 운세는 사용할 수 없습니다.
같은 세션의 방별 대화/임시 입력은 분리됩니다. 재접속하면 기록이 초기화되며 파일에 저장하지 않습니다.

## 현재 구현

- 크림/파스텔 테마, 사이드바, 내/상대 말풍선, 프로필 장식
- TCP 접속 후 LOGIN_OK 확인, 방 USER_LIST에 자기 닉네임 포함 여부로 입장 확인
- 중복 닉네임/서버 오류/접속 실패/응답 지연/연결 종료 상태 표시
- 채팅방 목록, 생성/입장/전환/퇴장, 참여자 목록
- UTF-8 한글·payload 파이프·HTML 문자 그대로 표시
- 1~6번 텍스트 표정 (이미지 에셋은 미연결)
- 서버 운세 요청 및 방 전체에 결과 표시
- 작은 창에서도 입력창/표정/운세 버튼 유지

미니게임(인형뽑기/화살 맞히기/풀뽑기 타자 게임)은 준비 중 메뉴입니다.
날씨 조회, 파일 전송, 대화 영구 저장, 게임 판정은 구현 범위에 없습니다.

## 코드 역할

- ChatClientMain.java: EDT에서 창 실행
- ChatWindow.java: 레이아웃과 입력, 방별 대화 화면/임시 입력
- ChatSession.java: 로그인/방 상태, Message 파싱, 프로토콜 요청과 응답
- ChatConnection.java: 작업 스레드에서 TCP/UTF-8 송수신
- ChatTimeline.java: 말풍선과 메모리 대화 기록 (시스템 알림은 명시적인 플래그로 구분)
- ChatTheme.java: 색상·폰트·둥근 패널/버튼
- ../../src/common/: 백엔드와 공유하는 Message/Protocol (동일 파일 사용)

프로필 그림은 Java2D로 그린 오리지널 장식 아이콘입니다.

## 개발 도구

팀 저장소 전체를 VS Code로 여는 것을 권장합니다. 루트 .vscode에는 서버와 클라이언트 실행 구성이 있습니다.
frontend만 여는 경우 frontend/.vscode에서 ../src를 소스 루트로 참조합니다.
IntelliJ에서는 src와 frontend/src를 소스 루트로 설정하고 ChatServer와 ChatClientMain을 실행합니다.

스크립트 실행 정책이 제한된 경우 설정을 바꾸지 않고 저장소 루트에서:

    javac --release 17 -encoding UTF-8 -d out src/common/*.java src/server/*.java frontend/src/chatchat/client/*.java
    java -cp out server.ChatServer

다른 터미널에서:

    java -cp out chatchat.client.ChatClientMain

## 검증

    .\frontend\test.ps1

소켓 계층 테스트와 실제 ChatServer + Swing 클라이언트 통합 테스트를 실행합니다.
테스트는 OS가 할당한 임시 포트를 사용합니다. 기존 5000 포트의 서버는 종료하지 않습니다.
검증 항목: 로그인/중복 닉네임/방 목록/입장/참여자/채팅/이모티콘/운세/여러 방 분리/임시 입력/
긴 메시지/작은 창/서버 오류/퇴장/재접속/서버 종료.
테스트 빌드와 서버 로그는 out-test/에 생기며 Git에서 제외됩니다.
화면 캡처도 남기려면 frontend/test.ps1 -Capture를 사용합니다.

서버와 화면의 세부 계약은 docs/BACKEND_HANDOFF.md를 참고하세요.
