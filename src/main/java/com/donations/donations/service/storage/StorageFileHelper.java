package com.donations.donations.service.storage;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Utilitário seguro para extração e validação de uploads (Item 16 — Restringir Uploads).
 * Verifica tamanho máximo, tipo MIME real através de Magic Bytes (assinatura binária)
 * e bloqueia ficheiros políglotas contendo scripts (XSS/HTML/SVG/PHP).
 */
public final class StorageFileHelper {

    public static final long MAX_AVATAR_BYTES = 5L * 1024 * 1024; // 5 MB
    public static final long MAX_DOCUMENT_BYTES = 8L * 1024 * 1024; // 8 MB

    private StorageFileHelper() {
    }

    public static boolean isDataUrlOrBase64(String input) {
        if (input == null || input.isBlank()) return false;
        String trimmed = input.trim();
        return trimmed.startsWith("data:") || (trimmed.length() > 500 && !trimmed.startsWith("http://") && !trimmed.startsWith("https://") && !trimmed.startsWith("/"));
    }

    public static byte[] extractBytes(String input) {
        if (input == null) return new byte[0];
        String trimmed = input.trim();
        if (trimmed.contains(",")) {
            String base64Data = trimmed.substring(trimmed.indexOf(",") + 1);
            return Base64.getDecoder().decode(base64Data);
        }
        return Base64.getDecoder().decode(trimmed);
    }

    public static String extractMimeType(String input, String fallback) {
        if (input != null && input.startsWith("data:")) {
            int semicolon = input.indexOf(";");
            if (semicolon > 5) {
                return input.substring(5, semicolon);
            }
        }
        return fallback != null && !fallback.isBlank() ? fallback : "application/octet-stream";
    }

    /**
     * Valida o ficheiro por tamanho, assinatura binária (Magic Bytes) e ausência de payloads maliciosos.
     * Retorna o MIME type real confirmado pelos Magic Bytes.
     */
    public static String validateAndDetectMimeType(byte[] bytes, boolean allowPdf, long maxBytes) {
        if (bytes == null || bytes.length < 12) {
            throw new IllegalArgumentException("O ficheiro enviado está vazio ou é inválido.");
        }
        if (bytes.length > maxBytes) {
            long maxMb = maxBytes / (1024 * 1024);
            throw new IllegalArgumentException("O ficheiro excede o tamanho máximo permitido (" + maxMb + " MB).");
        }

        // Inspecionar os primeiros 2048 bytes contra injeção de scripts / HTML / SVG / PHP (polyglot files)
        int headerInspectLen = Math.min(bytes.length, 2048);
        String asciiSample = new String(bytes, 0, headerInspectLen, StandardCharsets.ISO_8859_1).toLowerCase();
        if (asciiSample.contains("<script")
                || asciiSample.contains("javascript:")
                || asciiSample.contains("<?php")
                || asciiSample.contains("<svg")
                || asciiSample.contains("onerror=")
                || asciiSample.contains("onload=")) {
            throw new IllegalArgumentException("Conteúdo de ficheiro rejeitado por motivos de segurança.");
        }

        // Magic Bytes: JPEG (FF D8 FF)
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }

        // Magic Bytes: PNG (89 50 4E 47 0D 0A 1A 0A)
        if ((bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A) {
            return "image/png";
        }

        // Magic Bytes: WebP (RIFF....WEBP)
        if (bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }

        // Magic Bytes: PDF (%PDF-)
        if (allowPdf && bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-') {
            return "application/pdf";
        }

        throw new IllegalArgumentException(
                allowPdf
                        ? "Formato de ficheiro não permitido. Apenas imagens (JPEG, PNG, WebP) ou PDF válidos são aceites."
                        : "Formato de imagem não permitido. Apenas imagens JPEG, PNG ou WebP válidas são aceites."
        );
    }

    public static String getExtensionFromMime(String mimeType) {
        if (mimeType == null) return "bin";
        return switch (mimeType.toLowerCase()) {
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "application/pdf" -> "pdf";
            default -> throw new IllegalArgumentException("Extensão de ficheiro não permitida: " + mimeType);
        };
    }
}
