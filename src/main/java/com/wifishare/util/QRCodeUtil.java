package com.wifishare.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.client.j2se.MatrixToImageConfig;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class QRCodeUtil {

    public static String generateWiFiQRContent(String ssid, String password, String encryptionType) {
        return generateWiFiQRContent(ssid, password, encryptionType, null);
    }

    public static String generateWiFiQRContent(String ssid, String password, String encryptionType, Long expiryTimestamp) {
        StringBuilder content = new StringBuilder("WIFI:");
        
        if (encryptionType != null && !encryptionType.isEmpty() && !"NONE".equals(encryptionType)) {
            content.append("T:").append(encryptionType).append(";");
        }
        
        if (ssid != null && !ssid.isEmpty()) {
            content.append("S:").append(escapeSpecialChars(ssid)).append(";");
        }
        
        if (password != null && !password.isEmpty()) {
            content.append("P:").append(escapeSpecialChars(password)).append(";");
        }
        
        // 如果有过期时间，加密后添加到自定义字段 E:
        if (expiryTimestamp != null && expiryTimestamp > 0) {
            try {
                String encryptedExpiry = AESUtil.encrypt(String.valueOf(expiryTimestamp));
                content.append("E:").append(escapeSpecialChars(encryptedExpiry)).append(";");
            } catch (Exception e) {
                System.err.println("加密过期时间失败: " + e.getMessage());
            }
        }
        
        content.append(";");
        
        return content.toString();
    }

    private static String escapeSpecialChars(String input) {
        return input.replace("\\", "\\\\")
                    .replace(";", "\\;")
                    .replace(",", "\\,")
                    .replace("\"", "\\\"")
                    .replace(":", "\\:");
    }

    private static String unescapeSpecialChars(String input) {
        return input.replace("\\;", ";")
                    .replace("\\,", ",")
                    .replace("\\\"", "\"")
                    .replace("\\:", ":")
                    .replace("\\\\", "\\");
    }

    public static class WiFiInfo {
        public String ssid;
        public String password;
        public String encryptionType;
        public Long expiryTimestamp;  // null 表示永不过期
        public boolean isValidated;

        public WiFiInfo(String ssid, String password, String encryptionType, Long expiryTimestamp) {
            this.ssid = ssid;
            this.password = password;
            this.encryptionType = encryptionType;
            this.expiryTimestamp = expiryTimestamp;
            this.isValidated = false;
        }

        public boolean isExpired() {
            if (expiryTimestamp == null) {
                return false;
            }
            return System.currentTimeMillis() > expiryTimestamp;
        }

        public LocalDateTime getExpiryDateTime() {
            if (expiryTimestamp == null) {
                return null;
            }
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(expiryTimestamp), ZoneId.systemDefault());
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("WiFi [SSID: ").append(ssid);
            if (encryptionType != null) {
                sb.append(", 加密: ").append(encryptionType);
            }
            if (expiryTimestamp != null) {
                sb.append(", 过期: ").append(isExpired() ? "已过期" : "未过期");
                sb.append(" (").append(getExpiryDateTime()).append(")");
            } else {
                sb.append(", 永久有效");
            }
            sb.append("]");
            return sb.toString();
        }
    }

    public static WiFiInfo parseQRCode(String content) {
        if (content == null || !content.startsWith("WIFI:")) {
            return null;
        }

        String data = content.substring(5);
        String ssid = null;
        String password = null;
        String encryptionType = null;
        Long expiryTimestamp = null;

        // 正则匹配 K:V 格式，支持转义
        Pattern pattern = Pattern.compile("([TSEP]):((?:[^;\\\\]|\\\\.)*);");
        Matcher matcher = pattern.matcher(data);

        while (matcher.find()) {
            String key = matcher.group(1);
            String value = unescapeSpecialChars(matcher.group(2));

            switch (key) {
                case "T":
                    encryptionType = value;
                    break;
                case "S":
                    ssid = value;
                    break;
                case "P":
                    password = value;
                    break;
                case "E":
                    try {
                        String decrypted = AESUtil.decrypt(value);
                        expiryTimestamp = Long.parseLong(decrypted);
                    } catch (Exception e) {
                        System.err.println("解密过期时间失败: " + e.getMessage());
                    }
                    break;
            }
        }

        return new WiFiInfo(ssid, password, encryptionType, expiryTimestamp);
    }

    public static BufferedImage generateQRCodeImage(String content, int width, int height) throws WriterException {
        long startTime = System.currentTimeMillis();
        
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);

        BitMatrix bitMatrix = new MultiFormatWriter().encode(
            content,
            BarcodeFormat.QR_CODE,
            width,
            height,
            hints
        );

        MatrixToImageConfig config = new MatrixToImageConfig(0xFF000000, 0xFFFFFFFF);
        BufferedImage image = MatrixToImageWriter.toBufferedImage(bitMatrix, config);
        
        long endTime = System.currentTimeMillis();
        System.out.println("二维码生成耗时: " + (endTime - startTime) + "ms");
        
        return image;
    }

    public static void saveQRCodeImage(BufferedImage image, String filePath, String format) throws IOException {
        File outputFile = new File(filePath);
        ImageIO.write(image, format, outputFile);
    }

    public static byte[] toByteArray(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, format, baos);
        return baos.toByteArray();
    }

    public static BufferedImage toBufferedImage(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    public static String decodeQRCode(BufferedImage image) throws NotFoundException {
        LuminanceSource source = new BufferedImageLuminanceSource(image);
        BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
        
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        
        Result result = new MultiFormatReader().decode(bitmap);
        return result.getText();
    }

    public static void main(String[] args) {
        try {
            String ssid = "我的WiFi测试";
            String password = "TestPassword123!";
            String encryption = "WPA";
            
            // 测试永不过期的二维码
            String content = generateWiFiQRContent(ssid, password, encryption);
            System.out.println("永不过期二维码内容: " + content);
            
            WiFiInfo info = parseQRCode(content);
            System.out.println("解析结果: " + info);
            System.out.println("是否过期: " + info.isExpired());
            
            // 测试带过期时间的二维码
            long expiry = System.currentTimeMillis() + 24 * 60 * 60 * 1000; // 24小时后
            String contentWithExpiry = generateWiFiQRContent(ssid, password, encryption, expiry);
            System.out.println("\n带过期时间的二维码内容: " + contentWithExpiry);
            
            WiFiInfo infoWithExpiry = parseQRCode(contentWithExpiry);
            System.out.println("解析结果: " + infoWithExpiry);
            System.out.println("是否过期: " + infoWithExpiry.isExpired());
            
            BufferedImage image = generateQRCodeImage(contentWithExpiry, 300, 300);
            saveQRCodeImage(image, "test_qrcode_with_expiry.png", "PNG");
            System.out.println("二维码已保存到 test_qrcode_with_expiry.png");
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
