module pl.pwr.imageprocessor {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.swing;
    requires java.desktop;

    opens pl.pwr.imageprocessor to javafx.fxml;
    opens pl.pwr.imageprocessor.controller to javafx.fxml;

    exports pl.pwr.imageprocessor;
}