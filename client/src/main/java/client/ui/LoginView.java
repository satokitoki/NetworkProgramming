package client.ui;

import common.Protocol;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** 첫 화면: 서버 주소와 닉네임을 입력한다. */
public class LoginView extends StackPane {
    /** 접속 버튼을 눌렀을 때 할 일 */
    public interface ConnectHandler { void connect(String host, int port, String nickname); }

    private final TextField host = new TextField("localhost");
    private final TextField port = new TextField(String.valueOf(Protocol.PORT));
    private final TextField nickname = new TextField();
    private final Button connect = new Button("접속하기");
    private final Label error = new Label();

    public LoginView(ConnectHandler handler) {
        getStyleClass().add("login-view");

        HBox dolls = new HBox(-14, DollArt.view(1, 74), DollArt.view(0, 86), DollArt.view(2, 74));
        dolls.setAlignment(Pos.BOTTOM_CENTER);

        Label title = new Label("치이카와톡");
        title.getStyleClass().add("login-title");
        Label sub = new Label("채팅하고, 인형 뽑고, 친구에게 자랑하기");
        sub.getStyleClass().add("muted");

        nickname.setPromptText("닉네임");
        host.setPromptText("서버 주소");
        port.setPromptText("포트");
        port.setPrefColumnCount(5);
        HBox.setHgrow(host, Priority.ALWAYS);
        HBox serverRow = new HBox(8, host, port);

        connect.getStyleClass().add("primary-button");
        connect.setMaxWidth(Double.MAX_VALUE);
        connect.setDefaultButton(true);
        connect.setOnAction(e -> submit(handler));

        error.getStyleClass().add("error-text");
        error.setManaged(false);
        error.setVisible(false);

        VBox card = new VBox(12, dolls, title, sub, gap(8), label("닉네임"), nickname, label("서버"), serverRow, gap(4), connect, error);
        card.getStyleClass().add("login-card");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setMaxWidth(380);
        card.setPadding(new Insets(30, 34, 30, 34));
        title.setMaxWidth(Double.MAX_VALUE);
        sub.setMaxWidth(Double.MAX_VALUE);
        title.setAlignment(Pos.CENTER);
        sub.setAlignment(Pos.CENTER);
        getChildren().add(card);
        StackPane.setAlignment(card, Pos.CENTER);
        card.setMaxHeight(VBox.USE_PREF_SIZE);
    }

    private void submit(ConnectHandler handler) {
        String name = nickname.getText().trim();
        if (name.isEmpty()) { showError("닉네임을 입력해 주세요."); return; }
        if (name.contains("|") || name.contains(",")) { showError("닉네임에 | 와 , 는 쓸 수 없어요."); return; }
        int p;
        try { p = Integer.parseInt(port.getText().trim()); } catch (NumberFormatException e) { showError("포트는 숫자로 입력해 주세요."); return; }
        setBusy(true);
        handler.connect(host.getText().trim(), p, name);
    }

    public void setBusy(boolean busy) {
        connect.setDisable(busy);
        connect.setText(busy ? "접속 중..." : "접속하기");
        if (busy) { error.setVisible(false); error.setManaged(false); }
    }

    public void showError(String text) {
        setBusy(false);
        error.setText(text);
        error.setVisible(true);
        error.setManaged(true);
    }

    public void focus() { nickname.requestFocus(); }

    private static Label label(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        return l;
    }

    private static javafx.scene.layout.Region gap(double h) {
        javafx.scene.layout.Region r = new javafx.scene.layout.Region();
        r.setMinHeight(h);
        return r;
    }
}
