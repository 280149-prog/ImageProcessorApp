package pl.pwr.imageprocessor.controller;

import javafx.scene.layout.VBox;
import pl.pwr.imageprocessor.util.ToastUtil;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.embed.swing.SwingFXUtils;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.beans.PropertyEditorSupport;
import java.io.*;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ResourceBundle;

import static java.lang.Math.sqrt;

public class MainController implements Initializable {

    @FXML private Button btnLoad;
    @FXML private Button btnExecute;
    @FXML private Button btnSave;
    @FXML private ComboBox<String> operationCombo;
    @FXML private ImageView originalImageView;
    @FXML private ImageView processedImageView;
    @FXML private Label noImageLabel;
    @FXML private Label noProcessedLabel;
    @FXML private Button btnScale;
    @FXML private Button btnRotateLeft;
    @FXML private Button btnRotateRight;

    private BufferedImage originalImage;
    private BufferedImage processedImage;
    private StackPane rootPane;

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        operationCombo.getItems().addAll(
                "Negatyw",
                "Progowanie",
                "Konturowanie"
        );
    }

    @FXML
    private void onLoadImage() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Wybierz obraz");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Obrazy JPG", "*.jpg", "*.jpeg", "*.JPG", "*.JPEG"),
                new FileChooser.ExtensionFilter("Wszystkie pliki", "*.*")
        );

        Stage stage = (Stage) btnLoad.getScene().getWindow();
        File file = fileChooser.showOpenDialog(stage);

        if (file == null) return;

        String name = file.getName().toLowerCase();
        if (!name.endsWith(".jpg") && !name.endsWith(".jpeg")) {
            showToast("Niedozwolony format pliku", ToastUtil.Type.ERROR);
            return;
        }

        try {
            originalImage = ImageIO.read(file);
            if (originalImage == null) throw new IOException("Nie można odczytać pliku");

            processedImage = null;
            Image fxImage = SwingFXUtils.toFXImage(originalImage, null);
            originalImageView.setImage(fxImage);
            processedImageView.setImage(null);
            noImageLabel.setVisible(false);
            noProcessedLabel.setVisible(true);

            operationCombo.setDisable(false);
            btnExecute.setDisable(false);
            btnSave.setDisable(false);
            btnScale.setDisable(false);
            btnRotateLeft.setDisable(false);
            btnRotateRight.setDisable(false);

            showToast("Pomyślnie załadowano plik", ToastUtil.Type.SUCCESS);
        } catch (IOException e) {
            showToast("Nie udało się załadować pliku", ToastUtil.Type.ERROR);
        }
    }

    @FXML
    private void onExecute() {
        String selected = operationCombo.getValue();
        if (selected == null) {
            showToast("Nie wybrano operacji do wykonania", ToastUtil.Type.WARNING);
            return;
        }

        switch (selected) {
            case "Negatyw"      -> applyNegative();
            case "Progowanie"   -> showThresholdDialog();
            case "Konturowanie" -> applyContour();
        }
    }
    private void applyNegative() {
        try {
            BufferedImage source = processedImage != null ? processedImage : originalImage;
            int width = source.getWidth();
            int height = source.getHeight();
            BufferedImage result = new BufferedImage(width, height, source.getType());

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = source.getRGB(x, y);
                    int a = (pixel >> 24) & 0xff;
                    int r = 255 - ((pixel >> 16) & 0xff);
                    int g = 255 - ((pixel >> 8)  & 0xff);
                    int b = 255 - ( pixel        & 0xff);
                    result.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
                }
            }

            processedImage = result;
            processedImageView.setImage(SwingFXUtils.toFXImage(processedImage, null));
            noProcessedLabel.setVisible(false);
            showToast("Negatyw został wygenerowany pomyślnie!", ToastUtil.Type.SUCCESS);
        } catch (Exception e) {
            showToast("Nie udało się wykonać negatywu.", ToastUtil.Type.ERROR);
        }
    }

    private void showThresholdDialog() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Progowanie obrazu");
        dialog.setHeaderText(null);

        ButtonType executeBtn = new ButtonType("Wykonaj progowanie", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtn = new ButtonType("Anuluj", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(executeBtn, cancelBtn);

        TextField thresholdField = new TextField();
        thresholdField.setPromptText("Wartość progu (0-255)");

        Label thresholdError = new Label();
        thresholdError.setStyle("-fx-text-fill: red; -fx-font-size: 11;");

        thresholdField.setTextFormatter(new TextFormatter<>(change -> {
            String text = change.getControlNewText();
            if (text.matches("\\d{0,3}")) {
                int val = text.isEmpty() ? 0 : Integer.parseInt(text);
                return val <= 255 ? change : null;
            }
            return null;
        }));

        VBox content = new VBox(10,
                new Label("Podaj próg (0-255):"),
                thresholdField,
                thresholdError
        );
        content.setPrefWidth(280);
        dialog.getDialogPane().setContent(content);

        javafx.scene.Node executeBtnNode = dialog.getDialogPane().lookupButton(executeBtn);
        executeBtnNode.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            if (thresholdField.getText().trim().isEmpty()) {
                thresholdError.setText("Pole jest wymagane");
                e.consume();
            } else {
                thresholdError.setText("");
            }
        });

        dialog.showAndWait().ifPresent(result -> {
            if (result == executeBtn) {
                int threshold = Integer.parseInt(thresholdField.getText().trim());
                applyThreshold(threshold);
            }
        });
    }
    private void applyThreshold(int threshold){
        try {
            BufferedImage source = processedImage != null ? processedImage : originalImage;
            int width = source.getWidth();
            int height = source.getHeight();
            BufferedImage result = new BufferedImage(width, height, source.getType());

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int pixel = source.getRGB(x, y);
                    int a = (pixel >> 24) & 0xff;
                    int r = (pixel >> 16) & 0xff;
                    int g = (pixel >> 8)  & 0xff;
                    int b =  pixel        & 0xff;

                    int gray = (int)(0.299 * r + 0.587 * g + 0.114 * b);
                    int value = gray > threshold ? 255 : 0;

                    result.setRGB(x, y, (a << 24) | (value << 16) | (value << 8) | value);
                }
            }

            processedImage = result;
            processedImageView.setImage(SwingFXUtils.toFXImage(processedImage, null));
            noProcessedLabel.setVisible(false);
            showToast("Negatyw został wygenerowany pomyślnie!", ToastUtil.Type.SUCCESS);
        } catch (Exception e) {
            showToast("Nie udało się wykonać negatywu.", ToastUtil.Type.ERROR);
        }
    }

    private void applyContour(){
        try {
            BufferedImage source = processedImage != null ? processedImage : originalImage;
            int width = source.getWidth();
            int height = source.getHeight();
            BufferedImage result = new BufferedImage(width, height, source.getType());

            int[][] gx = {
                    {-1,  0,  1},
                    {-2,  0,  2},
                    {-1,  0,  1}
            };

            int[][] gy = {
                    {-1, -2, -1},
                    { 0,  0,  0},
                    { 1,  2,  1}
            };

            for(int y=1; y<height-1;y++) {
                for (int x=1; x<width-1; x++) {
                    int sumX = 0;
                    int sumY = 0;
                    for (int ky = -1; ky <= 1; ky++) {
                        for (int kx = -1; kx <= 1; kx++) {
                            int neighbor = source.getRGB(x + kx, y + ky);
                            int r = (neighbor >> 16) & 0xff;
                            int g = (neighbor >> 8) & 0xff;
                            int b = neighbor & 0xff;
                            int gray = (int) (0.299 * r + 0.587 * g + 0.114 * b);

                            sumX += gray * gx[ky + 1][kx + 1];
                            sumY += gray * gy[ky + 1][kx + 1];
                        }
                    }
                    double magnitude = Math.sqrt(sumX*sumX + sumY*sumY);
                    int value = Math.min((int)magnitude, 255);
                    result.setRGB(x,y,(255<<24)|(value<<16)|(value<<8)|value);
                }
            }
            processedImage = result;
            processedImageView.setImage(SwingFXUtils.toFXImage(processedImage, null));
            noProcessedLabel.setVisible(false);
            showToast("Konturowanie zostało wygenerowane pomyślnie!", ToastUtil.Type.SUCCESS);
        } catch (Exception e) {
            showToast("Nie udało się wykonać konturowania.", ToastUtil.Type.ERROR);
        }
    }
    @FXML
    private void onSave() {
        if (originalImage == null) return;

        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle("Zapisz obraz");
        dialog.setHeaderText(null);

        ButtonType saveBtn = new ButtonType("Zapisz", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtn = new ButtonType("Anuluj", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, cancelBtn);

        TextField nameField = new TextField();
        nameField.setPromptText("Podaj nazwę pliku (bez rozszerzenia)");
        nameField.setMaxWidth(300);
        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: red; -fx-font-size: 12;");

        if (processedImage == null) {
            Label warningLabel = new Label("Na pliku nie zostały wykonane żadne operacje!");
            warningLabel.setStyle("-fx-text-fill: orange; -fx-font-size: 12;");
            dialog.getDialogPane().setContent(
                    new javafx.scene.layout.VBox(8, warningLabel, nameField, errorLabel)
            );
        } else {
            dialog.getDialogPane().setContent(
                    new javafx.scene.layout.VBox(8, nameField, errorLabel)
            );
        }

        javafx.scene.Node saveBtnNode = dialog.getDialogPane().lookupButton(saveBtn);
        saveBtnNode.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            String val = nameField.getText().trim();
            if (val.length() < 3) {
                errorLabel.setText("Wpisz co najmniej 3 znaki");
                e.consume();
            }
        });
        nameField.setTextFormatter(new TextFormatter<>(change ->
                change.getControlNewText().length() <= 100 ? change : null
        ));

        dialog.setResultConverter(btn -> {
            if (btn == saveBtn) return nameField.getText().trim();
            return null;
        });

        dialog.showAndWait().ifPresent(fileName -> {
            if (fileName == null || fileName.length() < 3) return;
            saveImage(fileName);
        });
    }

    private void saveImage(String fileName) {
        try {
            String home = System.getProperty("user.home");
            Path imagesDir = Paths.get(home, "Pictures");
            if (!Files.exists(imagesDir)) imagesDir = Paths.get(home);

            Path outputPath = imagesDir.resolve(fileName + ".jpg");

            if (Files.exists(outputPath)) {
                showToast("Plik " + fileName + ".jpg już istnieje w systemie. Podaj inną nazwę pliku!", ToastUtil.Type.ERROR);
                return;
            }

            BufferedImage toSave = processedImage != null ? processedImage : originalImage;
            ImageIO.write(toSave, "jpg", outputPath.toFile());
            showToast("Zapisano obraz w pliku " + fileName + ".jpg", ToastUtil.Type.SUCCESS);
        } catch (IOException e) {
            showToast("Nie udało się zapisać pliku " + fileName + ".jpg", ToastUtil.Type.ERROR);
        }
    }

    private void showToast(String message, ToastUtil.Type type) {
        Stage stage = (Stage) btnLoad.getScene().getWindow();
        ToastUtil.show(stage, message, type);
    }

    @FXML
    private void onScale(){
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Skaluj obraz");
        dialog.setHeaderText(null);

        ButtonType scaleBtn = new ButtonType("Zmień Rozmiar", ButtonBar.ButtonData.OK_DONE);
        ButtonType resetBtn = new ButtonType("Przywróć oryginalne", ButtonBar.ButtonData.LEFT);
        ButtonType cancelBtn = new ButtonType("Anuluj", ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().addAll(scaleBtn, resetBtn, cancelBtn);

        TextField widthField = new TextField();
        widthField.setPromptText("Szerokość (0-3000)");

        TextField heightField = new TextField();
        heightField.setPromptText("Wysokość (0-3000)");

        Label widthError = new Label();
        widthError.setStyle("-fx-text-fill: red; -fx-font-size: 11;");
        Label heightError = new Label();
        heightError.setStyle("-fx-text-fill: red; -fx-font-size: 11;");

        widthField.setTextFormatter(new TextFormatter<>(change -> {
            String text = change.getControlNewText();
            if (text.matches("\\d{0,4}")) {
                int val = text.isEmpty() ? 0 : Integer.parseInt(text);
                return val <= 3000 ? change : null;
            }
            return null;
        }));

        heightField.setTextFormatter(new TextFormatter<>(change -> {
            String text = change.getControlNewText();
            if (text.matches("\\d{0,4}")) {
                int val = text.isEmpty() ? 0 : Integer.parseInt(text);
                return val <= 3000 ? change : null;
            }
            return null;
        }));

        Label currentSize = new Label("Aktualny rozmiar: " +
                (processedImage != null ? processedImage.getWidth() : originalImage.getWidth()) +
                " x " +
                (processedImage != null ? processedImage.getHeight() : originalImage.getHeight()) +
                " px");
        currentSize.setStyle("-fx-font-size: 12; -fx-text-fill: #555;");

        VBox content = new VBox(10,
                currentSize,
                new Label("Szerokość (px):"), widthField, widthError,
                new Label("Wysokość (px):"), heightField, heightError
        );
        content.setPrefWidth(280);
        dialog.getDialogPane().setContent(content);
        javafx.scene.Node scaleBtnNode = dialog.getDialogPane().lookupButton(scaleBtn);
        scaleBtnNode.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            boolean valid = true;

            if (widthField.getText().trim().isEmpty()) {
                widthError.setText("Pole jest wymagane");
                valid = false;
            } else {
                widthError.setText("");
            }

            if (heightField.getText().trim().isEmpty()) {
                heightError.setText("Pole jest wymagane");
                valid = false;
            } else {
                heightError.setText("");
            }

            if (!valid) e.consume();
        });
        dialog.showAndWait().ifPresent(result -> {
            if (result == scaleBtn) {
                int newWidth = Integer.parseInt(widthField.getText().trim());
                int newHeight = Integer.parseInt(heightField.getText().trim());
                scaleImage(newWidth, newHeight);
            } else if (result == resetBtn) {
                processedImage = null;
                processedImageView.setImage(SwingFXUtils.toFXImage(originalImage, null));
                noProcessedLabel.setVisible(false);
                showToast("Przywrócono oryginalne wymiary", ToastUtil.Type.INFO);
            }
        });
    }
    private void scaleImage(int newWidth, int newHeight){
        try {
            BufferedImage source = processedImage != null ? processedImage : originalImage;
            BufferedImage scaled = new BufferedImage(newWidth, newHeight, source.getType());

            java.awt.Graphics2D g2d = scaled.createGraphics();
            g2d.setRenderingHint(
                    java.awt.RenderingHints.KEY_INTERPOLATION,
                    java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR
            );
            g2d.drawImage(source, 0, 0, newWidth, newHeight, null);
            g2d.dispose();

            processedImage = scaled;
            processedImageView.setImage(SwingFXUtils.toFXImage(processedImage, null));
            noProcessedLabel.setVisible(false);
            showToast("Przeskalowano obraz do " + newWidth + "x" + newHeight + " px", ToastUtil.Type.SUCCESS);
        } catch (Exception e) {
            showToast("Nie udało się przeskalować obrazu", ToastUtil.Type.ERROR);
        }
    }

    @FXML
    private void onRotateLeft() {
        rotateImage(-90);
    }

    @FXML
    private void onRotateRight() {
        rotateImage(90);
    }

    private void rotateImage(int degrees) {
        try {
            BufferedImage source = processedImage != null ? processedImage : originalImage;

            int w = source.getWidth();
            int h = source.getHeight();

            BufferedImage rotated = new BufferedImage(h, w, source.getType());
            java.awt.Graphics2D g2d = rotated.createGraphics();

            if (degrees == 90) {
                g2d.translate(h, 0);
                g2d.rotate(Math.toRadians(90));
            } else {
                g2d.translate(0, w);
                g2d.rotate(Math.toRadians(-90));
            }

            g2d.drawImage(source, 0, 0, null);
            g2d.dispose();

            processedImage = rotated;
            processedImageView.setImage(SwingFXUtils.toFXImage(processedImage, null));
            noProcessedLabel.setVisible(false);

        } catch (Exception e) {
            showToast("Nie udało się obrócić obrazu", ToastUtil.Type.ERROR);
        }
    }

}