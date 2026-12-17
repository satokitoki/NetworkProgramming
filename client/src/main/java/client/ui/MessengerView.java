package client.ui;

import client.Session;
import common.InputRules;
import common.ToyCatalog;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.collections.SetChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.function.Consumer;

public class MessengerView extends BorderPane {
    private record Entry(String label, String room, Session.RoomState state) {}
    private final Session session;
    private final Consumer<String> openRoom;
    private final TextField search = new TextField();
    private final TreeView<Entry> tree = new TreeView<>();
    private final Label collection = new Label();
    private final StackPane profileAvatar = new StackPane();
    private final Runnable openArrow, openTyping;
    private HBox searchRow;
    private final Label notice = new Label("방을 더블클릭하면 대화창이 열려요");
    private final TreeItem<Entry> joinedGroup = new TreeItem<>();
    private final TreeItem<Entry> availableGroup = new TreeItem<>();
    private final ListChangeListener<Session.RoomState> joinedListener = c -> refreshTree();
    private final ListChangeListener<String> serverListener = c -> refreshTree();
    private final SetChangeListener<Integer> collectionListener = c -> refreshCollection();

    public MessengerView(Session session, Consumer<String> openRoom, Runnable openClaw,
                         Runnable openCollection, Runnable openSettings, Runnable openArrow, Runnable openTyping) {
        this.session = session;
        this.openRoom = openRoom;
        this.openArrow = openArrow;
        this.openTyping = openTyping;
        getStyleClass().addAll("messenger-view", "retro-messenger");

        Menu file = new Menu("파일(F)");
        file.getItems().addAll(item("새 방 만들기", this::createRoom), new SeparatorMenuItem(),
                item("종료", javafx.application.Platform::exit));
        Menu rooms = new Menu("대화(B)");
        rooms.getItems().addAll(item("선택한 방 열기", this::openSelected), item("대화방 찾기", this::showSearch),
                item("목록 새로고침", session::requestRoomList));
        Menu features = new Menu("기능(A)");
        features.getItems().addAll(item("왁뿌 뽑기", openClaw), item("내 도감", openCollection),
                item("화살 표적", () -> activateGame(true)), item("타자 퀴즈", () -> activateGame(false)),
                item("오늘의 운세", this::fortune));
        Menu toolsMenu = new Menu("도구(T)");
        toolsMenu.getItems().add(item("소리 설정", openSettings));
        Menu help = new Menu("도움말(H)");
        help.getItems().add(item("사용 방법", () -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.initOwner(getScene().getWindow());
            alert.setTitle("왁뿌톡 사용 방법");
            alert.setHeaderText("친구들과 말랑하게, 왁뿌톡");
            alert.setContentText("목록의 방을 더블클릭하면 대화창이 열려요.\n새 방은 파일 메뉴나 방 만들기로 만들어요.\n뽑은 왁뿌볼은 도감에 모으고 이모티콘으로 보내요.\n화살 표적과 타자 퀴즈는 같은 방 사람들과 즐겨요.");
            alert.showAndWait();
        }));
        MenuBar menus = new MenuBar(file, rooms, features, toolsMenu, help);

        profileAvatar.getStyleClass().add("retro-profile-avatar");
        profileAvatar.setPrefSize(60, 60);
        profileAvatar.setMinSize(60, 60);
        profileAvatar.setMaxSize(60, 60);
        Label name = new Label(session.nickname());
        name.getStyleClass().add("buddy-profile-name");
        Label status = new Label("접속 중 · 오늘도 같이 뿌시러 가요!");
        status.getStyleClass().add("buddy-profile-status");
        Button refresh = quick("search", "목록 새로고침", session::requestRoomList);
        Button collectionQuick = quick("book", "내 도감", openCollection);
        Button sound = quick("sound", "효과음 켜기 / 끄기", () -> {});
        sound.setOnAction(e -> {
            SoundFx.setEnabled(!SoundFx.isEnabled());
            sound.setOpacity(SoundFx.isEnabled() ? 1 : 0.45);
        });
        sound.setOpacity(SoundFx.isEnabled() ? 1 : 0.45);
        Button settings = quick("settings", "설정", openSettings);
        HBox quicks = new HBox(2, refresh, collectionQuick, sound, settings);
        quicks.setAlignment(Pos.CENTER_RIGHT);
        quicks.getStyleClass().add("retro-profile-quicks");
        Region profileSpace = new Region();
        HBox.setHgrow(profileSpace, Priority.ALWAYS);
        HBox nameRow = new HBox(5, name, profileSpace, quicks);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        VBox profileRight = new VBox(6, nameRow, status);
        HBox.setHgrow(profileRight, Priority.ALWAYS);
        HBox profile = new HBox(13, profileAvatar, profileRight);
        profile.setAlignment(Pos.CENTER_LEFT);
        profile.getStyleClass().add("buddy-profile");

        Button games = toolbar("미니게임", "target", () -> {});
        games.setOnAction(e -> {
            ContextMenu choices = new ContextMenu(item("화살 표적", () -> activateGame(true)),
                    item("타자 퀴즈", () -> activateGame(false)));
            choices.show(games, javafx.geometry.Side.BOTTOM, 0, 0);
        });
        HBox toolbar = new HBox(0, toolbar("대화", "chat", this::openSelected),
                separator(), toolbar("방 만들기", "folder", this::createRoom), separator(), games,
                separator(), toolbar("찾기", "search", this::showSearch));
        toolbar.getStyleClass().add("buddy-toolbar");
        setTop(new VBox(0, menus, profile, toolbar));

        VBox rail = new VBox(0, rail("대화", "chat", tree::requestFocus),
                rail("도감", "book", openCollection), rail("뽑기", "claw", openClaw),
                rail("게임", "target", () -> activateGame(true)));
        rail.getStyleClass().add("buddy-rail");
        rail.setPadding(new Insets(5, 0, 0, 4));
        rail.getChildren().get(0).getStyleClass().add("buddy-rail-selected");
        setLeft(rail);

        search.setPromptText("대화방 찾기");
        search.setId("room-search");
        search.textProperty().addListener((o, before, after) -> refreshTree());
        search.setOnAction(e -> {
            TreeItem<Entry> first = !joinedGroup.getChildren().isEmpty() ? joinedGroup.getChildren().get(0)
                    : availableGroup.getChildren().stream().findFirst().orElse(null);
            if (first != null) openRoom.accept(first.getValue().room());
        });
        Button closeSearch = new Button("×");
        closeSearch.getStyleClass().add("buddy-small-button");
        closeSearch.setAccessibleText("찾기 닫기");
        closeSearch.setOnAction(e -> { search.clear(); searchRow.setVisible(false); searchRow.setManaged(false); });
        HBox.setHgrow(search, Priority.ALWAYS);
        searchRow = new HBox(4, search, closeSearch);
        searchRow.getStyleClass().add("buddy-search-row");
        searchRow.setVisible(false);
        searchRow.setManaged(false);

        TreeItem<Entry> root = new TreeItem<>();
        root.getChildren().addAll(java.util.List.of(joinedGroup, availableGroup));
        joinedGroup.setExpanded(true);
        availableGroup.setExpanded(true);
        tree.setRoot(root);
        tree.setShowRoot(false);
        tree.setId("room-tree");
        tree.getStyleClass().add("buddy-tree");
        tree.setCellFactory(v -> new RoomCell());
        tree.setOnMouseClicked(e -> { if (e.getClickCount() == 2) openSelected(); });
        tree.setOnKeyPressed(e -> {
            if (e.getCode() == javafx.scene.input.KeyCode.ENTER) { openSelected(); e.consume(); }
        });
        VBox.setVgrow(tree, Priority.ALWAYS);
        Label listTitle = new Label();
        listTitle.textProperty().bind(Bindings.size(session.joinedRooms).asString("내 대화방 (%d)"));
        listTitle.getStyleClass().add("retro-list-title");
        HBox listHeading = new HBox(7, BuddyIcons.icon("chat", 20), listTitle);
        listHeading.setAlignment(Pos.CENTER_LEFT);
        listHeading.getStyleClass().add("retro-list-heading");
        VBox lists = new VBox(0, listHeading, searchRow, tree);
        var watermark = ToyArt.view(5, 145);
        watermark.setOpacity(0.07);
        watermark.setMouseTransparent(true);
        StackPane.setAlignment(watermark, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(watermark, new Insets(0, 25, 18, 0));
        StackPane listPanel = new StackPane(watermark, lists);
        listPanel.getStyleClass().add("buddy-list-panel");
        setCenter(listPanel);

        HBox shortcuts = new HBox(0, bottom("왁뿌 뽑기", "claw", openClaw),
                bottom("화살 표적", "target", () -> activateGame(true)),
                bottom("타자 퀴즈", "typing", () -> activateGame(false)),
                bottom("내 도감", "book", openCollection), bottom("소리 설정", "sound", openSettings));
        shortcuts.setAlignment(Pos.CENTER);
        shortcuts.getStyleClass().add("retro-bottom-shortcuts");
        collection.getStyleClass().add("buddy-collection-status");
        Region grow = new Region();
        HBox.setHgrow(grow, Priority.ALWAYS);
        HBox statusBar = new HBox(6, new Label("● 접속 중"), grow, collection);
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.getStyleClass().add("buddy-status-bar");
        notice.setWrapText(true);
        notice.getStyleClass().add("buddy-notice");
        VBox rightBody = new VBox(0, listPanel, shortcuts);
        VBox.setVgrow(listPanel, Priority.ALWAYS);
        rightBody.setPadding(new Insets(0, 5, 0, 0));
        BorderPane body = new BorderPane(rightBody, null, null, null, rail);
        body.getStyleClass().add("retro-main-body");
        setLeft(null);
        setCenter(body);
        setBottom(new VBox(0, statusBar, notice));
        session.joinedRooms.addListener(joinedListener);
        session.serverRooms.addListener(serverListener);
        session.ownedToys.addListener(collectionListener);
        refreshCollection();
        refreshTree();
    }
    public void showNotice(String text) { notice.setText(text); }
    public void dispose() {
        session.joinedRooms.removeListener(joinedListener);
        session.serverRooms.removeListener(serverListener);
        session.ownedToys.removeListener(collectionListener);
        tree.setRoot(null);
    }
    private void openSelected() {
        TreeItem<Entry> selected = tree.getSelectionModel().getSelectedItem();
        if (selected != null && selected.getValue() != null && selected.getValue().room() != null)
            openRoom.accept(selected.getValue().room());
        else showNotice("먼저 목록에서 대화방을 선택해 주세요.");
    }
    private void refreshTree() {
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        TreeItem<Entry> selected = tree.getSelectionModel().getSelectedItem();
        String selectedRoom = selected == null || selected.getValue() == null ? null : selected.getValue().room();
        joinedGroup.setValue(new Entry("참여 중인 방 (" + session.joinedRooms.size() + ")", null, null));
        joinedGroup.getChildren().setAll(session.joinedRooms.stream()
                .filter(r -> r.name.toLowerCase(java.util.Locale.ROOT).contains(query))
                .map(r -> new TreeItem<>(new Entry(r.name, r.name, r))).toList());
        var available = session.serverRooms.stream().filter(r -> session.room(r) == null)
                .filter(r -> r.toLowerCase(java.util.Locale.ROOT).contains(query)).toList();
        availableGroup.setValue(new Entry("열린 방 (" + available.size() + ")", null, null));
        availableGroup.getChildren().setAll(available.stream().map(r -> new TreeItem<>(new Entry(r, r, null))).toList());
        if (selectedRoom != null) java.util.stream.Stream.concat(joinedGroup.getChildren().stream(), availableGroup.getChildren().stream())
                .filter(r -> selectedRoom.equals(r.getValue().room())).findFirst().ifPresent(r -> tree.getSelectionModel().select(r));
    }
    private void refreshCollection() {
        collection.setText("나의 왁뿌볼 " + session.ownedToys.size() + " / " + ToyCatalog.size());
        int kind = session.ownedToys.stream().filter(ToyCatalog::isValid).sorted().findFirst().orElse(5);
        profileAvatar.getChildren().setAll(ToyArt.view(kind, 48));
    }

    private void showSearch() {
        searchRow.setVisible(true);
        searchRow.setManaged(true);
        search.requestFocus();
    }

    private void createRoom() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.initOwner(getScene().getWindow());
        dialog.setTitle("대화방 만들기");
        dialog.setHeaderText("친구들과 만날 방 이름을 입력하세요");
        dialog.setContentText("방 이름");
        dialog.getEditor().setPromptText("새 방 이름");
        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (!InputRules.isValidRoomName(dialog.getEditor().getText().trim())) {
                dialog.setHeaderText(InputRules.ROOM_NAME_ERROR);
                e.consume();
            }
        });
        dialog.showAndWait().map(String::trim).ifPresent(openRoom);
    }

    private String selectedJoinedRoom() {
        TreeItem<Entry> selected = tree.getSelectionModel().getSelectedItem();
        if (selected != null && selected.getValue() != null && selected.getValue().room() != null)
            return selected.getValue().state() == null ? null : selected.getValue().room();
        return session.hasRoom() ? session.currentRoom.get() : null;
    }

    private void activateGame(boolean arrow) {
        String room = selectedJoinedRoom();
        if (room == null) { showNotice("먼저 대화방에 들어간 뒤 게임을 골라 주세요."); return; }
        session.currentRoom.set(room);
        (arrow ? openArrow : openTyping).run();
    }

    private void fortune() {
        String room = selectedJoinedRoom();
        if (room == null) { showNotice("먼저 대화방에 들어가 주세요."); return; }
        openRoom.accept(room);
        session.requestFortune(room);
    }
    private static MenuItem item(String label, Runnable action) {
        MenuItem item = new MenuItem(label);
        item.setOnAction(e -> action.run());
        return item;
    }
    private static Button toolbar(String label, String icon, Runnable action) {
        Button button = new Button(label, BuddyIcons.icon(icon, 25));
        button.setContentDisplay(ContentDisplay.LEFT);
        button.getStyleClass().add("buddy-toolbar-button");
        button.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(button, Priority.ALWAYS);
        button.setOnAction(e -> action.run());
        return button;
    }
    private static Button rail(String label, String icon, Runnable action) {
        Button button = new Button(label, BuddyIcons.icon(icon, 34));
        button.setContentDisplay(ContentDisplay.TOP);
        button.getStyleClass().add("buddy-rail-button");
        button.setOnAction(e -> action.run());
        return button;
    }

    private static Button quick(String icon, String title, Runnable action) {
        Button button = new Button("", BuddyIcons.icon(icon, 23));
        button.setAccessibleText(title);
        button.setTooltip(new Tooltip(title));
        button.getStyleClass().add("retro-quick-button");
        button.setOnAction(e -> action.run());
        return button;
    }

    private static Region separator() {
        Region separator = new Region();
        separator.getStyleClass().add("retro-toolbar-separator");
        return separator;
    }

    private static Button bottom(String title, String icon, Runnable action) {
        StackPane circle = new StackPane(BuddyIcons.icon(icon, 31));
        circle.getStyleClass().add("retro-shortcut-circle");
        Label label = new Label(title);
        VBox graphic = new VBox(3, circle, label);
        graphic.setAlignment(Pos.CENTER);
        Button button = new Button("", graphic);
        button.setAccessibleText(title);
        button.setTooltip(new Tooltip(title));
        button.getStyleClass().add("retro-bottom-button");
        button.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(button, Priority.ALWAYS);
        button.setOnAction(e -> action.run());
        return button;
    }
    private static class RoomCell extends TreeCell<Entry> {
        private final Label people = new Label();
        private final Label unread = new Label();
        @Override protected void updateItem(Entry entry, boolean empty) {
            super.updateItem(entry, empty);
            people.textProperty().unbind();
            unread.textProperty().unbind();
            unread.visibleProperty().unbind();
            unread.managedProperty().unbind();
            getStyleClass().remove("buddy-group-row");
            setText(null); setGraphic(null);
            if (empty || entry == null) return;
            if (entry.room() == null) {
                setText(entry.label()); setGraphic(BuddyIcons.icon("folder", 18));
                getStyleClass().add("buddy-group-row"); return;
            }
            Label name = new Label(entry.label());
            name.setMinWidth(0); name.setMaxWidth(Double.MAX_VALUE);
            name.getStyleClass().add("buddy-room-name");
            HBox.setHgrow(name, Priority.ALWAYS);
            people.getStyleClass().setAll("buddy-room-people");
            unread.getStyleClass().setAll("buddy-unread");
            Session.RoomState room = entry.state();
            if (room == null) { people.setText("입장"); unread.setVisible(false); unread.setManaged(false); }
            else {
                people.textProperty().bind(Bindings.size(room.users).asString("%d명"));
                unread.textProperty().bind(room.unread.asString());
                unread.visibleProperty().bind(room.unread.greaterThan(0));
                unread.managedProperty().bind(unread.visibleProperty());
            }
            HBox row = new HBox(5, ToyArt.view(Math.floorMod(entry.room().hashCode(), ToyCatalog.size()), 18), name, people, unread);
            row.setAlignment(Pos.CENTER_LEFT);
            row.prefWidthProperty().bind(getTreeView().widthProperty().subtract(68));
            row.setMaxWidth(Double.MAX_VALUE);
            setGraphic(row);
        }
    }
}
