package client.ui;

import client.Session;
import common.ToyCatalog;
import javafx.collections.MapChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.*;

public class CollectionView extends VBox {
    private final Session session;
    private final Label progress = new Label();
    private final GridPane grid = new GridPane();
    private final MapChangeListener<Integer, Integer> listener = c -> refresh();

    public CollectionView(Session session) {
        this.session = session;
        setSpacing(12);
        setPadding(new Insets(24));
        getStyleClass().add("main-view");
        setAlignment(Pos.TOP_CENTER);
        progress.getStyleClass().add("muted");
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        getChildren().addAll(Theme.candyTitle("나의 왁뿌 도감", 30), progress, grid);
        session.toyCounts.addListener(listener);
        refresh();
    }

    public void dispose() { session.toyCounts.removeListener(listener); }

    private void refresh() {
        grid.getChildren().clear();
        long owned = session.toyCounts.values().stream().filter(n -> n > 0).count();
        progress.setText(owned + " / " + ToyCatalog.size() + "종 · 모은 왁뿌는 대화창에서 이모티콘으로 보내요");
        for (ToyCatalog.Toy toy : ToyCatalog.ALL) {
            int count = session.toyCounts.getOrDefault(toy.id(), 0);
            StackPane art = new StackPane();
            art.setPrefSize(142, 110);
            if (count > 0) art.getChildren().add(ToyArt.view(toy.id(), 88));
            else {
                Label question = new Label("?");
                question.getStyleClass().add("dex-question");
                art.getChildren().add(question);
            }
            Label name = new Label(toy.name());
            name.getStyleClass().add("dex-name");
            Label detail = new Label(count > 0 ? toy.rarity().label + " · " + count + "개 보유" : "아직 만나지 못했어요");
            detail.getStyleClass().add("muted");
            VBox card = new VBox(0, art, name, detail);
            card.setAlignment(Pos.CENTER);
            card.setPadding(new Insets(12));
            card.getStyleClass().add("card");
            grid.add(card, toy.id() % 3, toy.id() / 3);
        }
    }
}
