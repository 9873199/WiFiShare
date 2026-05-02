package com.wifishare.controller;

import com.google.zxing.WriterException;
import com.wifishare.dao.WiFiConfigDao;
import com.wifishare.model.WiFiConfig;
import com.wifishare.util.QRCodeUtil;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.AnchorPane;
import javafx.stage.FileChooser;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ResourceBundle;

public class MainController implements Initializable {

    @FXML
    private TextField ssidField;

    @FXML
    private TextField passwordField;

    @FXML
    private ComboBox<String> encryptionComboBox;

    @FXML
    private ComboBox<String> validityComboBox;

    @FXML
    private Slider sizeSlider;

    @FXML
    private ImageView qrImageView;

    @FXML
    private ListView<String> historyListView;

    @FXML
    private Label statusLabel;

    @FXML
    private Label qrContentLabel;

    @FXML
    private Label expiryLabel;

    @FXML
    private TextField validateTextField;

    @FXML
    private Label validateResultLabel;

    @FXML
    private AnchorPane qrContainer;

    private BufferedImage currentQRImage;
    private byte[] currentQRImageBytes;
    private String currentQRContent;
    private WiFiConfigDao wifiConfigDao;
    private List<WiFiConfig> historyConfigs;
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private Long currentExpiryTimestamp = null;

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        wifiConfigDao = new WiFiConfigDao();

        encryptionComboBox.getItems().addAll("WPA/WPA2", "WEP", "无加密");
        encryptionComboBox.setValue("WPA/WPA2");

        validityComboBox.getItems().addAll(
            "永久有效",
            "1天",
            "7天",
            "30天"
        );
        validityComboBox.setValue("永久有效");

        refreshHistory();

        sizeSlider.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (currentQRContent != null && !currentQRContent.isEmpty()) {
                int newSize = newValue.intValue();
                if (oldValue.intValue() != newSize) {
                    regenerateQRCode();
                }
            }
        });

        statusLabel.setText("就绪");
    }

    @FXML
    private void generateQRCode() {
        String ssid = ssidField.getText().trim();
        String password = passwordField.getText();
        String encryptionType = encryptionComboBox.getValue();
        String validity = validityComboBox.getValue();

        if (ssid.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "输入错误", "WiFi 名称不能为空");
            statusLabel.setText("请输入 WiFi 名称");
            return;
        }

        String encryptionCode = mapEncryptionType(encryptionType);

        // 计算过期时间
        currentExpiryTimestamp = calculateExpiryTimestamp(validity);

        currentQRContent = QRCodeUtil.generateWiFiQRContent(ssid, password, encryptionCode, currentExpiryTimestamp);

        int size = (int) sizeSlider.getValue();

        try {
            currentQRImage = QRCodeUtil.generateQRCodeImage(currentQRContent, size, size);
            currentQRImageBytes = bufferedImageToBytes(currentQRImage, "PNG");

            Image fxImage = bytesToImage(currentQRImageBytes);
            qrImageView.setImage(fxImage);
            qrImageView.setFitWidth(size);
            qrImageView.setFitHeight(size);

            qrContentLabel.setText("内容: " + currentQRContent);

            updateExpiryLabel();

            statusLabel.setText("二维码生成成功，大小: " + size + "x" + size);
        } catch (WriterException | IOException e) {
            showAlert(Alert.AlertType.ERROR, "生成失败", "二维码生成出错: " + e.getMessage());
            statusLabel.setText("二维码生成失败");
        }
    }

    private void updateExpiryLabel() {
        if (currentExpiryTimestamp == null) {
            expiryLabel.setText("永久有效");
            expiryLabel.setStyle("-fx-text-fill: #4CAF50; -fx-font-weight: bold;");
        } else {
            LocalDateTime expiryDateTime = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(currentExpiryTimestamp),
                java.time.ZoneId.systemDefault()
            );
            expiryLabel.setText("过期时间: " + expiryDateTime.format(dateFormatter));
            expiryLabel.setStyle("-fx-text-fill: #FF9800; -fx-font-weight: bold;");
        }
    }

    private Long calculateExpiryTimestamp(String validity) {
        if (validity == null || "永久有效".equals(validity)) {
            return null;
        }

        long millis = System.currentTimeMillis();
        return switch (validity) {
            case "1天" -> millis + 24 * 60 * 60 * 1000L;
            case "7天" -> millis + 7 * 24 * 60 * 60 * 1000L;
            case "30天" -> millis + 30 * 24 * 60 * 60 * 1000L;
            default -> null;
        };
    }

    private void regenerateQRCode() {
        if (currentQRContent == null || currentQRContent.isEmpty()) {
            return;
        }

        int size = (int) sizeSlider.getValue();

        try {
            currentQRImage = QRCodeUtil.generateQRCodeImage(currentQRContent, size, size);
            currentQRImageBytes = bufferedImageToBytes(currentQRImage, "PNG");

            Image fxImage = bytesToImage(currentQRImageBytes);
            qrImageView.setImage(fxImage);
            qrImageView.setFitWidth(size);
            qrImageView.setFitHeight(size);

            qrContainer.setPrefWidth(size + 50);
            qrContainer.setPrefHeight(size + 50);

            statusLabel.setText("二维码已更新，大小: " + size + "x" + size);
        } catch (WriterException | IOException e) {
            statusLabel.setText("二维码更新失败");
        }
    }

    @FXML
    private void validateQRCode() {
        String content = validateTextField.getText().trim();
        if (content.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "输入错误", "请输入要验证的二维码内容");
            return;
        }

        QRCodeUtil.WiFiInfo info = QRCodeUtil.parseQRCode(content);
        if (info == null) {
            validateResultLabel.setText("无效的二维码格式");
            validateResultLabel.setStyle("-fx-text-fill: #F44336;");
            statusLabel.setText("验证失败：无效格式");
            return;
        }

        StringBuilder result = new StringBuilder();
        result.append("SSID: ").append(info.ssid).append("\n");
        if (info.encryptionType != null) {
            result.append("加密: ").append(info.encryptionType).append("\n");
        }
        if (info.password != null) {
            result.append("密码: ").append("***").append("\n");
        }

        if (info.isExpired()) {
            result.append("\n⚠️ 此二维码已过期！");
            validateResultLabel.setText(result.toString());
            validateResultLabel.setStyle("-fx-text-fill: #F44336; -fx-font-weight: bold;");
            statusLabel.setText("验证结果：已过期");
        } else if (info.expiryTimestamp != null) {
            LocalDateTime expiryTime = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(info.expiryTimestamp),
                java.time.ZoneId.systemDefault()
            );
            result.append("\n✅ 有效，过期时间: ").append(expiryTime.format(dateFormatter));
            validateResultLabel.setText(result.toString());
            validateResultLabel.setStyle("-fx-text-fill: #4CAF50;");
            statusLabel.setText("验证结果：有效");
        } else {
            result.append("\n✅ 永久有效");
            validateResultLabel.setText(result.toString());
            validateResultLabel.setStyle("-fx-text-fill: #4CAF50;");
            statusLabel.setText("验证结果：永久有效");
        }
    }

    private byte[] bufferedImageToBytes(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, format, baos);
        return baos.toByteArray();
    }

    private Image bytesToImage(byte[] bytes) {
        return new Image(new ByteArrayInputStream(bytes));
    }

    private BufferedImage convertToRGB(BufferedImage source) {
        BufferedImage rgbImage = new BufferedImage(
            source.getWidth(),
            source.getHeight(),
            BufferedImage.TYPE_3BYTE_BGR
        );
        Graphics2D graphics = rgbImage.createGraphics();
        graphics.drawImage(source, 0, 0, null);
        graphics.dispose();
        return rgbImage;
    }

    private String mapEncryptionType(String displayText) {
        if (displayText == null) {
            return "WPA";
        }
        return switch (displayText) {
            case "WPA/WPA2" -> "WPA";
            case "WEP" -> "WEP";
            case "无加密" -> "NONE";
            default -> "WPA";
        };
    }

    private String mapEncryptionToDisplay(String code) {
        if (code == null) {
            return "WPA/WPA2";
        }
        return switch (code) {
            case "WPA" -> "WPA/WPA2";
            case "WEP" -> "WEP";
            case "NONE" -> "无加密";
            default -> "WPA/WPA2";
        };
    }

    @FXML
    private void saveToHistory() {
        String ssid = ssidField.getText().trim();
        String password = passwordField.getText();
        String encryptionType = encryptionComboBox.getValue();

        if (ssid.isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "输入错误", "WiFi 名称不能为空");
            return;
        }

        String encryptionCode = mapEncryptionType(encryptionType);
        WiFiConfig config = new WiFiConfig(ssid, password, encryptionCode);

        try {
            wifiConfigDao.save(config);
            statusLabel.setText("已保存到历史记录");
            refreshHistory();
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "保存失败", "保存到历史记录出错: " + e.getMessage());
            statusLabel.setText("保存失败");
        }
    }

    @FXML
    private void saveAsImage() {
        if (currentQRImage == null) {
            showAlert(Alert.AlertType.WARNING, "提示", "请先生成二维码");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("保存二维码图片");
        fileChooser.setInitialFileName("wifi_qrcode_" + System.currentTimeMillis());

        fileChooser.getExtensionFilters().addAll(
            new FileChooser.ExtensionFilter("PNG 图片", "*.png"),
            new FileChooser.ExtensionFilter("JPEG 图片", "*.jpg", "*.jpeg")
        );

        File file = fileChooser.showSaveDialog(qrImageView.getScene().getWindow());

        if (file != null) {
            try {
                String format = file.getName().toLowerCase().endsWith(".png") ? "PNG" : "JPEG";
                QRCodeUtil.saveQRCodeImage(currentQRImage, file.getAbsolutePath(), format);
                statusLabel.setText("图片已保存到: " + file.getAbsolutePath());
            } catch (IOException e) {
                showAlert(Alert.AlertType.ERROR, "保存失败", "保存图片出错: " + e.getMessage());
                statusLabel.setText("保存失败");
            }
        }
    }

    @FXML
    private void copyToClipboard() {
        if (currentQRImageBytes == null) {
            showAlert(Alert.AlertType.WARNING, "提示", "请先生成二维码");
            return;
        }

        try {
            BufferedImage rgbImage = convertToRGB(currentQRImage);
            byte[] rgbBytes = bufferedImageToBytes(rgbImage, "PNG");
            Image fxImage = bytesToImage(rgbBytes);

            javafx.scene.input.Clipboard clipboard = javafx.scene.input.Clipboard.getSystemClipboard();
            javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
            content.putImage(fxImage);
            clipboard.setContent(content);

            statusLabel.setText("二维码已复制到剪贴板");
        } catch (Exception e) {
            showAlert(Alert.AlertType.ERROR, "复制失败", "复制到剪贴板出错: " + e.getMessage());
            e.printStackTrace();
            statusLabel.setText("复制失败");
        }
    }

    @FXML
    private void loadSelectedHistory() {
        int selectedIndex = historyListView.getSelectionModel().getSelectedIndex();

        if (selectedIndex < 0 || historyConfigs == null || selectedIndex >= historyConfigs.size()) {
            showAlert(Alert.AlertType.WARNING, "提示", "请先选择一条历史记录");
            return;
        }

        WiFiConfig config = historyConfigs.get(selectedIndex);

        ssidField.setText(config.getSsid());
        passwordField.setText(config.getPassword());
        encryptionComboBox.setValue(mapEncryptionToDisplay(config.getEncryptionType()));
        validityComboBox.setValue("永久有效"); // 默认重置

        statusLabel.setText("已加载历史记录: " + config.getSsid());
    }

    @FXML
    private void deleteSelectedHistory() {
        int selectedIndex = historyListView.getSelectionModel().getSelectedIndex();

        if (selectedIndex < 0 || historyConfigs == null || selectedIndex >= historyConfigs.size()) {
            showAlert(Alert.AlertType.WARNING, "提示", "请先选择一条历史记录");
            return;
        }

        WiFiConfig config = historyConfigs.get(selectedIndex);

        Alert confirmAlert = new Alert(Alert.AlertType.CONFIRMATION);
        confirmAlert.setTitle("确认删除");
        confirmAlert.setHeaderText(null);
        confirmAlert.setContentText("确定要删除历史记录: " + config.getSsid() + " 吗？");

        confirmAlert.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                try {
                    wifiConfigDao.deleteById(config.getId());
                    statusLabel.setText("已删除历史记录: " + config.getSsid());
                    refreshHistory();
                } catch (Exception e) {
                    showAlert(Alert.AlertType.ERROR, "删除失败", "删除历史记录出错: " + e.getMessage());
                    statusLabel.setText("删除失败");
                }
            }
        });
    }

    @FXML
    private void refreshHistory() {
        try {
            historyConfigs = wifiConfigDao.findAll();
            historyListView.getItems().clear();

            if (historyConfigs.isEmpty()) {
                historyListView.getItems().add("暂无历史记录");
            } else {
                for (WiFiConfig config : historyConfigs) {
                    String displayText = String.format(
                        "%s [%s] - %s",
                        config.getSsid(),
                        mapEncryptionToDisplay(config.getEncryptionType()),
                        config.getUpdateTime().format(dateFormatter)
                    );
                    historyListView.getItems().add(displayText);
                }
            }
        } catch (Exception e) {
            historyListView.getItems().clear();
            historyListView.getItems().add("加载历史记录失败: " + e.getMessage());
        }
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
