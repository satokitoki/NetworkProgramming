package client;

/**
 * 프로그램 시작점.
 * JavaFX 라이브러리를 클래스패스로 실행할 때는 Application을 상속하지 않은 클래스에서 시작해야
 * "JavaFX runtime components are missing" 오류가 나지 않는다.
 */
public class Launcher {
    public static void main(String[] args) {
        ChatApp.main(args);
    }
}
