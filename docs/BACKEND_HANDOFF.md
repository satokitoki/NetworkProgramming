# 백엔드 연동 안내

## 현재 클라이언트

- Java 17 이상, Swing. 외부 UI 라이브러리나 이미지 다운로드가 필요하지 않습니다.
- 코드: frontend/src/chatchat/client/
- 서버 접속·연결 종료·한글 채팅·로컬 연습 모드는 구현했습니다.
- 라운지는 현재 단일 채팅 화면입니다. 실제 다중 방 생성/입장은 아직 없습니다.
- 게임 3종과 오늘의 운세는 화면의 준비 중 메뉴만 있습니다. 날씨 기능은 제외했습니다.
- 서버 GUI는 없어도 됩니다. 콘솔 서버와 연결할 수 있습니다.

## 바로 연결하는 방법

1. 서버에서 TCP 포트를 엽니다. 기본 예시는 5000이며 다른 포트도 입력할 수 있습니다.
2. UTF-8 BufferedReader.readLine()으로 한 줄씩 읽습니다.
3. 받은 줄을 같은 방의 참여자 전원에게 보냅니다. **송신자에게도 돌려보내야 합니다.**
4. 응답 끝에 LF 줄바꿈을 쓰고 flush()합니다.
5. 클라이언트 실행 후 서버 주소/포트와 닉네임을 입력하고 '서버 접속'을 누릅니다.

클라이언트가 보내는 예시 (마지막에 실제 LF 문자가 붙습니다):

    연홍: 안녕하세요

서버가 같은 문자열을 중계하면 화면은 첫 ': ' 앞을 보낸 사람, 뒤를 메시지로 표시합니다.
자신의 닉네임과 같은 이름이면 오른쪽 말풍선으로 표시합니다.
이름을 포함하지 않는 서버 응답은 '서버' 말풍선으로 표시합니다.
닉네임은 1~20자이며 별도 로그인 패킷이나 인증은 아직 없습니다.
현재는 텍스트 표현으로 송신자를 구분하므로 서버가 보장하는 사용자 식별 방식은 추후 합의가 필요합니다.

## 꼭 합의할 사항

현재 형식은 임시이며 writeUTF/readUTF, ObjectInputStream, JSON 패킷과는 바로 호환되지 않습니다.
서버 구현 방향에 맞춰 변경할 수 있습니다.

- 로그인/닉네임 중복, 고유 사용자 ID
- 채팅방 목록/생성/입장/퇴장 요청과 응답
- 일반 메시지와 게임 이벤트의 구분
- 게임별 시작/입력/상태/점수/종료 데이터
- 서버가 판정할 항목과 클라이언트가 화면에서만 표현할 항목
- 오늘의 운세 요청/응답과 하루 결과 유지 여부

메시지 타입이 늘어나면 ':' 문자열 해석에 기능을 계속 추가하기보다 별도 프로토콜 모델로 분리하는 것을 권장합니다.
이 문서는 확정된 전체 게임 프로토콜이 아닙니다.

## 코드 연결 위치

- ChatConnection.java: TCP 연결/UTF-8 송수신. 작업 스레드 사용
- ChatWindow.java: 접속 버튼/전송 요청과 수신 메시지 해석
- ChatTimeline.java: 말풍선/대화 기록 표시
- ChatTheme.java: 공통 디자인
- ChatClientMain.java: 실행 진입점

서버는 게임의 승패·점수·인형 선점 등을 판정하고, 프론트는 서버 결과를 표시하는 구조로 확장할 예정입니다.

## 실행 및 검증

저장소의 frontend 폴더에서:

    .\run.ps1

또는:

    javac --release 17 -encoding UTF-8 -d out src/chatchat/client/*.java
    java -cp out chatchat.client.ChatClientMain

테스트:

    javac --release 17 -encoding UTF-8 -d out src/chatchat/client/*.java tests/chatchat/client/*.java
    java -cp out chatchat.client.ConnectionIntegrationTest
    java -cp out chatchat.client.WindowIntegrationTest

테스트는 루프백에 임시 포트를 열며 외부 서버를 사용하지 않습니다.
실제 팀 서버와의 연동은 서버 구현 후 별도로 확인해야 합니다.
