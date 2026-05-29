package pl.pwr.imageprocessor.util;

import javafx.animation.*;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;

public class ToastUtil {

    public enum Type { SUCCESS, ERROR, WARNING, INFO }

    public static void show(Stage stage, String message, Type type) {
        Label label = new Label(message);
        label.setStyle("""
            -fx-padding: 10 20 10 20;
            -fx-background-radius: 8;
            -fx-font-size: 13;
            -fx-text-fill: white;
            -fx-background-color: %s;
            """.formatted(colorFor(type)));

        StackPane pane = new StackPane(label);
        pane.setStyle("-fx-background-color: transparent;");

        Popup popup = new Popup();
        popup.getContent().add(pane);
        popup.setAutoHide(true);

        Scene scene = stage.getScene();
        double x = stage.getX() + scene.getWidth() / 2 - 150;
        double y = stage.getY() + scene.getHeight() - 80;
        popup.show(stage, x, y);

        FadeTransition fade = new FadeTransition(Duration.millis(400), pane);
        fade.setFromValue(1.0);
        fade.setToValue(0.0);
        fade.setDelay(Duration.seconds(2.5));
        fade.setOnFinished(e -> popup.hide());
        fade.play();
    }

    private static String colorFor(Type type) {
        return switch (type) {
            case SUCCESS -> "#2e7d32";
            case ERROR   -> "#c62828";
            case WARNING -> "#e65100";
            case INFO    -> "#1565c0";
        };
    }
}