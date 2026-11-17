package client.ui;

import client.Session;
import client.Session.ChatItem;
import client.Session.RoomState;
import common.DollCatalog;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.collections.SetChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.Popup;

import java.time.format.DateTimeFormatter;

/** 로그인 후 메인 화면: 왼쪽 방 목록, 가운데 채팅, 오른쪽 게임/참여자 */
public class MainView extends BorderPane {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("a h:mm");

    private final Session session;
    private final Runnable openClaw;
    private final Runnable openArrow, openTyping;

    private final VBox messages = new VBox(6);
    private final ScrollPane scroll = new ScrollPane(messages);
    private final Label roomTitle = new Label();
    private final Label roomUsers = new Label();
    private final TextField input = new TextField();
    private final VBox chatPane = new VBox();
    private final VBox emptyPane = new VBox(14);
    private final VBox userList = new VBox(8);
    private final Label dexCount = new Label();
    private final ListView<RoomState> joinedList = new ListView<>();

    private RoomState shownRoom;
    private String lastSender;
    private final ListChangeListener<ChatItem> itemListener = c -> {
        while (c.next()) {
            for (ChatItem item : c.getAddedSubList()) addMessage(item, true);
        }
        scrollToBottom(true);
    };
    private final ListChangeListener<String> userListener = c -> refreshUsers();

    public MainView(Session session, Runnable openClaw, Runnable openArrow, Runnable openTyping) {
        this.session = session;
        this.openClaw = openClaw;
        this.openArrow = openArrow;
        this.openTyping = openTyping;
        getStyleClass().add("main-view");
        setLeft(buildSidebar());
        setCenter(buildCenter());
        setRight(buildRight());

        session.currentRoom.addListener((o, a, b) -> showRoom(session.room(b)));
        showRoom(session.room(session.currentRoom.get()));
        session.ownedDolls.addListener((SetChangeListener<Integer>) c -> refreshDex());
        refreshDex();
    }

    // ===================== 왼쪽: 방 목록 =====================

    private Node buildSidebar() {
        Circle avatar = new Circle(18, Theme.avatarColor(session.nickname()));
        Label initial = new Label(session.nickname().substring(0, 1));
        initial.getStyleClass().add("avatar-letter");
        StackPane av = new StackPane(avatar, initial);
        Label name = new Label(session.nickname());
        name.getStyleClass().add("profile-name");
        Label online = new Label("● 접속 중");
        online.getStyleClass().add("online");
        HBox profile = new HBox(10, av, new VBox(2, name, online));
        profile.setAlignment(Pos.CENTER_LEFT);
        profile.getStyleClass().add("profile");

        joinedList.setItems(session.joinedRooms);
        joinedList.getStyleClass().add("room-list");
        joinedList.setCellFactory(v -> new RoomCell());
        joinedList.getSelectionModel().selectedItemProperty().addListener((o, a, room) -> {
            if (room != null) session.currentRoom.set(room.name);
        });
        session.currentRoom.addListener((o, a, b) -> {
            RoomState r = session.room(b);
            if (r != null && joinedList.getSelectionModel().getSelectedItem() != r) joinedList.getSelectionModel().select(r);
        });
        VBox.setVgrow(joinedList, Priority.ALWAYS);

        FilteredList<String> others = new FilteredList<>(session.serverRooms, n -> session.room(n) == null);
        session.joinedRooms.addListener((ListChangeListener<RoomState>) c -> others.setPredicate(n -> session.room(n) == null));
        ListView<String> otherList = new ListView<>(others);
        otherList.getStyleClass().add("room-list");
        otherList.setPrefHeight(150);
        otherList.setCellFactory(v -> new ListCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : "# " + item);
                setGraphic(null);
            }
        });
        otherList.setOnMouseClicked(e -> {
            String room = otherList.getSelectionModel().getSelectedItem();
            if (room != null) session.joinRoom(room);
        });

        TextField newRoom = new TextField();
        newRoom.setPromptText("새 방 이름");
        Button add = new Button("+");
        add.getStyleClass().add("icon-button");
        Runnable create = () -> {
            String text = newRoom.getText().trim();
            if (text.isEmpty() || text.contains("|") || text.contains(",")) return;
            session.joinRoom(text);
            newRoom.clear();
            session.requestRoomList();
        };
        add.setOnAction(e -> create.run());
        newRoom.setOnAction(e -> create.run());
        HBox.setHgrow(newRoom, Priority.ALWAYS);
        HBox createRow = new HBox(8, newRoom, add);

        Label otherTitle = section("다른 방 (눌러서 입장)");
        Button refresh = new Button("새로고침");
        refresh.getStyleClass().add("link-button");
        refresh.setOnAction(e -> session.requestRoomList());
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox otherHeader = new HBox(otherTitle, grow, refresh);
        otherHeader.setAlignment(Pos.CENTER_LEFT);

        VBox side = new VBox(10, profile, section("참여 중인 방"), joinedList, otherHeader, otherList, createRow);
        side.getStyleClass().add("sidebar");
        side.setPrefWidth(250);
        side.setPadding(new Insets(18, 14, 16, 14));
        return side;
    }

    private static Label section(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("section-title");
        return l;
    }

    /** 방 목록 한 줄: 이름 + 안 읽은 개수 */
    private class RoomCell extends ListCell<RoomState> {
        @Override protected void updateItem(RoomState room, boolean empty) {
            super.updateItem(room, empty);
            if (empty || room == null) {
                setGraphic(null);
                setText(null);
                return;
            }
            Label name = new Label("# " + room.name);
            name.getStyleClass().add("room-name");
            Label badge = new Label();
            badge.getStyleClass().add("unread-badge");
            badge.textProperty().bind(room.unread.asString());
            badge.visibleProperty().bind(room.unread.greaterThan(0));
            Region grow = new Region();
            HBox.setHgrow(grow, Priority.ALWAYS);
            HBox row = new HBox(name, grow, badge);
            row.setAlignment(Pos.CENTER_LEFT);
            setGraphic(row);
            setText(null);
        }
    }

    // ===================== 가운데: 채팅 =====================

    private Node buildCenter() {
        roomTitle.getStyleClass().add("room-title");
        roomUsers.getStyleClass().add("muted");
        Button fortune = new Button("오늘의 운세");
        fortune.getStyleClass().add("ghost-button");
        fortune.setOnAction(e -> session.requestFortune());
        Button leave = new Button("나가기");
        leave.getStyleClass().add("ghost-button");
        leave.setOnAction(e -> session.leaveRoom(session.currentRoom.get()));
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(2, roomTitle, roomUsers), grow, fortune, leave);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("chat-header");

        messages.getStyleClass().add("messages");
        messages.setPadding(new Insets(16, 20, 16, 20));
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("chat-scroll");
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button emoji = new Button();
        emoji.setGraphic(DollArt.view(0, 26));
        emoji.getStyleClass().add("icon-button");
        emoji.setOnAction(e -> showEmojiPicker(emoji));
        input.setPromptText("메시지를 입력하세요");
        input.setOnAction(e -> send());
        HBox.setHgrow(input, Priority.ALWAYS);
        Button sendButton = new Button("보내기");
        sendButton.getStyleClass().add("primary-button");
        sendButton.setOnAction(e -> send());
        HBox inputBar = new HBox(10, emoji, input, sendButton);
        inputBar.setAlignment(Pos.CENTER);
        inputBar.getStyleClass().add("input-bar");

        chatPane.getChildren().addAll(header, scroll, inputBar);

        Label emptyTitle = new Label("방에 들어가 대화를 시작해 보세요");
        emptyTitle.getStyleClass().add("empty-title");
        Label emptySub = new Label("왼쪽에서 방을 고르거나 새 방을 만들 수 있어요");
        emptySub.getStyleClass().add("muted");
        emptyPane.getChildren().addAll(DollArt.view(0, 120), emptyTitle, emptySub);
        emptyPane.setAlignment(Pos.CENTER);

        return new StackPane(emptyPane, chatPane);
    }

    private void send() {
        session.sendChat(input.getText());
        input.clear();
    }

    private void showRoom(RoomState room) {
        if (shownRoom != null) {
            shownRoom.items.removeListener(itemListener);
            shownRoom.users.removeListener(userListener);
        }
        shownRoom = room;
        chatPane.setVisible(room != null);
        emptyPane.setVisible(room == null);
        messages.getChildren().clear();
        lastSender = null;
        if (room == null) {
            refreshUsers();
            return;
        }
        room.unread.set(0);
        roomTitle.setText("# " + room.name);
        for (ChatItem item : room.items) addMessage(item, false);
        room.items.addListener(itemListener);
        room.users.addListener(userListener);
        refreshUsers();
        scrollToBottom(false);
        Platform.runLater(input::requestFocus);
    }

    private void addMessage(ChatItem item, boolean animate) {
        Node node = switch (item.kind()) {
            case SYSTEM -> systemLine(item.text());
            case NEWS -> newsCard(item);
            case FORTUNE -> fortuneCard(item);
            case CHAT, EMOJI -> bubble(item);
        };
        if (item.kind() != Session.Kind.CHAT && item.kind() != Session.Kind.EMOJI) lastSender = null;
        messages.getChildren().add(node);
        if (animate) {
            node.setOpacity(0);
            node.setTranslateY(10);
            new Timeline(new KeyFrame(Anim.ms(220),
                    new KeyValue(node.opacityProperty(), 1, Anim.EASE_OUT),
                    new KeyValue(node.translateYProperty(), 0, Anim.EASE_OUT))).play();
        }
    }

    private Node bubble(ChatItem item) {
        boolean continued = item.sender().equals(lastSender);
        lastSender = item.sender();

        Node content;
        if (item.kind() == Session.Kind.EMOJI && DollCatalog.isValid(item.dollId())) {
            content = DollArt.view(item.dollId(), 96);
        } else {
            Label text = new Label(item.text());
            text.setWrapText(true);
            text.setMaxWidth(420);
            text.getStyleClass().addAll("bubble", item.mine() ? "bubble-mine" : "bubble-other");
            content = text;
        }
        Label time = new Label(item.time().format(TIME));
        time.getStyleClass().add("time");

        HBox line = new HBox(6);
        line.setAlignment(Pos.BOTTOM_LEFT);
        if (item.mine()) {
            line.setAlignment(Pos.BOTTOM_RIGHT);
            line.getChildren().addAll(time, content);
            line.setPadding(new Insets(continued ? 0 : 6, 0, 0, 0));
            return line;
        }
        line.getChildren().addAll(content, time);
        VBox body = new VBox(4);
        if (!continued) {
            Label name = new Label(item.sender());
            name.getStyleClass().add("sender");
            body.getChildren().add(name);
        }
        body.getChildren().add(line);

        Node avatar;
        if (continued) {
            Region blank = new Region();
            blank.setMinWidth(34);
            avatar = blank;
        } else {
            Circle c = new Circle(17, Theme.avatarColor(item.sender()));
            Label initial = new Label(item.sender().substring(0, 1));
            initial.getStyleClass().add("avatar-letter");
            avatar = new StackPane(c, initial);
        }
        HBox row = new HBox(10, avatar, body);
        row.setAlignment(Pos.TOP_LEFT);
        row.setPadding(new Insets(continued ? 0 : 6, 0, 0, 0));
        return row;
    }

    private Node systemLine(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("system-line");
        HBox box = new HBox(l);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(6, 0, 2, 0));
        return box;
    }

    private Node newsCard(ChatItem item) {
        if (!DollCatalog.isValid(item.dollId())) return systemLine(item.sender() + "님이 인형을 뽑았어요");
        DollCatalog.Doll doll = DollCatalog.get(item.dollId());
        Label title = new Label((item.mine() ? "내가 " : item.sender() + "님이 ") + doll.name() + " 인형을 뽑았어요!");
        title.getStyleClass().add("news-title");
        Label chip = new Label(doll.rarity().label);
        chip.getStyleClass().addAll("rarity-chip", "rarity-" + doll.rarity().name().toLowerCase());
        HBox card = new HBox(12, DollArt.view(doll.id(), 46), new VBox(4, title, chip));
        card.setAlignment(Pos.CENTER_LEFT);
        card.getStyleClass().add("news-card");
        card.setMaxWidth(Region.USE_PREF_SIZE);
        HBox box = new HBox(card);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(6, 0, 2, 0));
        return box;
    }

    private Node fortuneCard(ChatItem item) {
        Label title = new Label(item.sender() + "님의 오늘의 운세");
        title.getStyleClass().add("news-title");
        Label text = new Label(item.text());
        text.setWrapText(true);
        text.setMaxWidth(380);
        text.getStyleClass().add("muted");
        VBox card = new VBox(6, title, text);
        card.getStyleClass().addAll("news-card", "fortune-card");
        card.setMaxWidth(Region.USE_PREF_SIZE);
        HBox box = new HBox(card);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(6, 0, 2, 0));
        return box;
    }

    private void scrollToBottom(boolean smooth) {
        Platform.runLater(() -> {
            messages.layout();
            scroll.layout();
            if (smooth) new Timeline(new KeyFrame(Anim.ms(260), new KeyValue(scroll.vvalueProperty(), 1.0, Anim.EASE_OUT))).play();
            else scroll.setVvalue(1.0);
        });
    }

    /** 내가 모은 인형을 이모티콘으로 고른다 */
    private void showEmojiPicker(Button anchor) {
        Popup popup = new Popup();
        popup.setAutoHide(true);
        FlowPane grid = new FlowPane(6, 6);
        grid.setPrefWrapLength(6 * 58);
        for (int id : session.ownedDolls.stream().sorted().toList()) {
            Button b = new Button();
            b.setGraphic(DollArt.view(id, 46));
            b.getStyleClass().add("emoji-item");
            b.setOnAction(e -> {
                session.sendEmoji(id);
                popup.hide();
            });
            grid.getChildren().add(b);
        }
        Label title = new Label("인형 이모티콘");
        title.getStyleClass().add("news-title");
        VBox box = new VBox(10, title);
        if (grid.getChildren().isEmpty()) {
            Label none = new Label("아직 모은 인형이 없어요.\n인형을 뽑으면 이모티콘으로 쓸 수 있어요!");
            none.getStyleClass().add("muted");
            Button go = new Button("인형 뽑으러 가기");
            go.getStyleClass().add("primary-button");
            go.setOnAction(e -> { popup.hide(); openClaw.run(); });
            box.getChildren().addAll(none, go);
        } else {
            box.getChildren().add(grid);
        }
        box.getStyleClass().add("popup-card");
        box.getStylesheets().addAll(getScene().getStylesheets());
        box.setStyle("-fx-font-family: '" + Theme.fontFamily() + "';");
        popup.getContent().add(box);
        javafx.geometry.Bounds b = anchor.localToScreen(anchor.getBoundsInLocal());
        popup.show(anchor, b.getMinX(), b.getMinY());
        box.applyCss();
        box.layout();
        popup.setY(b.getMinY() - box.getHeight() - 10);
    }

    // ===================== 오른쪽: 게임, 참여자 =====================

    private Node buildRight() {
        StackPane preview = new StackPane();
        preview.getStyleClass().add("claw-preview");
        HBox dolls = new HBox(-18, DollArt.view(1, 60), DollArt.view(0, 76), DollArt.view(2, 60));
        dolls.setAlignment(Pos.BOTTOM_CENTER);
        preview.getChildren().add(dolls);
        preview.setPrefHeight(110);

        Label title = new Label("인형뽑기");
        title.getStyleClass().add("card-title");
        dexCount.getStyleClass().add("muted");
        Button go = new Button("뽑으러 가기");
        go.getStyleClass().add("play-button-small");
        go.setMaxWidth(Double.MAX_VALUE);
        go.setOnAction(e -> openClaw.run());
        VBox clawCard = new VBox(10, preview, title, dexCount, go);
        clawCard.getStyleClass().add("card");
        clawCard.setPadding(new Insets(14));

        Label gamesTitle = new Label("방 친구들과 미니게임");
        gamesTitle.getStyleClass().add("card-title");
        VBox gamesCard = new VBox(10, gamesTitle,
                gameRow("화살 표적", "벽에 튕겨 맞히기", "game-icon-arrow", openArrow),
                gameRow("풀뽑기 퀴즈", "단어 타자 대결", "game-icon-typing", openTyping));
        gamesCard.getStyleClass().add("card");
        gamesCard.setPadding(new Insets(14));

        Label usersTitle = new Label("참여자");
        usersTitle.getStyleClass().add("card-title");
        VBox usersCard = new VBox(10, usersTitle, userList);
        usersCard.getStyleClass().add("card");
        usersCard.setPadding(new Insets(14));

        VBox right = new VBox(14, clawCard, gamesCard, usersCard);
        right.setPrefWidth(250);
        right.setPadding(new Insets(18, 16, 16, 0));
        right.getStyleClass().add("right-panel");
        return right;
    }

    /** 미니게임 한 줄: 아이콘, 이름, 설명. 방에 들어가 있어야 열린다. */
    private Node gameRow(String name, String desc, String iconStyle, Runnable open) {
        Node icon = gameIcon(iconStyle);
        Label n = new Label(name);
        n.getStyleClass().add("game-name");
        Label d = new Label(desc);
        d.getStyleClass().add("muted");
        Label arrow = new Label("›");
        arrow.getStyleClass().add("game-chevron");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox row = new HBox(12, icon, new VBox(1, n, d), grow, arrow);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("game-row");
        row.setOnMouseClicked(e -> open.run());
        return row;
    }

    /** 게임 아이콘을 도형으로 그린다 (과녁 / 새싹) */
    private static Node gameIcon(String style) {
        StackPane box = new StackPane();
        box.getStyleClass().addAll("game-icon", style);
        if (style.endsWith("arrow")) {
            box.getChildren().addAll(new Circle(13, javafx.scene.paint.Color.web("#ff5d6c")),
                    new Circle(9, javafx.scene.paint.Color.WHITE), new Circle(5, javafx.scene.paint.Color.web("#ff5d6c")));
        } else {
            javafx.scene.shape.Ellipse l1 = new javafx.scene.shape.Ellipse(7, 4);
            l1.setFill(javafx.scene.paint.Color.web("#7bd88f"));
            l1.setRotate(-30);
            l1.setTranslateX(-5);
            l1.setTranslateY(-4);
            javafx.scene.shape.Ellipse l2 = new javafx.scene.shape.Ellipse(7, 4);
            l2.setFill(javafx.scene.paint.Color.web("#5fc074"));
            l2.setRotate(30);
            l2.setTranslateX(5);
            l2.setTranslateY(-6);
            javafx.scene.shape.Rectangle stem = new javafx.scene.shape.Rectangle(2.4, 12, javafx.scene.paint.Color.web("#5fae6e"));
            stem.setTranslateY(4);
            box.getChildren().addAll(stem, l1, l2);
        }
        return box;
    }

    private void refreshDex() {
        dexCount.setText("모은 인형 " + session.ownedDolls.size() + " / " + DollCatalog.size() + "종");
    }

    private void refreshUsers() {
        userList.getChildren().clear();
        if (shownRoom == null) {
            Label none = new Label("방에 들어가면 보여요");
            none.getStyleClass().add("muted");
            userList.getChildren().add(none);
            roomUsers.setText("");
            return;
        }
        roomUsers.setText(shownRoom.users.size() + "명 참여 중");
        for (String u : shownRoom.users) {
            Circle c = new Circle(12, Theme.avatarColor(u));
            Label initial = new Label(u.substring(0, 1));
            initial.getStyleClass().add("avatar-letter-small");
            Label name = new Label(u.equals(session.nickname()) ? u + " (나)" : u);
            name.getStyleClass().add("user-name");
            HBox row = new HBox(10, new StackPane(c, initial), name);
            row.setAlignment(Pos.CENTER_LEFT);
            userList.getChildren().add(row);
        }
    }
}
