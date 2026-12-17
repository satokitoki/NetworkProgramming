package client.ui;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

public final class WindowChrome extends HBox {
    private double pressX, pressY, startX, startY;

    public WindowChrome(Stage stage) {
        getStyleClass().add("retro-window-title");
        setAlignment(Pos.CENTER_LEFT);
        setSpacing(5);
        Label title = new Label("왁뿌톡");
        title.getStyleClass().add("retro-window-name");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        Button minimize = control("−", "최소화", () -> stage.setIconified(true));
        Button maximize = control("□", "최대화 / 복원", () -> stage.setMaximized(!stage.isMaximized()));
        Button close = control("×", "닫기", () -> {
            WindowEvent request = new WindowEvent(stage, WindowEvent.WINDOW_CLOSE_REQUEST);
            stage.fireEvent(request);
            if (!request.isConsumed()) stage.close();
        });
        close.getStyleClass().add("retro-window-close");
        HBox dragArea = new HBox(5, ToyArt.view(5, 24), title, space);
        dragArea.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(dragArea, Priority.ALWAYS);
        getChildren().addAll(dragArea, minimize, maximize, close);
        dragArea.setOnMousePressed(e -> {
            pressX = e.getScreenX(); pressY = e.getScreenY(); startX = stage.getX(); startY = stage.getY();
        });
        dragArea.setOnMouseDragged(e -> {
            if (!stage.isMaximized()) { stage.setX(startX + e.getScreenX() - pressX); stage.setY(startY + e.getScreenY() - pressY); }
        });
        dragArea.setOnMouseClicked(e -> { if (e.getClickCount() == 2) stage.setMaximized(!stage.isMaximized()); });
    }

    private static Button control(String text, String name, Runnable action) {
        Button button = new Button(text);
        button.setAccessibleText(name);
        button.setTooltip(new javafx.scene.control.Tooltip(name));
        button.getStyleClass().add("retro-window-control");
        button.setFocusTraversable(false);
        button.setOnAction(e -> action.run());
        return button;
    }
}
