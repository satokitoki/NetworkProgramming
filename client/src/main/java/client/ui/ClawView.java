package client.ui;

import client.Session;
import common.DollCatalog;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 인형뽑기 화면: 왼쪽은 기계, 오른쪽은 조작 버튼과 내 도감.
 * 같은 방 사람들은 서버의 기계 하나를 같이 쓴다. 방에 없으면 나만의 기계를 쓴다.
 * 서버가 보낸 도감은 바로 반영하지 않고 획득 연출이 끝난 뒤 보여준다 (결과를 미리 들키지 않도록).
 */
public class ClawView extends BorderPane {
    private final Session session;
    private final ClawMachine machine = new ClawMachine();
    private final Label status = new Label("←/→ 로 집게를 움직이고 스페이스로 내려요");
    private final Label machineLabel = new Label();
    private final Label owned = new Label();
    private final Label stats = new Label();
    private final StackPane[] slots = new StackPane[DollCatalog.size()];
    private final Label[] counts = new Label[DollCatalog.size()];
    private final Map<Integer, Integer> shownCounts = new HashMap<>();
    private final Button dropButton = new Button("여기서 뽑기!");
    private String machineRoom = "";

    private final EventHandler<KeyEvent> keyDown = e -> key(e, true);
    private final EventHandler<KeyEvent> keyUp = e -> key(e, false);

    public ClawView(Session session, Runnable onBack) {
        this.session = session;
        getStyleClass().add("claw-view");

        Button back = new Button("‹  채팅으로");
        back.getStyleClass().add("ghost-button");
        back.setOnAction(e -> onBack.run());
        back.setFocusTraversable(false);
        Label title = new Label("인형뽑기 게임");
        title.getStyleClass().add("page-title");
        machineLabel.getStyleClass().add("muted");
        VBox titleBox = new VBox(2, title, machineLabel);
        titleBox.setAlignment(Pos.CENTER);
        Region spacer = new Region(), spacer2 = new Region(), balance = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox.setHgrow(spacer2, Priority.ALWAYS);
        balance.setPrefWidth(110);
        back.setPrefWidth(110);
        HBox top = new HBox(back, spacer, titleBox, spacer2, balance);
        top.setAlignment(Pos.CENTER);
        top.setPadding(new Insets(16, 28, 4, 28));
        setTop(top);

        status.getStyleClass().add("claw-status");
        VBox left = new VBox(14, machine, status);
        left.setAlignment(Pos.TOP_CENTER);

        // 조작: ◀ ▶ 는 누르고 있는 동안 움직인다
        Button moveLeft = holdButton("◀", machine::setMoveLeft);
        Button moveRight = holdButton("▶", machine::setMoveRight);
        dropButton.getStyleClass().add("play-button");
        dropButton.setMaxWidth(Double.MAX_VALUE);
        dropButton.setFocusTraversable(false);
        dropButton.setOnAction(e -> drop());
        dropButton.disableProperty().bind(machine.busyProperty());
        HBox.setHgrow(dropButton, Priority.ALWAYS);
        HBox controls = new HBox(10, moveLeft, dropButton, moveRight);
        controls.setAlignment(Pos.CENTER);
        Label keys = new Label("키보드: ← → 이동 · 스페이스 뽑기 · 인형 중앙에 맞출수록 잘 잡혀요");
        keys.getStyleClass().add("muted");

        owned.getStyleClass().add("dex-count");
        stats.getStyleClass().add("muted");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox statRow = new HBox(owned, grow, stats);
        statRow.setAlignment(Pos.BOTTOM_LEFT);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        for (int i = 0; i < slots.length; i++) {
            DollCatalog.Doll d = DollCatalog.get(i);
            slots[i] = new StackPane();
            slots[i].getStyleClass().addAll("dex-slot", "rarity-" + d.rarity().name().toLowerCase());
            counts[i] = new Label();
            counts[i].getStyleClass().add("dex-badge");
            StackPane.setAlignment(counts[i], Pos.TOP_RIGHT);
            StackPane.setMargin(counts[i], new Insets(6));
            Label name = new Label(d.name());
            name.getStyleClass().add("dex-name");
            Label rarity = new Label(d.rarity().label);
            rarity.getStyleClass().addAll("rarity-chip", "rarity-" + d.rarity().name().toLowerCase());
            VBox cell = new VBox(6, slots[i], name, rarity);
            cell.setAlignment(Pos.CENTER);
            grid.add(cell, i % 3, i / 3);
        }

        VBox dexCard = new VBox(16, statRow, grid);
        dexCard.getStyleClass().add("card");
        dexCard.setPadding(new Insets(18));

        Label hint = new Label("모은 인형은 채팅방에서 이모티콘으로 보낼 수 있어요.\n같은 방 친구들과 기계를 같이 써요. 누가 뽑으면 내 화면에서도 인형이 사라져요.");
        hint.getStyleClass().add("muted");
        hint.setWrapText(true);

        VBox right = new VBox(14, controls, keys, dexCard, hint);
        right.setPrefWidth(420);
        right.setMaxWidth(420);
        right.setPadding(new Insets(6, 0, 0, 0));

        HBox body = new HBox(36, left, right);
        body.setAlignment(Pos.TOP_CENTER);
        body.setPadding(new Insets(12, 28, 28, 28));
        setCenter(body);

        machine.setStatusListener(status::setText);
        machine.setRevealedListener(r -> sync(r.kind(), true));
        session.setClawListener(machine::deliverResult);
        session.setMachineListener(new Session.MachineListener() {
            @Override public void snapshot(String room, List<Session.MachineDoll> dolls) {
                if (room.equals(machineRoom)) machine.setDolls(dolls);
            }

            @Override public void update(String room, String by, int removedUid, Session.MachineDoll added) {
                if (room.equals(machineRoom)) machine.applyUpdate(removedUid, added, by.equals(session.nickname()));
            }
        });
        session.dollCounts.addListener((javafx.collections.MapChangeListener<Integer, Integer>) c -> { if (!machine.isBusy()) sync(-1, false); });
        session.plays.addListener((o, a, b) -> { if (!machine.isBusy()) sync(-1, false); });
        machine.busyProperty().addListener((o, was, now) -> { if (!now) sync(-1, false); });
        sync(-1, false);
    }

    /** 화면에 들어올 때: 지금 방의 기계를 받아오고 키보드 조작을 켠다 */
    public void onShow(Scene scene) {
        String room = session.hasRoom() ? session.currentRoom.get() : "";
        if (!room.equals(machineRoom) || machineLabel.getText().isEmpty()) {
            machineRoom = room;
            session.requestMachine(room);
        }
        machineLabel.setText(room.isEmpty() ? "나만의 기계" : "#" + room + " 방 친구들과 같이 쓰는 기계");
        scene.addEventFilter(KeyEvent.KEY_PRESSED, keyDown);
        scene.addEventFilter(KeyEvent.KEY_RELEASED, keyUp);
    }

    public void onHide(Scene scene) {
        scene.removeEventFilter(KeyEvent.KEY_PRESSED, keyDown);
        scene.removeEventFilter(KeyEvent.KEY_RELEASED, keyUp);
        machine.setMoveLeft(false);
        machine.setMoveRight(false);
    }

    private void key(KeyEvent e, boolean down) {
        if (e.getCode() == KeyCode.LEFT) machine.setMoveLeft(down);
        else if (e.getCode() == KeyCode.RIGHT) machine.setMoveRight(down);
        else if (e.getCode() == KeyCode.SPACE && down) drop();
        else return;
        e.consume();
    }

    private void drop() {
        machine.drop(x -> session.playClaw(machineRoom, x));
    }

    private static Button holdButton(String text, java.util.function.Consumer<Boolean> hold) {
        Button b = new Button(text);
        b.getStyleClass().add("move-button");
        b.setFocusTraversable(false);
        b.setOnMousePressed(e -> hold.accept(true));
        b.setOnMouseReleased(e -> hold.accept(false));
        b.setOnMouseExited(e -> hold.accept(false));
        return b;
    }

    /** 세션의 도감을 화면에 반영한다. highlight 종류는 통통 튀는 효과를 준다. */
    private void sync(int highlight, boolean force) {
        if (machine.isBusy() && !force) return;
        for (int i = 0; i < slots.length; i++) {
            int count = session.dollCounts.getOrDefault(i, 0);
            int before = shownCounts.getOrDefault(i, 0);
            if (count > 0 && before == 0) {
                slots[i].getChildren().setAll(DollArt.view(i, 80), counts[i]);
                slots[i].getStyleClass().add("owned");
            } else if (count == 0 && slots[i].getChildren().isEmpty()) {
                Label q = new Label("?");
                q.getStyleClass().add("dex-question");
                slots[i].getChildren().setAll(q);
            }
            counts[i].setText("×" + count);
            counts[i].setVisible(count > 1);
            if (i == highlight && count > before) bump(slots[i]);
            shownCounts.put(i, count);
        }
        owned.setText("모은 인형 " + session.ownedDolls.size() + " / " + DollCatalog.size() + "종");
        stats.setText("뽑기 " + session.plays.get() + "번 · 성공 " + session.wins.get() + "번");
    }

    private static void bump(StackPane slot) {
        slot.setScaleX(0.5);
        slot.setScaleY(0.5);
        new Timeline(new KeyFrame(Anim.ms(520),
                new KeyValue(slot.scaleXProperty(), 1, Anim.BACK_OUT),
                new KeyValue(slot.scaleYProperty(), 1, Anim.BACK_OUT))).play();
        slot.getStyleClass().add("just-got");
        new Timeline(new KeyFrame(Anim.ms(2200), e -> slot.getStyleClass().remove("just-got"))).play();
    }
}
