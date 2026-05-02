package com.wifishare.util;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class AESUtil {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/ECB/PKCS5Padding";
    private static final String DEFAULT_KEY = "WiFiShareSecretKey2024";

    private static SecretKey getSecretKey() throws NoSuchAlgorithmException {
        byte[] keyBytes = DEFAULT_KEY.getBytes(StandardCharsets.UTF_8);
        byte[] trimmedKey = new byte[16];
        System.arraycopy(keyBytes, 0, trimmedKey, 0, Math.min(keyBytes.length, 16));
        return new SecretKeySpec(trimmedKey, ALGORITHM);
    }

    public static String encrypt(String data) {
        try {
            SecretKey secretKey = getSecretKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] encryptedBytes = cipher.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encryptedBytes);
        } catch (Exception e) {
            throw new RuntimeException("AES 加密失败", e);
        }
    }

    public static String decrypt(String encryptedData) {
        try {
            SecretKey secretKey = getSecretKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            byte[] decodedBytes = Base64.getDecoder().decode(encryptedData);
            byte[] decryptedBytes = cipher.doFinal(decodedBytes);
            return new String(decryptedBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new RuntimeException("AES 解密失败", e);
        }
    }

    public static void main(String[] args) {
        String original = "MyWiFiPassword123";
        System.out.println("原文: " + original);
        
        String encrypted = encrypt(original);
        System.out.println("加密后: " + encrypted);
        
        String decrypted = decrypt(encrypted);
        System.out.println("解密后: " + decrypted);
        
        System.out.println("是否匹配: " + original.equals(decrypted));
    }
}
