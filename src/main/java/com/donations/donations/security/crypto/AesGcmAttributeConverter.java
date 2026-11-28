package com.donations.donations.security.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Conversor JPA para Criptografia Autenticada em Repouso (AES-256-GCM) de dados sensíveis (PII/KYC).
 * Compatível retroativamente com valores legados em texto simples na base de dados.
 */
@Component
@Converter
public class AesGcmAttributeConverter implements AttributeConverter<String, String> {

    private static final String PREFIX = "ENC:v1:";
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static volatile SecretKey staticSecretKey;

    public AesGcmAttributeConverter(
            @Value("${app.security.encryption-key:}") String encryptionKey,
            @Value("${jwt.secret:}") String fallbackJwtSecret
    ) {
        String keyMaterial = (encryptionKey != null && !encryptionKey.isBlank())
                ? encryptionKey.trim()
                : ((fallbackJwtSecret != null && !fallbackJwtSecret.isBlank())
                ? fallbackJwtSecret.trim()
                : "txopa-default-fallback-dev-encryption-key-256");
        staticSecretKey = deriveAes256Key(keyMaterial);
    }

    public AesGcmAttributeConverter() {
        if (staticSecretKey == null) {
            String envKey = System.getenv("APP_ENCRYPTION_KEY");
            if (envKey == null || envKey.isBlank()) {
                envKey = "txopa-default-fallback-dev-encryption-key-256";
            }
            staticSecretKey = deriveAes256Key(envKey);
        }
    }

    private static SecretKey deriveAes256Key(String secret) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(secret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao inicializar chave AES-256-GCM", e);
        }
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isBlank()) {
            return attribute;
        }
        if (attribute.startsWith(PREFIX)) {
            return attribute; // Já encriptado
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, staticSecretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherText = cipher.doFinal(attribute.getBytes(StandardCharsets.UTF_8));

            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherText.length);
            buffer.put(iv);
            buffer.put(cipherText);

            return PREFIX + Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new IllegalStateException("Erro ao encriptar campo sensível para a base de dados", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return dbData;
        }
        if (!dbData.startsWith(PREFIX)) {
            // Valor legado ainda em texto simples
            return dbData;
        }
        try {
            String base64Payload = dbData.substring(PREFIX.length());
            byte[] decoded = Base64.getDecoder().decode(base64Payload);
            if (decoded.length <= IV_LENGTH_BYTES) {
                return dbData;
            }

            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[IV_LENGTH_BYTES];
            buffer.get(iv);
            byte[] cipherText = new byte[buffer.remaining()];
            buffer.get(cipherText);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, staticSecretKey, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plainText = cipher.doFinal(cipherText);
            return new String(plainText, StandardCharsets.UTF_8);
        } catch (Exception e) {
            // Se a chave mudou ou registo antigo corrompido, evita quebrar a leitura
            return "[ENCRYPTED]";
        }
    }
}
